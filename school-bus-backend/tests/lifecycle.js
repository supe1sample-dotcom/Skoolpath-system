import { compareAttendance,lostSync } from './cross-application.js';
import { concurrentStreams } from './realtime.js';
import { refreshActive, refreshTrip, startRefresh } from '../src/modules/eta/refresh.js';
import { gpsChecks } from './gps-connectivity.js';
import assert from 'node:assert/strict';
import {randomUUID} from 'node:crypto';
import pg from 'pg';

export async function lifecycle(t,{call,create,patch,base,admin,south,fleet,crewSession,parent,student,template,bus,route,firstLink,secondLink,schoolTransaction}) {
  const token=crewSession.token;
  const password=randomUUID().slice(0,12);
  await create('/students/'+student.id+'/reset-credential',{password});
  const {token:parentToken}=await call('/auth/login',200,'POST',{school_code:'DEMO-NORTH',
    admission_number:student.admission_number,password,device_id:randomUUID()},null);
  assert.ok(parentToken);
  const alerts=()=>call('/notifications',200,'GET',undefined,parentToken);
  const sibling=await create('/students',{full_name:'Sibling',admission_number:randomUUID(),class_name:'7'});
  await create('/parent-links',{student_id:sibling.id,parent_user_id:parent.id,relationship:'parent',verification_status:'verified'});
  await create('/student-assignments',{student_id:sibling.id,trip_template_id:template.id,route_id:route.id,assigned_route_stop_id:firstLink.id});
  const post=async(path,body)=>{
    const res=await fetch(base+path,{method:'POST',headers:{authorization:'Bearer '+token,'content-type':'application/json'},body:JSON.stringify(body)});
    return {status:res.status,...await res.json(),http:res.status};
  };
  const state=async bearer=>{
    const res=await fetch(base+'/events',{headers:{authorization:'Bearer '+bearer},signal:AbortSignal.timeout(5000)});
    const reader=res.body.getReader();
    try {
      let data='';
      while(!data.includes('\n\n')){
        const chunk=await reader.read();
        assert.ok(!chunk.done);
        data+=Buffer.from(chunk.value).toString();
      }
      return JSON.parse(data.split('data: ')[1].split('\n')[0]);
    } finally { await reader.cancel(); }
  };
  const status=id=>call('/me/children/'+id+'/status',200,'GET',undefined,parentToken);
  await call('/me/children/'+sibling.id+'/notification-preferences',200,'PATCH',{bus_started_enabled:false,bus_near_stop_enabled:false},parentToken);
  const assigned=await call('/me/trip-templates',200,'GET',undefined,token);
  assert.ok(assigned.some(item=>item.id===template.id));
  const start={trip_template_id:template.id};
  await call('/trips',403,'POST',start,parentToken);
  await call('/trips',404,'POST',start,south.token);
  const starts=await Promise.all([post('/trips',start),post('/trips',start)]);
  assert.deepEqual(starts.map(x=>x.http).sort(),[200,409]);
  const trip=starts.find(x=>x.http===200);
  assert.equal(starts.find(x=>x.http===409).active_trip.id,trip.id);
  assert.equal(trip.roster.length,2);
  assert.deepEqual((await alerts()).filter(n=>n.notification_type==='bus_started').map(n=>n.student_id),[student.id]);
  const path='/trips/'+trip.id;
  await t.test('Concurrent streams, management, notifications and cleanup',()=>concurrentStreams({
    base,admin,fleet,token,parentToken,trip,schoolTransaction,create,call
  }));
  let oldFix;
  await t.test('GPS transactions, role projections, expiry, restoration and ETA inputs',async child=>{
    oldFix=await gpsChecks(child,{base,call,trip,admin,south,fleet,token,parentToken,status,state,student,schoolTransaction,firstLink});
  });
  const run=fn=>schoolTransaction(admin.school_id,admin.user_id,fn);
  const etas=()=>call(path+'/eta');
  await t.test('ETA persistence, school destination, linked stops, refresh and contention',async child=>{
    await patch('/route-stops/'+firstLink.id,{average_travel_seconds_from_previous_stop:50},409);
    const etaStart=performance.now();
    const stored=await etas();
    child.diagnostic('ETA read ms '+(performance.now()-etaStart).toFixed(1));
    assert.deepEqual(stored.map(s=>s.remaining_seconds),[60,180]);
    assert.deepEqual(await call(path+'/eta',200,'GET',undefined,south.token),[]);
    await call(path+'/eta',403,'GET',undefined,parentToken);
    await call('/me/children/'+sibling.id+'/stop',200,'PUT',{trip_template_id:template.id,route_stop_id:secondLink.id},parentToken);
    const stream=await state(parentToken);
    for(const [id,seconds] of [[student.id,60],[sibling.id,180]]){
      const rest=await status(id);
      assert.equal(rest.remaining_seconds,seconds);
      const event=stream.find(s=>s.student_id===id);
      for(const k of ['route_stop_id','estimated_arrival_at','calculated_at','eta_availability']) assert.equal(rest[k],event[k]);
    }
    const old=process.env.ETA_SCHOOL_ROUTE_STOP_IDS;
    try {
      process.env.ETA_SCHOOL_ROUTE_STOP_IDS=secondLink.id;
      const live=(await call('/fleet/live',200,'GET',undefined,fleet.token)).find(b=>b.id===bus.id);
      assert.equal(live.school_eta.remaining_seconds,180);
      const staff=(await state(admin.token)).filter(s=>s.trip_id===trip.id);
      assert.deepEqual(staff.map(s=>s.estimated_arrival_at),live.stop_etas.map(s=>s.estimated_arrival_at));
      assert.equal(staff[1].school_destination,true);
    } finally {
      if(old===undefined) delete process.env.ETA_SCHOOL_ROUTE_STOP_IDS; else process.env.ETA_SCHOOL_ROUTE_STOP_IDS=old;
    }
    await run(async c=>{
      await c.query('SELECT id FROM trip_sessions WHERE id=$1 FOR UPDATE',[trip.id]);
      assert.equal(await run(other=>refreshTrip(other,trip.id)),false);
    });
    await run(c=>c.query("UPDATE trip_stop_progress SET eta_evaluated_at=now()-interval '1 hour' WHERE trip_session_id=$1",[trip.id]));
    const start=performance.now();
    await refreshActive();
    child.diagnostic('Refresh scan ms '+(performance.now()-start).toFixed(2));
    const updated=await etas();
    assert.ok(Date.parse(updated[0].calculated_at)>Date.parse(stored[0].calculated_at));
    assert.equal(await run(c=>refreshTrip(c,trip.id)),false);
    await run(async c=>{
      await c.query('SAVEPOINT newer');
      await c.query("UPDATE trip_stop_progress SET eta_source_at=now()+interval '1 minute' WHERE trip_session_id=$1",[trip.id]);
      assert.equal(await refreshTrip(c,trip.id),false);
      await c.query('ROLLBACK TO newer');
    });
    assert.deepEqual(await etas(),updated);
    const fix=async longitude=>post(path+'/locations',{client_location_id:randomUUID(),latitude:10,longitude,device_recorded_at:new Date().toISOString()});
    const original=pg.Client.prototype.query;
    const fault=child.mock.method(pg.Client.prototype,'query',function(sql,...args){
      if(String(sql).startsWith('WITH batch AS')) throw Error('ETA write failure');
      return original.call(this,sql,...args);
    });
    try { assert.equal((await fix(29)).live,true); } finally { fault.mock.restore(); }
    assert.deepEqual(await etas(),[]);
    await refreshActive();
    assert.equal((await etas()).length,2);
    const saved=process.env.ETA_REFRESH_SECONDS;
    process.env.ETA_REFRESH_SECONDS='1';
    const stop=startRefresh();
    try {
      const before=(await etas())[0];
      const deadline=Date.now()+5000;
      let after;
      do {
        await new Promise(resolve=>setTimeout(resolve,300));
        after=(await etas())[0];
      } while (after.calculated_at===before.calculated_at && Date.now()<deadline);
      assert.ok(Date.parse(after.calculated_at)>Date.parse(before.calculated_at));
      assert.equal(after.source_location_at,before.source_location_at);
    } finally {
      stop();
      if(saved===undefined) delete process.env.ETA_REFRESH_SECONDS; else process.env.ETA_REFRESH_SECONDS=saved;
    }
    assert.equal((await fix(30)).live,true);
    assert.equal((await fix(30.00001)).live,true);
    assert.equal((await status(student.id)).eta_availability,'reached');
    assert.deepEqual((await etas()).map(r=>r.route_stop_id),[secondLink.id]);
  });
  const events=path+'/attendance-events';
  const list='/trips?bus_id='+bus.id+'&started_by_user_id='+crewSession.user_id;
  assert.deepEqual((await call(list+'&status=ongoing',200,'GET',undefined,token)).map(x=>x.id),[trip.id]);
  assert.equal((await state(token)).find(x=>x.trip_id===trip.id).attendance_totals.pending,2);
  assert.equal((await state(south.token)).some(x=>x.trip_id===trip.id),false);
  const mark={client_event_id:randomUUID(),student_id:student.id,action:'mark_boarded',expected_version:0,device_recorded_at:new Date().toISOString()};
  const submit=(body,code=200)=>call(events,code,'POST',body,token);
  for (const time of [null,'2026-02-30T11:00:00Z','2026-12-14T24:00:00Z',
    new Date(Date.parse(trip.started_at)-1000).toISOString(),new Date(Date.now()+120000).toISOString()])
    await submit({...mark,device_recorded_at:time},400);
  await submit({...mark,action:'mark_deboarded'},400);
  await submit({...mark,student_id:randomUUID()},404);
  await call(events,404,'POST',mark,south.token);
  const query=pg.Client.prototype.query;
  const fault=t.mock.method(pg.Client.prototype,'query',function(sql,...args){
    if(String(sql).startsWith('INSERT INTO attendance_events')) throw Error('synthetic write failure');
    return query.call(this,sql,...args);
  });
  try { await submit(mark,500); } finally { fault.mock.restore(); }
  assert.equal((await status(student.id)).version,0);
  assert.deepEqual(await call(events),[]);
  assert.equal((await alerts()).filter(n=>n.notification_type==='picked').length,0);
  const watch=await (await import('./realtime.js')).openStream(base,parentToken);
  await watch.next();
  const markStart=performance.now();
  const race=await Promise.all([post(events,mark),post(events,{...mark,client_event_id:randomUUID()})]);
  assert.deepEqual(race.map(x=>x.http).sort(),[200,409]);
  t.diagnostic('Attendance and notification commit with competing mark ms '+(performance.now()-markStart).toFixed(1));
  const event=race.find(x=>x.http===200).event;
  mark.client_event_id=event.client_event_id;
  assert.equal(event.device_recorded_at,mark.device_recorded_at);
  assert.ok(event.server_received_at);
  assert.equal((await submit(mark)).duplicate,true);
  await submit({...mark,action:'mark_absent'},409);
  await submit({...mark,client_event_id:randomUUID(),expected_version:1,action:'mark_absent'},409);
  assert.equal((await status(student.id)).status,'boarded');
  assert.equal((await status(sibling.id)).status,'pending');
  assert.equal(await status(randomUUID()),null);
  const visible=await state(parentToken);
  assert.equal(visible.length,2);
  assert.equal(visible.find(x=>x.student_id===student.id).version,1);
  assert.equal((await state(admin.token)).find(x=>x.trip_id===trip.id).attendance_totals.boarded,1);
  assert.equal((await post('/trips',start)).active_trip.roster.find(x=>x.student_id===student.id).version,1);
  try {
    let message;
    do {message=await watch.next()} while(message.event!=='refresh' || !message.data.includes('notifications'));
  } finally {await watch.close()}
  const picked=(await alerts()).filter(n=>n.notification_type==='picked');
  assert.equal(picked.length,1);
  assert.equal(picked[0].deduplication_key,mark.client_event_id);
  await call('/notifications/'+picked[0].id+'/read',404,'PATCH',{},south.token);
  await call('/notifications/'+picked[0].id+'/read',200,'PATCH',{},parentToken);
  assert.ok((await alerts()).find(n=>n.id===picked[0].id).read_at);
  await compareAttendance({state,admin,fleet,token,parentToken,trip,student,version:1,expected:'boarded'});
  const undo={...mark,client_event_id:randomUUID(),action:'undo',expected_version:1,undo_of_event_id:event.id};
  await submit({...undo,undo_of_event_id:randomUUID()},409);
  assert.equal((await submit(undo)).attendance.status,'pending');
  assert.equal((await submit(undo)).duplicate,true);
  await compareAttendance({state,admin,fleet,token,parentToken,trip,student,version:2,expected:'pending'});
  await submit({...undo,undo_of_event_id:randomUUID()},409);
  await submit({...undo,expected_version:2,client_event_id:randomUUID()},409);
  assert.equal((await status(student.id)).status,'pending');
  assert.equal((await state(parentToken)).find(x=>x.student_id===student.id).version,2);
  await submit({...mark,client_event_id:randomUUID(),expected_version:2,action:'mark_absent'});
  await submit({...undo,expected_version:3,client_event_id:randomUUID()},409);
  assert.equal((await status(student.id)).status,'absent');
  assert.equal((await call(events+'?limit=1&offset=2'))[0].id,event.id);
  const alertHistory=await alerts();
  assert.equal(alertHistory.filter(n=>n.title==='Attendance corrected').length,1);
  assert.equal(alertHistory.filter(n=>n.notification_type==='absent').length,1);
  assert.deepEqual(alertHistory.filter(n=>n.notification_type==='bus_near_stop').map(n=>n.student_id),[student.id]);
  await t.test('Interrupted transport, lost committed response and duplicate recovery',child=>
    lostSync(child,{base,token,trip,student:sibling,run,call,status,alerts}));
  const [end,last]=await Promise.all([post(path+'/end',{}),post(events,{...mark,student_id:sibling.id,client_event_id:randomUUID()})]);
  assert.equal(end.http,200);
  assert.deepEqual(await etas(),[]);
  assert.equal(await run(c=>refreshTrip(c,trip.id)),false);
  assert.ok([200,409].includes(last.http));
  assert.equal(end.attendance_totals.pending,last.http===200?0:1);
  assert.equal(end.attendance_totals.absent,1);
  assert.ok(end.duration_seconds>=0);
  assert.equal((await post(path+'/end',{})).ended_at,end.ended_at);
  assert.equal((await status(student.id)).trip_status,'completed');
  assert.deepEqual(await state(parentToken),[]);
  assert.ok(!(await state(token)).some(x=>x.trip_id===trip.id));
  await submit({...mark,client_event_id:randomUUID(),expected_version:3},409);
  assert.equal((await submit(mark)).attendance.status,'absent');
  const live=await schoolTransaction(admin.school_id,admin.user_id,async client=>
    (await client.query('SELECT active_trip_session_id FROM bus_live_state WHERE bus_id=$1',[bus.id])).rows[0]);
  assert.equal(live.active_trip_session_id,null);
  await patch('/students/'+student.id,{full_name:'Renamed'});
  await patch('/buses/'+bus.id,{school_bus_number:randomUUID()});
  const roster=await call(path+'/roster');
  assert.equal(roster.find(x=>x.student_id===student.id).full_name,student.full_name);
  const history=await call(list+'&status=completed&limit=1&from=2000-01-01T00:00:00Z&to=2100-01-01T00:00:00Z',200,'GET',undefined,fleet.token);
  const schoolHistory=await call(list+'&status=completed&limit=1');
  assert.equal(schoolHistory[0].id,trip.id);
  assert.deepEqual(schoolHistory[0].attendance_totals,history[0].attendance_totals);
  assert.equal(history[0].resource_snapshot.school_bus_number,bus.school_bus_number);
  assert.deepEqual(history[0].attendance_totals,end.attendance_totals);
  assert.deepEqual(await call(list+'&to=2000-01-01T00:00:00Z'),[]);
  await call('/trips?limit=201',400);
  const {copyRoute,recordedFixture}=await import('./recorded-fixtures.js');
  const drop=await create('/trip-templates',{bus_id:bus.id,conductor_user_id:template.conductor_user_id,trip_name:randomUUID(),trip_type:'drop',scheduled_departure_time:'15:30'});
  const copied=await schoolTransaction(admin.school_id,admin.user_id,async c=>{
    const r=await copyRoute(c,route.id);
    await recordedFixture(c,drop,r.id,template.conductor_user_id);
    return r;
  });
  await create('/student-assignments',{student_id:student.id,trip_template_id:drop.id,route_id:copied.id,assigned_route_stop_id:copied.stops[0].id});
  const afternoon=await call('/trips',200,'POST',{trip_template_id:drop.id},token);
  const current=await status(student.id);
  assert.equal(current.latitude,null);
  assert.equal(current.location_freshness,'unavailable');
  await call(path+'/heartbeat',409,'POST',{},token);
  if(oldFix) {
    const delayed=await call(path+'/locations',200,'POST',{...oldFix,client_location_id:randomUUID()},token);
    assert.equal(delayed.live,false);
    assert.deepEqual(await status(student.id),current);
  }
  const dropPath='/trips/'+afternoon.id;
  assert.equal((await post(dropPath+'/locations',{client_location_id:randomUUID(),latitude:0,longitude:0,device_recorded_at:new Date().toISOString()})).live,true);
  assert.deepEqual((await call(dropPath+'/eta')).map(s=>s.route_stop_id),copied.stops.map(s=>s.id));
  const dropMark={...mark,device_recorded_at:new Date().toISOString(),client_event_id:randomUUID()};
  await call(dropPath+'/attendance-events',400,'POST',dropMark,token);
  await call(dropPath+'/attendance-events',200,'POST',{...dropMark,action:'mark_deboarded'},token);
  await submit(mark);
  assert.equal((await status(student.id)).status,'deboarded');
  assert.equal((await status(sibling.id)).trip_session_id,trip.id);
  assert.equal((await state(parentToken))[0].trip_id,afternoon.id);
  assert.equal((await alerts()).filter(n=>n.notification_type==='dropped').length,1);
  await call(dropPath+'/end',200,'POST',{},token);
  await patch('/trip-templates/'+drop.id,{conductor_user_id:null});
  await t.test('Withdrawn link blocks historical inbox, snapshot and read access',async ()=>{
    const link=enabled=>run(c=>c.query('UPDATE parent_student_links SET is_active=$1 WHERE parent_user_id=$2 AND student_id=$3',[enabled,parent.id,student.id]));
    await link(false);
    try {
      assert.ok(!(await alerts()).some(n=>n.student_id===student.id));
      const view=await call('/me/snapshot',200,'GET',undefined,parentToken);
      assert.ok(!view.notifications.some(n=>n.student_id===student.id));
      await call('/notifications/'+picked[0].id+'/read',404,'PATCH',{},parentToken);
    }finally{await link(true)}
    assert.ok((await alerts()).some(n=>n.id===picked[0].id));
  });
  await t.test('archived selected stop falls back for both approach alerts and status',async()=>{
    const selection='/me/children/'+student.id+'/stop';
    await call(selection,200,'PUT',{trip_template_id:template.id,route_stop_id:secondLink.id},parentToken);
    await patch('/route-stops/'+secondLink.id,{is_active:false},409);
    const setActive=active=>schoolTransaction(admin.school_id,admin.user_id,c=>c.query('UPDATE route_stops SET is_active=$2 WHERE id=$1',[secondLink.id,active]));
    await setActive(false);
    try {
      const fresh=await call('/trips',200,'POST',start,token);
      const url='/trips/'+fresh.id;
      try {
        await call(url+'/locations',200,'POST',{client_location_id:randomUUID(),latitude:0,longitude:0,device_recorded_at:new Date().toISOString()},token);
        assert.equal((await status(student.id)).route_stop_id,firstLink.id);
        assert.ok((await alerts()).some(n=>n.notification_type==='bus_near_stop' && n.trip_session_id===fresh.id && n.student_id===student.id));
        const snapshot=await call('/me/snapshot?limit=1',200,'GET',undefined,parentToken);
        assert.ok(snapshot.trip_sessions.some(s=>s.id===fresh.id));
        assert.equal(snapshot.trip_sessions.filter(s=>s.status==='completed').length,1);
      } finally { await call(url+'/end',200,'POST',{},token); }
    } finally {
      await setActive(true);
      await call(selection,200,'PUT',{trip_template_id:template.id,route_stop_id:firstLink.id},parentToken);
    }
  });
  await patch('/students/'+student.id,{full_name:student.full_name});
  await patch('/buses/'+bus.id,{school_bus_number:bus.school_bus_number});
}






