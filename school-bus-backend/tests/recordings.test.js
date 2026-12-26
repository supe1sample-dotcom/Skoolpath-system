import assert from 'node:assert/strict';
import { test, after } from 'node:test';
import { randomUUID } from 'node:crypto';
import { appConfig, TEST_DATABASE } from './helpers.js';
import { remaining } from '../src/modules/eta/learning.js';
Object.assign(process.env,{DB_HOST:appConfig.host,DB_PORT:String(appConfig.port),DB_NAME:TEST_DATABASE,
  DB_USER:appConfig.user,DB_PASSWORD:appConfig.password});
const {app}=await import('../src/app.js');
const {pool,schoolTransaction}=await import('../src/config/database.js');
const {passwordHash}=await import('../src/api.js');
after(()=>pool.end());

test('recording is exclusive, tenant scoped, retriable and published atomically',async t=>{
  const server=app.listen(0,'127.0.0.1');
  await new Promise(resolve=>server.once('listening',resolve));
  t.after(()=>new Promise(resolve=>server.close(resolve)));
  const tag=randomUUID(),password=tag.slice(0,12);
  async function call(path,body,token,status=200,method=body?'POST':'GET'){
    const res=await fetch('http://127.0.0.1:'+server.address().port+'/api/v1'+path,{
      method,headers:{'content-type':'application/json',authorization:'Bearer '+token},body:JSON.stringify(body)});
    const data=await res.json();
    assert.equal(res.status,status,path+' '+(data.error?.message??''));
    return data;
  }
  async function login(email,school_code='DEMO-NORTH'){
    return (await call('/auth/login',{email,password,school_code,device_id:tag})).token;
  }
  const email='demo.person1@example.invalid';
  await pool.query('UPDATE users SET password_hash=$1 WHERE email=$2',[passwordHash(password),email]);
  const admin=await login(email);
  const foreign='demo.person7@example.invalid';
  await pool.query('UPDATE users SET password_hash=$1 WHERE email=$2',[passwordHash(password),foreign]);
  const south=await login(foreign,'DEMO-SOUTH');
  const bus=await call('/buses',{school_bus_number:tag,registration_number:tag,capacity:10},admin);
  const trip=await call('/trip-templates',{bus_id:bus.id,trip_name:tag,trip_type:'pickup'},admin);
  const secondBus=await call('/buses',{school_bus_number:tag+'b',registration_number:tag+'b',capacity:10},admin);
  const second=await call('/trip-templates',{bus_id:secondBus.id,trip_name:tag+'b',trip_type:'drop'},admin);
  const actor=await call('/users',{role:'conductor',full_name:tag,email:tag+'@example.invalid',password,trip_template_ids:[trip.id,second.id]},admin);
  const token=await login(actor.email);
  const ids={trip_template_id:trip.id,bus_id:bus.id};
  const point=sequence=>({sequence,elapsed_ms:(sequence-1)*3000,event_id:randomUUID(),
    latitude:10,longitude:20,accuracy:5,captured_at:new Date(Date.now()-6000+sequence*3000).toISOString()});
  const start={...ids,id:randomUUID(),point:point(1)};
  const root='/route-recordings',sync=root+'/'+start.id+'/sync';
  await call('/trips',{trip_template_id:trip.id},token,409);
  await call(root,start,admin,403);
  await call(root,start,south,403);
  const abort={...start,id:randomUUID(),point:point(1)};
  await call(root,abort,token);
  const abortSync=root+'/'+abort.id+'/sync';
  await call(abortSync,{points:[{...point(2),elapsed_ms:30001}],stops:[],status:'recording'},token,400);
  await call(abortSync,{points:[{...point(2),captured_at:abort.point.captured_at}],stops:[],status:'recording'},token,400);
  await call(abortSync,{points:[point(3)],stops:[],status:'recording'},token,409);
  await call(abortSync,{points:[],stops:[],status:'failed'},token);
  await call(abortSync,{points:[point(2)],stops:[],status:'recording'},token,409);
  start.point=point(1);
  await Promise.all([call(root,start,token),call(root,start,token)]);
  await call(root+'/'+start.id,undefined,south,404);
  await call(sync,{points:[],stops:[],status:'interrupted'},token);
  await call(root,{...start,id:randomUUID()},token,409);
  const batch={points:[point(2)],stops:[{event_id:randomUUID(),name:'Mall',point_sequence:1,
    sequence:1,captured_at:start.point.captured_at}],status:'recording'};
  const stale=new Date(Date.parse(start.point.captured_at)+3001).toISOString();
  for (const invalid of [{name:'   '},{captured_at:stale},{point_sequence:3}])
    await call(sync,{...batch,stops:[{...batch.stops[0],...invalid}]},token,400);
  const partial=await call(root+'/'+start.id,undefined,token);
  assert.equal(partial.points.length,1);
  assert.equal(partial.stops.length,0);
  assert.equal(partial.status,'interrupted');
  await call(sync,batch,token);
  await call(sync,batch,token);
  await call(sync,{...batch,points:[{...batch.points[0],latitude:11}]},token,409);
  const finish={points:[],stops:[],status:'completed',point_count:2,stop_count:1};
  await call(sync,{...finish,point_count:3},token,409);
  await call('/trips',{trip_template_id:trip.id},token,409);
  await call(sync,finish,token);
  await call(sync,finish,token);
  const result=await call(root+'/'+start.id,undefined,token);
  assert.equal(result.points.length,2);
  assert.equal(result.stops[0].name,'Mall');
  const template=(await call('/me/trip-templates',undefined,token)).find(x=>x.id===trip.id);
  assert.equal(template.route_recorded,true);
  assert.equal(template.stop_count,1);
  await call(sync,{...finish,stops:[{...batch.stops[0],event_id:randomUUID(),sequence:2}],stop_count:2},token,409);
  const mapped=(await call('/me/snapshot',undefined,token)).routes.find(r=>r.id===template.route_id);
  assert.deepEqual(mapped.geometry,{type:'LineString',coordinates:[[20,10],[20,10]]});
  assert.equal(mapped.distance_m,0);
  assert.equal((await call('/me/snapshot',undefined,south)).routes.some(r=>r.id===template.route_id),false);
  const stop=(await call('/route-stops?route_id='+template.route_id,undefined,admin))[0];
  await call('/route-stops/'+stop.id,{is_active:false},admin,409,'PATCH');
  const another={id:randomUUID(),trip_template_id:second.id,bus_id:second.bus_id,point:point(1)};
  await call(root,another,token);
  await call('/trips',{trip_template_id:trip.id},admin,409);
  await call(root+'/'+another.id+'/sync',{points:[],stops:[],status:'failed'},token);
  const assignment={trip_template_id:trip.id,assigned_route_stop_id:stop.id};
  await call('/conductors/'+actor.id,{trip_template_ids:[trip.id]},admin,200,'PATCH');
  await call(root,{...another,id:randomUUID(),point:point(1)},token,403);
  await call('/conductors/'+actor.id,{trip_template_ids:[trip.id,second.id]},admin,200,'PATCH');
  const student={admission_number:tag,full_name:tag,class_name:'3',trip_assignments:[assignment]};
  await call('/student-import',{rows:[{...student,trip_assignments:[{...assignment,trip_template_id:second.id}]}]},admin,400);
  await call('/student-import',{rows:[student]},admin);
  const journey=await call('/trips',{trip_template_id:trip.id},token);
  await call(root,{...another,id:randomUUID(),point:point(1)},token,409);
  assert.equal(journey.roster.length,1);
  assert.equal(journey.roster[0].assigned_route_stop_id,stop.id);
  assert.equal(journey.route_id,template.route_id);
  await call('/trips/'+journey.id+'/end',{},token);
  const next=await call('/trips',{trip_template_id:trip.id},token);
  assert.equal(next.route_id,journey.route_id);
  await call('/trips/'+next.id+'/end',{},token);
  const studentId=journey.roster[0].student_id;
  await call('/students/'+studentId,{trip_assignments:[]},admin,200,'PATCH');
  await call('/students/'+studentId,{trip_assignments:[assignment]},admin,200,'PATCH');
  const assigned=(await call('/student-assignments?student_id='+studentId,undefined,admin)).filter(x=>x.is_active);
  assert.equal(assigned.length,1);
  assert.equal(assigned[0].assigned_route_stop_id,stop.id);
  // Simulate a pre-036 template with an existing passenger stop.
  const legacy=await schoolTransaction(trip.school_id,actor.id,async c=>{
    const {copyRoute}=await import('./recorded-fixtures.js');
    const old=await copyRoute(c,template.route_id);
    await c.query('UPDATE trip_templates SET route_id=$1 WHERE id=$2',[old.id,second.id]);
    await c.query(`INSERT INTO student_trip_assignments(school_id,student_id,trip_template_id,route_id,assigned_route_stop_id)
      VALUES($1,$2,$3,$4,$5)`,[trip.school_id,studentId,second.id,old.id,old.stops[0].id]);
    return old;
  });
  const replacement={...another,id:randomUUID(),point:{...point(1),longitude:19.999}};
  await call(root,replacement,token);
  const upload=root+'/'+replacement.id+'/sync';
  const destination=point(2);
  const later={...finish,points:[destination],stops:[{...batch.stops[0],name:'New',point_sequence:2,event_id:randomUUID(),captured_at:destination.captured_at}]};
  const published=await call(upload,later,token);
  assert.notEqual(published.route_id,legacy.id);
  await call('/trips',{trip_template_id:second.id},token,409);
  const snapshot=await call('/me/snapshot',undefined,admin);
  const pending=snapshot.student_trip_assignments.find(a=>a.student_id===studentId&&a.needs_stop);
  assert.equal(pending.assigned_route_stop_id,legacy.stops[0].id);
  const newStop=snapshot.route_stops.find(s=>s.route_id===published.route_id);
  await call('/students/'+studentId,{trip_assignments:[assignment,{trip_template_id:second.id,assigned_route_stop_id:newStop.id}]},admin,200,'PATCH');
  const approved=await call('/trips',{trip_template_id:second.id},token);
  assert.equal(approved.roster[0].assigned_route_stop_id,newStop.id);
  assert.equal(snapshot.route_stops.filter(s=>s.route_id===published.route_id).length,1);
  const fix=(id,longitude)=>call('/trips/'+id+'/locations',{latitude:10,longitude,accuracy_meters:3,
    client_location_id:randomUUID(),device_recorded_at:new Date().toISOString()},token);
  const eta=id=>call('/trips/'+id+'/eta',undefined,token);
  await fix(approved.id,19.999);
  assert.deepEqual(await eta(approved.id),[]);
  await new Promise(resolve=>setTimeout(resolve,5500));
  await fix(approved.id,20);
  await call('/trips/'+approved.id+'/end',{},token);
  const history=await schoolTransaction(trip.school_id,actor.id,async c=>
    (await c.query('SELECT checkpoint,seconds FROM eta_observations WHERE trip_session_id=$1 ORDER BY checkpoint',[approved.id])).rows);
  assert.deepEqual(history.map(r=>r.checkpoint),[0,1]);
  const repeat=await call('/trips',{trip_template_id:second.id},token);
  await fix(repeat.id,19.999);
  const stored=await eta(repeat.id);
  assert.deepEqual(await call('/trips/'+repeat.id+'/eta',undefined,south),[]);
  assert.equal(stored[0]?.eta_quality,'projected');
  assert.equal('checkpoint' in stored[0],false);
  await schoolTransaction(trip.school_id,actor.id,async c=>{
    const {rows}=await c.query('SELECT segment_seconds FROM trip_stop_progress WHERE trip_session_id=$1',[repeat.id]);
    assert.equal(rows[0].segment_seconds,history[0].seconds);
  });
  assert.equal(stored.length,1);
  assert.equal(stored[0].remaining_seconds,history[1].seconds);
  assert.equal(stored[0].route_stop_id,newStop.id);
  await new Promise(resolve=>setTimeout(resolve,8000));
  await fix(repeat.id,20);
  await call('/trips/'+repeat.id+'/end',{},token);
  await schoolTransaction(trip.school_id,actor.id,async c=>{
    const input={school_id:trip.school_id,trip_type_snapshot:'drop',route_id:published.route_id,
      latitude:10,longitude:19.999,accuracy_meters:3};
    const target={sequence:1,route_stop_id:newStop.id};
    const samples=(await c.query('SELECT seconds FROM eta_observations WHERE route_stop_id=$1 AND checkpoint=1',[newStop.id])).rows;
    assert.equal(samples.length,2);
    assert.equal(await remaining(c,input,null,target),Math.round((samples[0].seconds+samples[1].seconds)/2));
    assert.equal(await remaining(c,{...input,trip_type_snapshot:'pickup'},null,target),null);
    assert.equal(await remaining(c,{...input,route_id:journey.route_id},null,target),null);
  });
  await call('/students/'+studentId,{trip_assignments:[assignment]},admin,200,'PATCH');
  const final=(await call('/me/snapshot',undefined,admin)).student_trip_assignments.filter(a=>a.student_id===studentId&&a.is_active);
  assert.deepEqual(final.map(a=>a.trip_template_id),[trip.id]);
});
