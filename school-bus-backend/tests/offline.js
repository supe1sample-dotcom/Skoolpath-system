import { openStream } from './realtime.js';
import assert from 'node:assert/strict';
import {randomUUID,createHash} from 'node:crypto';
import {spawn} from 'node:child_process';
import {once} from 'node:events';
import pg from 'pg';

// Independent server processes share only the isolated PostgreSQL database.
async function freshServer(tripId,token,events) {
  assert.equal(process.env.DB_NAME,'school_bus_tracking_test');
  const child=spawn(process.execPath,['src/server.js'],{env:{...process.env,HOST:'127.0.0.1',PORT:'0'},windowsHide:true});
  const stopped=once(child,'exit');
  try {
    const [chunk]=await once(child.stdout,'data',{signal:AbortSignal.timeout(10000)});
    const port=String(chunk).match(/127\.0\.0\.1:(\d+)/)[1];
    const stream=await openStream('http://127.0.0.1:'+port+'/api/v1',token);
    const initial=await stream.next();
    assert.equal(initial.id,'1:state');
    assert.ok(initial.data.some(row=>row.trip_id===tripId));
    await stream.close();
    if (!events) {
      const live=await fetch('http://127.0.0.1:'+port+'/api/v1/fleet/live',{headers:{authorization:'Bearer '+token}});
      assert.equal(live.status,200);
      return await live.json();
    }
    const res=await fetch('http://127.0.0.1:'+port+'/api/v1/sync',{method:'POST',
      headers:{authorization:'Bearer '+token,'content-type':'application/json'},body:JSON.stringify({events})});
    assert.equal(res.status,200);
    return (await res.json()).results;
  } finally { child.kill(); await stopped; }
}

export async function offline(t,{call,admin,south,crewSession,student,template,schoolTransaction}) {
  const token=crewSession.token;
  const db=(sql,args)=>schoolTransaction(admin.school_id,crewSession.user_id,c=>c.query(sql,args));
  // Backdate only the synthetic start at insertion. Trip snapshots are immutable.
  const original=pg.Client.prototype.query;
  // A current assignment alone cannot legitimize an out-of-window start.
  const outside=t.mock.method(pg.Client.prototype,'query',function(sql,...args){
    if(String(sql).startsWith('INSERT INTO trip_sessions(')) sql=sql.replace('clock_timestamp()', "clock_timestamp()-interval '4 days'");
    return original.call(this,sql,...args);
  });
  try { await call('/trips',409,'POST',{trip_template_id:template.id},token); } finally { outside.mock.restore(); }
  const start=t.mock.method(pg.Client.prototype,'query',function(sql,...args){
    if(String(sql).startsWith('INSERT INTO trip_sessions(')) sql=sql.replace('clock_timestamp()', "clock_timestamp()-interval '2 days'");
    return original.call(this,sql,...args);
  });
  let trip;
  try { trip=await call('/trips',200,'POST',{trip_template_id:template.id},token); } finally { start.mock.restore(); }
  const sync=async(events,bearer=token)=>(await call('/sync',200,'POST',{events},bearer)).results;
  const outcomes=async(events,expected,bearer)=>{
    const results=await sync(events,bearer);
    assert.deepEqual(results.map(r=>r.outcome),expected,JSON.stringify(results));
    for(const [i,r] of results.entries()) {
      assert.equal(r.ok,['duplicate','applied'].includes(r.outcome));
      if(r.ok) assert.equal(r.id,events[i].client_event_id??events[i].client_location_id);
    }
    return results;
  };

  const time=offset=>new Date(Date.now()+offset).toISOString();
  const base={trip_id:trip.id,device_recorded_at:time(-86400000)};
  const mark={...base,type:'attendance',student_id:student.id,client_event_id:randomUUID(),expected_version:0,action:'mark_boarded'};
  const undo={...mark,client_event_id:randomUUID(),expected_version:1,action:'undo',undo_of_client_event_id:mark.client_event_id};
  const gps={...base,type:'location',client_location_id:randomUUID(),latitude:12,longitude:77,heading:21};
  const initialContact=(await db('SELECT last_heartbeat_at FROM bus_live_state WHERE bus_id=$1',[trip.bus_id])).rows[0];
  const live={...gps,device_recorded_at:time(0),client_location_id:randomUUID(),latitude:13};
  const {interruptServer}=await import('./interrupt-server.js');
  for(const stage of ['gps','eta','graceful']){
    await interruptServer(stage,token,[live]);
    assert.equal((await db('SELECT 1 FROM bus_location_history WHERE client_location_id=$1',[live.client_location_id])).rowCount,0);
  }
  live.device_recorded_at=time(0);
  const snapshot=async()=>(await db('SELECT active_trip_session_id,latitude,last_location_at,last_heartbeat_at FROM bus_live_state WHERE bus_id=$1',[trip.bus_id])).rows[0];
  await call('/sync',400,'POST',{events:Array(101).fill(null)},token);
  await call('/sync',400,'POST',{events:{}},token);
  assert.equal((await sync(Array(100).fill(null))).length,100);
  await outcomes([null,{...gps,latitude:null},{...gps,longitude:181},{...gps,heading:360},{...gps,school_id:admin.school_id},
    {...gps,device_recorded_at:time(600000)},{...gps,device_recorded_at:'2026-02-31T12:00:00Z'},
    {...gps,client_location_id:'x'.repeat(5000)}],Array(8).fill('invalid'));
  await outcomes([mark,gps],['unauthorized','unauthorized'],south.token);
  await outcomes([undo,mark],['conflict','conflict']);
  let armed=false;
  const fault=t.mock.method(pg.Client.prototype,'query',function(sql,...args){
    if(String(sql).startsWith('INSERT INTO attendance_events')) armed=true;
    if(armed && sql==='COMMIT'){ armed=false; throw Error('synthetic commit failure'); }
    return original.call(this,sql,...args);
  });
  try {
    const failed=await outcomes([mark,undo,live],['retryable','conflict','applied']);
    assert.equal(failed[1].code,'DEPENDENCY_FAILED');
    assert.equal(failed[0].message,'Server error');
  } finally { fault.mock.restore(); }
  assert.equal((await db('SELECT version FROM attendance WHERE trip_session_id=$1 AND student_id=$2',[trip.id,student.id])).rows[0].version,0);
  const before=await snapshot();
  assert.equal(Number(before.latitude),13);
  assert.equal(+before.last_heartbeat_at,+initialContact.last_heartbeat_at);
  const race=await Promise.all([sync([mark,gps]),sync([mark,gps])]);
  for(const index of [0,1]) assert.deepEqual(race.map(x=>x[index].outcome).sort(),['applied','duplicate']);
  assert.deepEqual(await snapshot(),before);
  const committed=race.flat().find(r=>r.value?.event && r.outcome==='applied');
  assert.equal(committed.value.event.device_recorded_at,base.device_recorded_at);
  assert.ok(Date.parse(committed.value.event.server_received_at)>Date.parse(base.device_recorded_at));
  const older={...gps,client_location_id:randomUUID(),device_recorded_at:new Date(Date.parse(live.device_recorded_at)-5000).toISOString()};
  await outcomes([older,{...gps,heading:22},{...gps,client_location_id:mark.client_event_id}],['applied','conflict','conflict']);
  assert.deepEqual(await snapshot(),before);
  const stale={...mark,client_event_id:randomUUID()};
  const [conflict]=await outcomes([stale],['conflict']);
  assert.deepEqual(conflict.current,{status:'boarded',version:1});
  await outcomes([{...mark,action:'mark_absent'},undo],['conflict','conflict']);
  const correction={...stale,action:'mark_absent',expected_version:2};
  const batch=[mark,undo,correction,gps];
  await outcomes(batch,['duplicate','applied','applied','duplicate']);
  await outcomes(batch,Array(4).fill('duplicate'));
  const recovered=(await freshServer(trip.id,token)).find(row=>row.id===trip.bus_id);
  assert.deepEqual(recovered.stop_etas.map(r=>r.remaining_seconds),[60,180]);
  assert.equal(recovered.last_location_at,before.last_location_at.toISOString());
  assert.equal(recovered.last_heartbeat_at,before.last_heartbeat_at.toISOString());
  const restart={...gps,client_location_id:randomUUID()};
  assert.equal((await freshServer(trip.id,token,[restart]))[0].outcome,'applied'); // no client checkpoint
  assert.deepEqual((await freshServer(trip.id,token,[restart,...batch])).map(r=>r.outcome),Array(5).fill('duplicate'));
  const deviceMark={...mark,client_event_id:randomUUID(),student_id:trip.roster.find(x=>x.student_id!==student.id).student_id};
  const devices=await Promise.all([sync([deviceMark]),sync([{...deviceMark,client_event_id:randomUUID(),action:'mark_absent'}])]);
  assert.deepEqual(devices.map(x=>x[0].outcome).sort(),['applied','conflict']);
  const end=await call('/trips/'+trip.id+'/end',200,'POST',{},token);
  const closed=await snapshot();
  assert.equal(closed.active_trip_session_id,null);
  const after=new Date(Date.parse(end.ended_at)+1000).toISOString();
  await outcomes([mark,undo,{...stale,expected_version:3},gps,{...gps,client_location_id:randomUUID()},
    {...gps,client_location_id:randomUUID(),device_recorded_at:after}],['duplicate','duplicate','conflict','duplicate','applied','conflict']);
  await outcomes([{...stale,device_recorded_at:after}],['conflict']);
  assert.deepEqual(await snapshot(),closed);
  assert.equal((await db('SELECT id FROM bus_location_history WHERE trip_session_id=$1',[trip.id])).rowCount,5);
  assert.equal((await db('SELECT id FROM attendance_events WHERE trip_session_id=$1',[trip.id])).rowCount,4);
  for(const revoked of [false,true]){
    const bad=randomUUID();
    await db(`INSERT INTO auth_sessions(user_id,school_id,refresh_token_hash,device_id,created_at,expires_at,revoked_at)
      VALUES($1,$2,$3,$4,now()-interval '2 days',now()+$5::interval,$6)`,
      [crewSession.user_id,admin.school_id,createHash('sha256').update(bad).digest('hex'),randomUUID(),revoked?'1 day':'-1 day',revoked?new Date():null]);
    await call('/sync',401,'POST',{events:[gps]},bad);
  }
  return [mark,gps];
}
