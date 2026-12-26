import assert from 'node:assert/strict';
import {test,after} from 'node:test';
import {readFileSync} from 'node:fs';
import {randomUUID,randomBytes,createHash} from 'node:crypto';
import pg from 'pg';
import {appConfig,ownerConfig,TEST_DATABASE} from './helpers.js';
import {buildMasterData,demoId,seedOakridge} from '../database/seeds/oakridge.js';
Object.assign(process.env,{NODE_ENV:'test',DB_HOST:appConfig.host,DB_PORT:String(appConfig.port),DB_NAME:TEST_DATABASE,DB_USER:appConfig.user,DB_PASSWORD:appConfig.password,ENABLE_OAKRIDGE_DEMO_OTP:'true'});
const {app}=await import('../src/app.js');
const {pool,schoolTransaction}=await import('../src/config/database.js');
after(()=>pool.end());
test('Oakridge master data fits seats and keeps siblings on the same bus and stop',()=>{
  const data=buildMasterData();
  assert.equal(data.users.length,943); assert.equal(data.students.length,1200);
  assert.equal(data.users.filter(u=>u.assignment==='Backup').length,10);
  assert.equal(new Set(data.users.map(u=>demoId(u.key))).size,943);
  const families=new Map();
  for(const s of data.students){const key=`${s.bus}:${s.stop}`;if(families.has(s.parent)) assert.equal(families.get(s.parent),key);families.set(s.parent,key);}
  assert.equal(families.size,900);
  for(const b of data.buses) assert.ok(data.students.filter(s=>s.bus===b.number).length<=b.capacity);
});
test('Oakridge seed is idempotent; real operations and authorized reset are isolated',async()=>{
  const credentials=JSON.parse(readFileSync(new URL('../private/oakridge-test-credentials.json',import.meta.url)));
  const owner=new pg.Client(ownerConfig); await owner.connect();
  const server=app.listen(0,'127.0.0.1'); await new Promise(resolve=>server.once('listening',resolve));
  const base=`http://127.0.0.1:${server.address().port}/api/v1`;
  const call=async(path,method='GET',body,token)=>{
    const response=await fetch(base+path,{method,headers:{'content-type':'application/json',...(token?{authorization:`Bearer ${token}`}:{})},body:body?JSON.stringify(body):undefined});
    return {status:response.status,body:await response.json()};
  };
  const login=async key=>{
    const c=credentials.find(c=>c.key===key);
    const r=await call('/auth/login','POST',{school_code:'DEMO-OAK-001',email:c.email,password:c.password,device_id:'integration'});
    assert.equal(r.status,200,JSON.stringify(r.body)); return r.body.token;
  };
  try{
    await seedOakridge(owner,credentials); await seedOakridge(owner,credentials);
    const {recordedFixture}=await import('./recorded-fixtures.js');
    await schoolTransaction(demoId('school'),demoId('admin:1'),async client=>{
      await client.query('UPDATE trip_templates t SET conductor_user_id=a.user_id FROM bus_staff_assignments a WHERE a.bus_id=t.bus_id AND a.is_active');
      const trips=await client.query("SELECT * FROM recorded_templates WHERE trip_type='pickup' AND NOT route_recorded");
      for (const trip of trips.rows) await recordedFixture(client,trip,trip.route_id,trip.conductor_user_id);
    });
    const admin=await login('admin:1'),conductor=await login('conductor:1');
    assert.equal((await call('/demo/reset','POST',{confirmation:'DEMO-OAK-001'},conductor)).status,403);
    assert.equal((await call('/demo/reset','POST',{confirmation:'wrong'},admin)).status,400);
    let reset=await call('/demo/reset','POST',{confirmation:'DEMO-OAK-001'},admin);
    assert.equal(reset.status,200,JSON.stringify(reset.body));
    const fresh=await login('conductor:1');
    const snapshot=(await call('/me/snapshot','GET',null,admin)).body;
    assert.equal(snapshot.students.length,1200); assert.equal(snapshot.buses.length,30);
    assert.equal(snapshot.trip_templates.length,60); assert.equal(snapshot.stops.length,240);
    assert.equal(snapshot.trip_sessions.length,0); assert.equal(snapshot.attendance.length,0);assert.equal(snapshot.bus_live_state.length,0);
    const driver=(await call('/me/snapshot','GET',null,fresh)).body;
    assert.equal(driver.students.length,40);assert.equal(driver.trip_templates.length,2);
    const demoBody={school_code:'DEMO-OAK-001',phone_number:'0000000000',admission_number:'OAK-0001'};
    for (const path of ['request','verify'])
      assert.equal((await call('/auth/demo-parent/'+path,'POST',demoBody)).status,404);
    const child=snapshot.students.find(s=>s.admission_number===demoBody.admission_number);
    const password=crypto.randomUUID().slice(0,12);
    assert.equal((await call('/students/'+child.id+'/reset-credential','POST',{password},admin)).status,200);
    const parent=await call('/auth/login','POST',{school_code:demoBody.school_code,
      admission_number:demoBody.admission_number,password,device_id:'integration'});
    assert.equal(parent.status,200);
    process.env.NODE_ENV='production';
    try {
      for(const token of [admin,parent.body.token])assert.equal((await call('/me','GET',null,token)).status,401);
      const c=credentials.find(c=>c.key==='admin:1');
      assert.equal((await call('/auth/login','POST',{school_code:demoBody.school_code,email:c.email,password:c.password,device_id:'test'})).status,401);
    }finally{process.env.NODE_ENV='test'}
    const linkedSnapshot=await call('/me/snapshot','GET',null,parent.body.token);
    assert.equal(linkedSnapshot.status,200);
    assert.equal(linkedSnapshot.body.actor.role,'parent');
    assert.equal(linkedSnapshot.body.parent_student_links.length,2);
    for(const child of linkedSnapshot.body.students)assert.equal((await call('/me/features?student_id='+child.id,'GET',null,parent.body.token)).status,200);
    assert.equal((await call('/me/children','GET',null,parent.body.token)).body.length,2);
    assert.equal((await call('/students','GET',null,parent.body.token)).status,403);
    const template=driver.trip_templates.find(t=>t.trip_type==='pickup');
    const start=await call('/trips','POST',{trip_template_id:template.id},fresh);
    assert.equal(start.status,200,JSON.stringify(start.body));
    assert.equal((await call('/trips','POST',{trip_template_id:template.id},fresh)).status,409);
    const roster=(await call(`/trips/${start.body.id}/roster`,'GET',null,fresh)).body;
    const event={student_id:roster[0].student_id,client_event_id:randomUUID(),expected_version:0,device_recorded_at:new Date().toISOString(),action:'mark_boarded'};
    const marked=await call(`/trips/${start.body.id}/attendance-events`,'POST',event,fresh);
    assert.equal(marked.status,200,JSON.stringify(marked.body));
    const undone=await call(`/trips/${start.body.id}/attendance-events`,'POST',{...event,client_event_id:randomUUID(),expected_version:1,action:'undo',undo_of_event_id:marked.body.event.id},fresh);
    assert.equal(undone.status,200,JSON.stringify(undone.body));
    const other=await login('conductor:2');
    // Oakridge deliberately excludes fleet OTP delivery. Seed a test-only session
    // to exercise authorization against its large synthetic dataset.
    const fleetId=demoId('fleet:1');
    const schoolId=(await pool.query("SELECT id FROM schools WHERE school_code='DEMO-OAK-001'")).rows[0].id;
    const fleet=randomBytes(32).toString('base64url');
    await schoolTransaction(schoolId,fleetId,c=>c.query(`INSERT INTO auth_sessions
      (user_id,school_id,refresh_token_hash,device_id,expires_at) VALUES($1,$2,$3,'integration',now()+interval '1 hour')`,
      [fleetId,schoolId,createHash('sha256').update(fleet).digest('hex')]));
    assert.equal((await call('/buses','GET',null,fleet)).status,200);
    assert.equal((await call('/buses','POST',{},fleet)).status,403);
    assert.equal((await call('/parent-links','GET',null,fleet)).status,403);
    const otherTemplates=(await call('/me/trip-templates','GET',null,other)).body;
    const unrelated=await call('/trips','POST',{trip_template_id:otherTemplates.find(t=>t.route_recorded).id},other);
    assert.equal(unrelated.status,200);
    for (const resource of ['roster','attendance-events','eta']) {
      assert.deepEqual(await call(`/trips/${start.body.id}/${resource}`,'GET',null,other),{status:200,body:[]});
    }
    assert.equal((await call(`/trips/${start.body.id}/attendance-events`,'POST',event,other)).status,404);
    assert.equal((await call(`/trips/${unrelated.body.id}/attendance-events`,'POST',{...event,trip_id:start.body.id},fresh)).status,400);
    const location={type:'location',client_location_id:randomUUID(),latitude:12.91,longitude:77.51,device_recorded_at:new Date().toISOString()};
    assert.equal((await call(`/trips/${unrelated.body.id}/locations`,'POST',location,fresh)).status,404);
    const batch=await call('/sync','POST',{events:[{...location,trip_id:start.body.id},{...location,trip_id:unrelated.body.id}]},fresh);
    assert.deepEqual(batch.body.results.map(result=>result.ok),[true,false]);
    const children=(await call('/me/children','GET',null,parent.body.token)).body;
    const unlinked=snapshot.students.find(student=>!children.some(child=>child.id===student.id));
    assert.deepEqual(await call(`/me/children/${unlinked.id}/status`,'GET',null,parent.body.token),{status:200,body:null});
    assert.equal((await call(`/me/children/${unlinked.id}/notification-preferences`,'PATCH',{picked_enabled:false},parent.body.token)).status,403);
    assert.equal((await call(`/me/children/${children[0].id}/stop`,'PUT',{trip_template_id:otherTemplates[0].id,route_stop_id:driver.route_stops[0].id},parent.body.token)).status,403);

    if(process.env.MEASURE_LOCAL==='1'){
      const {measure}=await import('./local-workload.js');
      await measure({base,call,admin,fleet,parent:parent.body.token,child:children[0].id,
        buses:[[start.body.id,fresh],[unrelated.body.id,other]],pool,schoolTransaction,roster,busId:start.body.bus_id,eventId:event.client_event_id,parentId:parent.body.user_id});
    }
    const readStream=async token=>{
      const response=await fetch(base+'/events',{headers:{authorization:`Bearer ${token}`},signal:AbortSignal.timeout(15_000)});
      assert.equal(response.status,200);
      const reader=response.body.getReader();
      let text='';
      while (!text.includes('\n\n')) {
        const chunk=await reader.read();
        assert.equal(chunk.done,false);
        text+=Buffer.from(chunk.value).toString();
      }
      return {reader,rows:JSON.parse(text.split('\n')[1].slice(6))};
    };
    const conductorStream=await readStream(fresh);
    const parentStream=await readStream(parent.body.token);
    const otherStream=await readStream(other);
    const otherActor=(await call('/me','GET',null,other)).body;
    const assignmentIds=await schoolTransaction(otherActor.schoolId,otherActor.userId,async client=>
      (await client.query('UPDATE bus_staff_assignments SET is_active=false WHERE user_id=$1 AND bus_id=$2 AND is_active RETURNING id',
        [otherActor.userId,unrelated.body.bus_id])).rows.map(row=>row.id));
    try {
      assert.deepEqual([...new Set(conductorStream.rows.map(row=>row.trip_id))],[start.body.id]);
      assert.ok(parentStream.rows.length);
      assert.ok(parentStream.rows.every(row=>row.trip_id===start.body.id&&children.some(child=>child.id===row.student_id)));
      assert.equal((await call('/auth/logout','POST',{},parent.body.token)).status,200);
      const session=(await call('/me','GET',null,fresh)).body;
      await owner.query("UPDATE auth_sessions SET created_at=now()-interval '2 minutes',expires_at=now()-interval '1 minute' WHERE id=$1",[session.sessionId]);
      assert.equal((await call('/me','GET',null,fresh)).status,401);
      assert.equal((await call('/me','GET',null,parent.body.token)).status,401);
      assert.ok(assignmentIds.length);
      assert.deepEqual((await call('/trips','GET',null,other)).body,[]);
      const closures=await Promise.all([conductorStream.reader.read(),parentStream.reader.read(),otherStream.reader.read()]);
      assert.ok(closures.every(chunk=>chunk.done));
    } finally {
      await Promise.allSettled([conductorStream.reader.cancel(),parentStream.reader.cancel(),otherStream.reader.cancel()]);
      await schoolTransaction(otherActor.schoolId,otherActor.userId,client=>
        client.query('UPDATE bus_staff_assignments SET is_active=true WHERE id=ANY($1::uuid[])',[assignmentIds]));
    }
    await seedOakridge(owner,credentials);
    assert.equal((await call('/me/snapshot','GET',null,admin)).body.trip_sessions.length,2);
    reset=await call('/demo/reset','POST',{confirmation:'DEMO-OAK-001'},admin);
    assert.equal(reset.status,200,JSON.stringify(reset.body));
    assert.equal((await call('/me','GET',null,other)).status,401);
    const clean=(await call('/me/snapshot','GET',null,admin)).body;
    assert.equal(clean.attendance.length,0);assert.equal(clean.trip_sessions.length,0);assert.equal(clean.students.length,1200);
  }finally{await owner.end();await new Promise(resolve=>server.close(resolve));}
});

