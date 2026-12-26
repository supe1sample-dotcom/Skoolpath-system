import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import pg from 'pg';
import { etaInput, tracking } from '../src/modules/gps/tracking.js';
import { perMinute } from '../src/shared/rate-limit.js';

export async function gpsChecks(t,{call,trip,admin,south,fleet,token,parentToken,status,state,student,schoolTransaction,firstLink,base}) {
  const path='/trips/'+trip.id;
  const send=(data,code=200,bearer=token)=>call(path+'/locations',code,'POST',data,bearer);
  const view=async bearer=>(await call('/fleet/live',200,'GET',undefined,bearer)).find(b=>b.id===trip.bus_id);
  const db=work=>schoolTransaction(admin.school_id,admin.user_id,work);
  const sample=()=>({client_location_id:randomUUID(),latitude:0,longitude:0,speed_kmh:0,
    accuracy_meters:0,heading:0,device_recorded_at:new Date().toISOString()});
  const initial=await view(token);
  assert.equal(initial.location_freshness,'unavailable');
  assert.equal(initial.connection_status,'online');
  assert.equal(await view(south.token),undefined);
  assert.equal(await status(randomUUID()),null);
  await send(sample(),403,parentToken);
  await send(sample(),404,south.token);
  for(const bad of [{latitude:null},{latitude:true},{latitude:91},{longitude:-181},{longitude:'0'},
    {speed_kmh:-1},{accuracy_meters:-1},{heading:360},{heading:'NaN'},{device_recorded_at:'2026-02-30T00:00:00Z'},
    {device_recorded_at:42},{device_recorded_at:'2026-12-12'},{trip_id:randomUUID()}]) await send({...sample(),...bad},400);
  await send({...sample(),extra:'x'.repeat(4096)},413);
  const limit=perMinute(1);
  limit(token);
  assert.throws(()=>limit(token),{status:429});
  const fix=sample();
  const original=pg.Client.prototype.query;
  const fault=t.mock.method(pg.Client.prototype,'query',function(sql,...args){
    if(String(sql).startsWith('INSERT INTO bus_live_state')) throw Error('synthetic GPS rollback');
    return original.call(this,sql,...args);
  });
  try { await send(fix,500); } finally { fault.mock.restore(); }
  assert.deepEqual(await view(token),initial);
  assert.equal((await send(fix)).live,true);
  const first=await view(token);
  assert.equal((await send(fix)).duplicate,true);
  await send({...fix,latitude:1},409);
  assert.deepEqual(await view(token),first);
  const newer={...sample(),latitude:10};
  const older={...sample(),device_recorded_at:fix.device_recorded_at,latitude:20};
  const race=await Promise.all([send(newer),send(older),send(newer)]);
  assert.equal(race.filter(x=>x.duplicate).length,1);
  assert.equal(race[1].live,false);
  const latest=await view(fleet.token);
  assert.equal(Number(latest.latitude),10);
  assert.deepEqual(await view(admin.token),latest);
  const child=await status(student.id);
  const parent=(await state(parentToken)).find(r=>r.student_id===student.id);
  const staff=(await state(token)).find(r=>r.trip_id===trip.id);
  for(const key of ['latitude','longitude','last_location_at','last_heartbeat_at','location_freshness','connection_status','tracking_available']) {
    for(const row of [parent,child,staff]) assert.equal(row[key],latest[key],key);
  }
  const input=await db(client=>etaInput(client,trip.id));
  assert.equal(input.route_id,trip.route_id);
  assert.equal(input.stops[0].route_stop_id,firstLink.id);
  assert.ok(input.stops.every((s,i)=>'average_travel_seconds_from_previous_stop' in s && (!i||s.sequence>input.stops[i-1].sequence)));
  assert.equal(input.latitude,latest.latitude);
  assert.equal(input.tracking_available,true);
  const check=(contact,location)=>tracking({valid_fix:true,active_trip_session_id:trip.id,
    last_heartbeat_at:new Date(contact),last_location_at:new Date(location)},100000);
  const saved=[process.env.GPS_STALE_SECONDS,process.env.GPS_CONTACT_SECONDS];
  try {
    process.env.GPS_STALE_SECONDS='1';
    process.env.GPS_CONTACT_SECONDS='1';
    assert.equal(check(99000,99999).connection_status,'offline');
    assert.equal(check(99000,99999).location_freshness,'fresh');
    await send(sample());
    const stream=await fetch(base+'/events',{headers:{authorization:'Bearer '+token},signal:AbortSignal.timeout(12000)});
    const reader=stream.body.getReader();
    try {
      let buffer='';
      const transitions=[];
      while(transitions.length<2){
        const chunk=await reader.read();
        assert.ok(!chunk.done);
        buffer+=Buffer.from(chunk.value).toString();
        const frames=buffer.split('\n\n');
        buffer=frames.pop();
        for(const frame of frames) if(frame.startsWith('event: state')) {
          const row=JSON.parse(frame.split('data: ')[1].split('\n')[0]).find(r=>r.trip_id===trip.id);
          transitions.push([row.connection_status,row.location_freshness]);
        }
      }
      assert.deepEqual(transitions,[['online','fresh'],['offline','stale']]);
    } finally { await reader.cancel(); }
    const expired=await view(token);
    assert.equal(expired.stop_etas[0].eta_availability,'offline');
    assert.equal(expired.stop_etas[0].estimated_arrival_at,null);
    assert.equal((await view(token)).connection_status,'offline');
    assert.equal((await state(parentToken))[0].location_freshness,'stale');
    await send(newer);
    assert.equal((await view(token)).connection_status,'offline');
    await call(path+'/heartbeat',200,'POST',{},token);
    const restored=await view(token);
    assert.equal(restored.connection_status,'online');
    assert.equal(restored.location_freshness,'stale');
    assert.equal(restored.stop_etas[0].eta_availability,'stale');
    assert.equal(restored.stop_etas[0].calculated_at,expired.stop_etas[0].calculated_at);
    assert.equal(restored.last_location_at,expired.last_location_at);
  } finally {
    ['GPS_STALE_SECONDS','GPS_CONTACT_SECONDS'].forEach((key,i)=>{
      if(saved[i]===undefined) delete process.env[key]; else process.env[key]=saved[i];
    });
  }
  const timings=[],rss=[process.memoryUsage().rss];
  for(let i=0;i<20;i++){
    const start=performance.now();
    assert.equal((await send(sample())).live,true);
    timings.push(performance.now()-start);
    rss.push(process.memoryUsage().rss);
  }
  timings.sort((a,b)=>a-b);
  t.diagnostic(JSON.stringify({requests:20,medianMs:timings[9],p95Ms:timings[18],rssStart:rss[0],rssPeak:Math.max(...rss)}));
  return fix;
}
