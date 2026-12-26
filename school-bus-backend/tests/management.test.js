import { recordedFixture, copyRoute } from './recorded-fixtures.js';
import assert from 'node:assert/strict';
import { test, after } from 'node:test';
import { randomUUID } from 'node:crypto';
import { appConfig, TEST_DATABASE } from './helpers.js';

Object.assign(process.env, { DB_HOST:appConfig.host, DB_PORT:String(appConfig.port), DB_NAME:TEST_DATABASE,
  DB_USER:appConfig.user, DB_PASSWORD:appConfig.password });
const { app } = await import('../src/app.js');
const { pool, schoolTransaction } = await import('../src/config/database.js');
const { passwordHash } = await import('../src/api.js');
after(() => pool.end());

test('management validates, scopes, audits and preserves operational history', async t => {
  const tag = randomUUID();
  const password = tag.slice(0,12);
  const server = app.listen(0,'127.0.0.1');
  await new Promise(resolve=>server.once('listening',resolve));
  t.after(()=>new Promise(resolve=>server.close(resolve)));
  const base = 'http://127.0.0.1:'+server.address().port+'/api/v1';
  const call = async (path,status=200,method='GET',body,token=admin.token) => {
    const result = await fetch(base+path,{method,headers:{'content-type':'application/json',...(token?{authorization:'Bearer '+token}:{})},
      body:body===undefined?undefined:JSON.stringify(body)});
    const json = await result.json();
    assert.equal(result.status,status,JSON.stringify(json));
    return json;
  };
  const login = (email,school_code='DEMO-NORTH',pass=password,status=200)=>call('/auth/login',status,'POST',{email,password:pass,school_code,device_id:tag},null);
  for (const n of [1,2,3]) {
    await pool.query('UPDATE users SET password_hash=$1 WHERE email=$2',[passwordHash(password),'demo.person'+n+'@example.invalid']);
  }
  const admin = await login('demo.person1@example.invalid');
  const nextLoginWindow = Date.now()+60_000;
  const south = await login('demo.person2@example.invalid','DEMO-SOUTH');
  const create = (path,body,status=200)=>call(path,status,'POST',body);
  const patch = (path,body,status=200)=>call(path,status,'PATCH',body);
  const fleetProfile=(await call('/staff?role=fleet_manager')).find(row=>row.email==='demo.person3@example.invalid');
  const fleetLogin=async phone_number=>{
    await patch('/fleet-managers/'+fleetProfile.id,{phone_number});
    await create('/fleet-managers/'+fleetProfile.id+'/reset-credential',{password});
    return call('/auth/login',200,'POST',{school_code:'DEMO-NORTH',staff_code:fleetProfile.display_code,
      role:'fleet_manager',password,device_id:tag},null);
  };
  const fixturePhone='+1444'+parseInt(tag.slice(0,8),16);
  const fleet = await fleetLogin(fixturePhone);
  await login('demo.person3@example.invalid','DEMO-NORTH',password,401);
  await call('/auth/login',401,'POST',{school_code:'DEMO-NORTH',staff_code:fleetProfile.display_code,password,device_id:tag},null);
  const studentRow = n=>({full_name:'Synthetic '+tag,admission_number:tag+n,class_name:'7'});
  await create('/students',{full_name:'Missing'},400);
  for(const field of ['__proto__','constructor','prototype','school_id','role']){
    await create('/students',{...studentRow('unsafe'),[field]:south.school_id},400);
  }
  await call('/students/invalid-id',400);
  await call('/students',403,'POST',studentRow('no'),fleet.token);
  const student = await create('/students',studentRow('A'));
  await create('/students',studentRow('A'),409);
  await call('/students/'+student.id,404,'GET',undefined,south.token);
  await call('/students/'+student.id,404,'PATCH',{class_name:'6'},south.token);
  assert.equal((await call('/students?q='+tag+'&class_name=7&limit=1'))[0].id,student.id);
  assert.deepEqual(await call('/students?q='+tag+'&limit=1&offset=1'),[]);
  await call('/students?limit=201',400);
  await create('/guardian-contacts',{student_id:student.id,guardian_name:'Synthetic',phone_number:'invalid',relationship:'guardian'},400);
  const guardian = await create('/guardian-contacts',{student_id:student.id,guardian_name:'Synthetic',phone_number:'+15550001122',relationship:'guardian'});
  await call('/guardian-contacts/'+guardian.id,403,'GET',undefined,fleet.token);
  await patch('/guardian-contacts/'+guardian.id,{is_authorized:false});
  const provision = (role)=>create('/users',{email:role+'-'+tag+'@example.invalid',full_name:'Synthetic '+role,password,role,phone_number:role==='parent'?'+1555'+String(BigInt('0x'+tag.slice(0,8))):null});
  const crew = await provision('conductor');
  const parent = await provision('parent');
  await create('/parent-links',{student_id:student.id,parent_user_id:crew.id,relationship:'parent'},400);
  const link = await create('/parent-links',{student_id:student.id,parent_user_id:parent.id,relationship:'parent',verification_status:'verified'});
  assert.ok(link.verified_at);
  await create('/buses',{school_bus_number:tag,registration_number:tag},400);
  await create('/stops',{stop_name:tag},400);
  const bus = await create('/buses',{school_bus_number:tag,registration_number:tag,capacity:30});
  const route = await create('/routes',{route_name:tag});
  await create('/stops',{stop_name:'Malformed',latitude:91,longitude:30},400);
  const stop = await create('/stops',{stop_name:tag,latitude:10,longitude:30});
  const second = await create('/stops',{stop_name:tag+'B',latitude:10,longitude:31});
  const firstLink = await create('/route-stops',{route_id:route.id,stop_id:stop.id,stop_sequence:1,average_travel_seconds_from_previous_stop:60});
  const extraRoute=await create('/routes',{route_name:randomUUID()});
  const extraStop=await create('/route-stops',{route_id:extraRoute.id,stop_id:stop.id,stop_sequence:1,average_travel_seconds_from_previous_stop:90});
  const destination='/routes/'+extraRoute.id+'/school-destination';
  await call(destination,403,'PUT',{route_stop_id:extraStop.id},fleet.token);
  await call(destination,404,'PUT',{route_stop_id:extraStop.id},south.token);
  await call(destination,404,'PUT',{route_stop_id:randomUUID()});
  await call(destination,200,'PUT',{route_stop_id:extraStop.id});
  assert.equal((await call('/school/dashboard-config')).destinations[extraRoute.id],extraStop.id);
  await call('/school/dashboard-config',403,'GET',undefined,fleet.token);
  await call(destination,200,'PUT',{route_stop_id:null});
  const secondLink = await create('/route-stops',{route_id:route.id,stop_id:second.id,stop_sequence:2,average_travel_seconds_from_previous_stop:120});
  // The offline recovery fixture starts a synthetic trip two days before today.
  const staff = await create('/staff-assignments',{bus_id:bus.id,user_id:crew.id,
    assigned_from:new Date(Date.now()-3*86400000).toISOString()});
  await create('/staff-assignments',{bus_id:bus.id,user_id:crew.id},409);
  await call('/routes/'+route.id+'/school-destination',200,'PUT',{route_stop_id:secondLink.id});
  assert.equal((await call('/school/dashboard-config')).destinations[route.id],secondLink.id);
  const templateInput = {bus_id:bus.id,conductor_user_id:crew.id,trip_name:tag,trip_type:'pickup',scheduled_departure_time:'07:10'};
  const draftInput={bus_id:bus.id,trip_type:'drop',trip_name:tag+' draft',conductor_user_id:crew.id};
  const draftTrip=await create('/trip-templates',draftInput);
  assert.equal((await call('/trip-templates/'+draftTrip.id)).route_id,null);
  await create('/trip-templates',draftInput,409);
  await create('/trips',{trip_template_id:draftTrip.id},409);
  const foreignRoute=await call('/routes',200,'POST',{route_name:tag},south.token);
  for(const route_id of ['invalid',randomUUID(),foreignRoute.id]){
    await create('/trip-templates',{...draftInput,route_id},400);
    await patch('/trip-templates/'+draftTrip.id,{route_id},400);
  }
  await patch('/trip-templates/'+draftTrip.id,{route_id:route.id},400);
  assert.equal((await call('/trip-templates/'+draftTrip.id)).route_id,null);
  await patch('/trip-templates/'+draftTrip.id,{is_active:false});
  const draft=await create('/trip-templates',templateInput);
  const template = await schoolTransaction(admin.school_id,admin.user_id,c=>recordedFixture(c,draft,route.id,crew.id));
  await create('/trip-templates',templateInput,409);
  await create('/trip-templates',{...templateInput,operating_days:[2,2]},400);
  await create('/student-assignments',{student_id:student.id,trip_template_id:template.id,route_id:route.id,assigned_route_stop_id:randomUUID()},400);
  await create('/student-assignments',{student_id:student.id,trip_template_id:template.id,route_id:route.id,assigned_route_stop_id:firstLink.id});
  const crewSession = await login(crew.email);
  assert.equal((await patch('/conductors/'+crew.id,{full_name:'Updated crew'})).full_name,'Updated crew');
  await t.test('trip recovery, attendance races, rollback, parent and staff projections',async child=>{
    const {lifecycle}=await import('./lifecycle.js');
    await lifecycle(child,{call,create,patch,base,admin,south,fleet,crewSession,parent,student,template,bus,route,firstLink,secondLink,schoolTransaction});
  });
  let replay;
  await t.test('offline commit, ordering, isolation, history and process restart',async child=>{
    const {offline}=await import('./offline.js');
    replay=await offline(child,{call,admin,south,crewSession,student,template,schoolTransaction});
  });
  await t.test('roster capacity, competing buses and deactivated starter',async()=>{
    await patch('/buses/'+bus.id,{capacity:1},409);
    const number=randomUUID();
    const other=await create('/buses',{school_bus_number:number,registration_number:number,capacity:1});
    const operator=await create('/users',{role:'conductor',full_name:number,password});
    const input={bus_id:other.id,conductor_user_id:operator.id,trip_name:number,trip_type:'pickup'};
    const alternate=await create('/trip-templates',input);
    await create('/trip-templates',input,409);
    const copied=await schoolTransaction(admin.school_id,admin.user_id,async c=>{
      const r=await copyRoute(c,route.id);
      await recordedFixture(c,alternate,r.id,operator.id);
      return r;
    });
    const assignment={student_id:student.id,trip_template_id:alternate.id,route_id:copied.id,assigned_route_stop_id:copied.stops[0].id};
    const {student_id,...transport}=assignment;
    const batch=[1,2].map(n=>({admission_number:number+n,full_name:'Imported',class_name:'7',assignment:transport}));
    assert.equal((await create('/student-import',{rows:batch,preview:true})).errors[0].row,2);
    assert.equal((await create('/student-import',{rows:batch},400)).imported,0);
    await create('/student-assignments',assignment);
    const extra=await create('/students',{full_name:'Extra',admission_number:number,class_name:'7'});
    await create('/student-assignments',{...assignment,student_id:extra.id},409);
    const results=await Promise.all([template,alternate].map(async item=>{
      const response=await fetch(base+'/trips',{method:'POST',headers:{authorization:'Bearer '+admin.token,
        'content-type':'application/json'},body:JSON.stringify({trip_template_id:item.id})});
      return {status:response.status,data:await response.json()};
    }));
    assert.deepEqual(results.map(x=>x.status).sort(),[200,409]);
    assert.match(results.find(x=>x.status===409).data.error.message,/another active trip/);
    await create('/trips/'+results.find(x=>x.status===200).data.id+'/end',{});
    const session=await call('/trips',200,'POST',{trip_template_id:alternate.id},fleet.token);
    const profile='/fleet-managers/'+fleet.user_id;
    await patch(profile,{is_active:false});
    try {
      assert.equal((await create('/trips/'+session.id+'/end',{})).status,'completed');
    } finally {
      await patch(profile,{is_active:true});
      Object.assign(fleet,await fleetLogin('+1666'+parseInt(tag.slice(0,8),16)));
    }
    const restarted=await create('/trips',{trip_template_id:alternate.id});
    await create('/trips/'+restarted.id+'/end',{});
  });
  await patch('/staff-assignments/'+staff.id,{assigned_until:new Date(Date.now()+360000).toISOString()});
  const trip = await call('/trips',200,'POST',{trip_template_id:template.id},crewSession.token);
  await patch('/staff-assignments/'+staff.id,{assigned_until:new Date(Date.now()+30000).toISOString()},409);
  await schoolTransaction(admin.school_id,admin.user_id,async client=>{
    await client.query(`UPDATE bus_staff_assignments a SET assigned_until=t.started_at+interval '1 microsecond'
      FROM trip_sessions t WHERE a.id=$1 AND t.id=$2`,[staff.id,trip.id]);
  });
  await call('/trips/'+trip.id+'/heartbeat',404,'POST',{},crewSession.token);
  await call('/staff-assignments/'+staff.id,403,'PATCH',{assigned_until:null},crewSession.token);
  await patch('/staff-assignments/'+staff.id,{assigned_until:null});
  await call('/trips/'+trip.id+'/heartbeat',200,'POST',{},crewSession.token);
  const paged=await call('/me/snapshot?limit=1&offset=0',200,'GET',undefined,crewSession.token);
  assert.ok(paged.trip_sessions.some(s=>s.id===trip.id));
  assert.equal(paged.trip_sessions.filter(s=>s.status==='completed').length,1);
  assert.ok(paged.attendance.every(a=>paged.trip_sessions.some(s=>s.id===a.trip_session_id)));
  await call('/me/snapshot?limit=201',400);
  await patch('/buses/'+bus.id,{is_active:false},409);
  await patch('/students/'+student.id,{is_active:false},409);
  await patch('/staff-assignments/'+staff.id,{is_active:false},409);
  await patch('/trip-templates/'+template.id,{is_active:false},409);
  await call('/routes/'+route.id+'/stop-order',409,'PUT',{stop_ids:[secondLink.id,firstLink.id]});
  await create('/trips/'+trip.id+'/locations',{latitude:0,longitude:0,device_recorded_at:new Date().toISOString(),client_location_id:randomUUID()});
  assert.deepEqual((await call('/trips/'+trip.id+'/eta')).map(r=>r.route_stop_id),[firstLink.id,secondLink.id]);
  await patch('/route-stops/'+firstLink.id,{is_active:false},409);
  await create('/trips/'+trip.id+'/end',{});
  await patch('/route-stops/'+secondLink.id,{is_active:false},409);
  await patch('/students/'+student.id,{is_active:false});
  const history = await schoolTransaction(admin.school_id, admin.user_id, async client=>
    (await client.query('SELECT stop_sequence FROM trip_stop_progress WHERE trip_session_id=$1 AND route_stop_id=$2',[trip.id,secondLink.id])).rows[0]);
  assert.equal(history.stop_sequence,2);
  const newBus = await create('/buses',{school_bus_number:tag+'2',registration_number:tag+'2',capacity:30});
  await create('/staff-assignments/'+staff.id+'/reassign',{bus_id:newBus.id,user_id:crew.id},409);
  await patch('/conductors/'+crew.id,{is_active:false},409);
  await patch('/trip-templates/'+template.id,{conductor_user_id:null});
  const moved = await create('/staff-assignments/'+staff.id+'/reassign',{bus_id:newBus.id,user_id:crew.id});
  assert.deepEqual((await call('/sync',200,'POST',{events:replay},crewSession.token)).results.map(x=>x.outcome),['unauthorized','unauthorized']);
  assert.equal(moved.bus_id,newBus.id);
  assert.equal((await call('/staff-assignments/'+staff.id)).is_active,false);
  const reset = '00!x';
  const resetPath='/conductors/'+crew.id+'/reset-credential';
  await call(resetPath,404,'POST',{password:reset},south.token);
  await call(resetPath,403,'POST',{password:reset},crewSession.token);
  for(const length of [0,1,3,13,30]) await create(resetPath,{password:'x'.repeat(length)},400);
  for(const length of [8,12]) await create(resetPath,{password:'x'.repeat(length)});
  await create('/conductors/'+crew.id+'/reset-credential',{password:reset});
  await call('/me',401,'GET',undefined,crewSession.token);
  // Fast runs can reach the ten-login IP limit before the credential and feature checks.
  if (Date.now()<nextLoginWindow) await new Promise(resolve=>setTimeout(resolve,nextLoginWindow-Date.now()));
  await login(crew.email,'DEMO-NORTH',password,401);
  const replacementSession = await login(crew.email,'DEMO-NORTH',reset);
  await patch('/conductors/'+crew.id,{is_active:false});
  await patch('/conductors/'+crew.id,{is_active:true});
  await call('/me',401,'GET',undefined,replacementSession.token);
  assert.equal((await call('/staff?role=conductor')).find(row=>row.id===crew.id).password_hash,undefined);
  await t.test('feature defaults, role gates, overrides, isolation and audit',async()=>{
    const endpoint='/school/features/conductor/'+crew.id;
    const features='/school/features';
    const current=await login(crew.email,'DEMO-NORTH',reset);
    const mine=()=>call('/me/features',200,'GET',undefined,current.token);
    assert.equal((await mine())['conductor.tripStart'],true);
    await call(features,403,'PATCH',{'conductor.tripStart':true},fleet.token);
    await call(endpoint,403,'PUT',{tripStart:true},current.token);
    await call(endpoint,404,'PUT',{tripStart:false},south.token);
    await call(endpoint,400,'PUT',{disabledAccountBlock:false});
    await call(features,400,'PATCH',{'schoolDashboard.featureControlSecurity':false});
    try {
      await patch(features,{'conductor.tripStart':false});
      assert.equal((await mine())['conductor.tripStart'],false);
      await call(endpoint,200,'PUT',{tripStart:true});
      assert.equal((await mine())['conductor.tripStart'],true);
      await call('/students',403,'GET',undefined,current.token);
      await call('/trips',404,'POST',{trip_template_id:template.id},current.token);
      await patch(features,{'conductor.appPermissions.busApp':false});
      assert.equal((await mine())['conductor.tripStart'],false);
      await call('/trips',403,'POST',{trip_template_id:template.id},current.token);
      assert.equal((await call(features,200,'GET',undefined,south.token))['conductor.tripStart'],true);
      await patch(features,{'fleetManager.liveMap':false});
      await call('/fleet/live',403,'GET',undefined,fleet.token);
      assert.deepEqual((await call('/me/snapshot',200,'GET',undefined,fleet.token)).bus_live_state,[]);
      const studentPolicy='/school/features/student/'+student.id;
      const saved=await call(studentPolicy,200,'PUT',{etaVisibility:false});
      assert.equal(saved.effective['parentApp.etaVisibility'],false);
      await call(studentPolicy,200,'PUT',{});
      assert.ok(await schoolTransaction(admin.school_id,admin.user_id,async client=>
        (await client.query("SELECT 1 FROM audit_logs WHERE entity_type='feature_conductor' AND entity_id=$1",[crew.id])).rowCount));
    } finally {
      await call(endpoint,200,'PUT',{});
      await patch(features,{'conductor.tripStart':true,'conductor.appPermissions.busApp':true,'fleetManager.liveMap':true});
    }
  });
  const original = await call('/school/settings');
  assert.match(original.display_code,/^sch-[1-9]\d{2,}$/);
  try {
    assert.equal((await patch('/school/settings',{address:'Synthetic test'})).address,'Synthetic test');
    await patch('/school/features',{'schoolDashboard.studentManagement':false});
    await call('/students',403);
    await call('/students',200,'GET',undefined,south.token);
    await patch('/school/features',{'conductor.disabledAccountBlock':false},400);
    await patch('/school/features',{'conductor.tripStart':false});
    const enabledSession = await login(crew.email,'DEMO-NORTH',reset);
    await call('/trips',403,'POST',{trip_template_id:template.id},enabledSession.token);
  } finally {
    await patch('/school/features',{'schoolDashboard.studentManagement':true,'conductor.tripStart':true});
    await patch('/school/settings',{address:original.address});
  }
  assert.equal((await create('/student-import',{preview:true,rows:[studentRow('B'),studentRow('B')]})).errors[0].row,2);
  const invalid = await create('/student-import',{rows:[studentRow('B'),studentRow('A')]},400);
  assert.equal(invalid.imported,0);
  assert.equal((await call('/students?q='+tag)).length,1);
  assert.equal((await create('/student-import',{rows:[studentRow('B')]})).imported,1);
  assert.ok((await call('/school/export/attendance?limit=200&from='+encodeURIComponent(trip.started_at))).some(row=>row.trip_session_id===trip.id));
  await call('/school/export/students',403,'GET',undefined,fleet.token);
  assert.ok(await schoolTransaction(admin.school_id,admin.user_id,async client=>
    (await client.query("SELECT 1 FROM audit_logs WHERE entity_id=$1 AND action='create'",[student.id])).rowCount));
});


