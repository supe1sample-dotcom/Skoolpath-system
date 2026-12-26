import assert from 'node:assert/strict';
import {test} from 'node:test';
import {once} from 'node:events';
import {randomUUID} from 'node:crypto';
import {appConfig,TEST_DATABASE,inRollback,ownerConfig,randomCode} from './helpers.js';

Object.assign(process.env,{DB_HOST:appConfig.host,DB_PORT:String(appConfig.port),DB_NAME:TEST_DATABASE,
  DB_USER:appConfig.user,DB_PASSWORD:appConfig.password});
const {app}=await import('../src/app.js');
const {pool,schoolTransaction}=await import('../src/config/database.js');
const {passwordHash}=await import('../src/api.js');

test('dashboard staff codes and partial student imports',async t=>{
  const server=app.listen(0,'127.0.0.1');
  t.after(async()=>{
    await new Promise(resolve=>server.close(resolve));
    await pool.end();
  });
  await once(server,'listening');
  const url='http://127.0.0.1:'+server.address().port+'/api/v1';
  const tag=randomUUID(), password=tag.slice(0,12);
  const call=async(path,token,body,status=200,method=body?'POST':'GET')=>{
    const result=await fetch(url+path,{method,headers:{'content-type':'application/json',
      ...(token?{authorization:'Bearer '+token}:{})},body:body?JSON.stringify(body):undefined});
    const json=await result.json();
    assert.equal(result.status,status,path+' '+(json.error?.message??result.status));
    return json;
  };
  const login=(fields,status=200)=>call('/auth/login',null,{school_code:'DEMO-NORTH',password,device_id:tag,...fields},status);
  const email='demo.person1@example.invalid';
  await pool.query('UPDATE users SET password_hash=$1 WHERE email=$2',[passwordHash(password),email]);
  const admin=await login({email});
  const request=(path,body,status,method)=>call(path,admin.token,body,status,method);
  const scoped=(sql,args)=>schoolTransaction(admin.school_id,admin.user_id,c=>c.query(sql,args));
  const school=await pool.query('SELECT display_code FROM schools WHERE id=$1',[admin.school_id]);
  assert.match(school.rows[0].display_code,/^sch-[1-9]\d{2,}$/);

  await t.test('staff login binds the school and an unambiguous active membership',async()=>{
    const profile={full_name:'Synthetic '+tag,password};
    await request('/users',{...profile,role:'school_admin'},400);
    await request('/users',{...profile,role:'conductor',email:false},400);
    await request('/users',{...profile,role:'fleet_manager'},400);
    for(const phone_number of ['+91919876543210','1234567890','999999999','99999999999','91ABC','+91+919876543210'])
      await request('/users',{...profile,role:'conductor',phone_number},400);
    for(const length of [0,1,3,13,30])
      await request('/users',{...profile,role:'conductor',password:'a'.repeat(length)},400);
    const local='9'+(parseInt(tag.slice(0,8),16)%1000000000).toString().padStart(9,'0');
    const crew=await request('/users',{...profile,role:'conductor',phone_number:' '+local+' '});
    assert.equal(crew.phone_number,'+91'+local);
    await request('/users',{...profile,role:'conductor',phone_number:'+91 '+local},409);
    assert.equal(crew.password,undefined);
    assert.equal(crew.password_hash,undefined);
    const manager={full_name:profile.full_name,role:'fleet_manager',phone_number:'+1888'+parseInt(tag.slice(0,8),16)};
    await request('/users',manager,400);
    const fleet=await request('/users',{...manager,password});
    await login({staff_code:fleet.display_code,role:'fleet_manager'});
    // Simulate an account retaining a hash from before OTP rollout.
    await scoped('UPDATE school_memberships SET fleet_password_enabled=false WHERE user_id=$1',[fleet.id]);
    await login({staff_code:fleet.display_code,role:'fleet_manager'},401);
    assert.match(crew.display_code,/^con-\d{2,}$/);
    assert.match(fleet.display_code,/^fm-\d{2,}$/);
    assert.equal(crew.email,null);
    assert.equal(fleet.email,null);
    const staff_code=crew.display_code;
    await login({email,staff_code},400);
    await login({staff_code,school_code:'DEMO-SOUTH'},401);
    await login({staff_code,password:'incorrect'},401);
    assert.equal((await login({staff_code:staff_code.toUpperCase()})).user_id,crew.id);
    await login({staff_code:fleet.display_code},401);
    let match;
    for(let offset=0;;offset+=200){
      const page=await request('/school/export/fleetManagers?offset='+offset);
      match=page.find(row=>row.id===fleet.id);
      if(match||page.length<200)break;
    }
    assert.equal(match?.display_code,fleet.display_code);
    assert.ok(!('email' in match) && !('password_hash' in match));
    await scoped("INSERT INTO school_memberships(school_id,user_id,role) VALUES($1,$2,'parent')",[admin.school_id,crew.id]);
    await login({staff_code},401);
    await request('/fleet-managers/'+fleet.id,{is_active:false},200,'PATCH');
    await login({staff_code:fleet.display_code},401);
  });

  await t.test('conductor assignment is atomic and a bus accepts multiple conductors',async()=>{
    const bus=await request('/buses',{school_bus_number:'shared'+tag,registration_number:'shared'+tag,capacity:4});
    const profile={role:'conductor',full_name:tag,password,bus_id:bus.id};
    const email=tag+'@example.invalid';
    await request('/users',{...profile,email,bus_id:randomUUID()},400);
    assert.equal((await pool.query('SELECT id FROM users WHERE email=$1',[email])).rowCount,0);
    const first=await request('/users',{...profile,email});
    const second=await request('/users',{...profile,full_name:'Other '+tag});
    await request('/users',{...profile,full_name:' OTHER '+tag+' '},409);
    await request('/users',{...profile,email},409);
    const crew=await scoped('SELECT user_id FROM bus_staff_assignments WHERE bus_id=$1 AND is_active',[bus.id]);
    assert.deepEqual(crew.rows.map(r=>r.user_id).sort(),[first.id,second.id].sort());
  });

  await t.test('blanks remain null and pending buses and guardian drafts grant no access',async()=>{
    const bus=await request('/buses',{school_bus_number:tag,registration_number:tag,capacity:4});
    const partial={full_name:tag,admission_number:'  ',class_name:null,section:' ',pending_bus_id:bus.id,
      guardian:{guardian_name:'Synthetic',phone_number:''}};
    const upload=rows=>request('/student-import',{rows});
    for(const invalid of [{...partial,pending_bus_id:randomUUID()},{...partial,stop_name:'Unknown'},{}]){
      await request('/student-import',{rows:[invalid]},400);
    }
    const batch=await upload([partial,{full_name:tag+'-other'}]);
    assert.equal(batch.imported,2);
    const row=(await request('/students?q='+tag)).find(r=>r.full_name===tag);
    assert.equal(row.pending_bus_id,bus.id);
    for(const key of ['admission_number','class_name','section'])assert.equal(row[key],null);
    assert.equal((await request('/student-assignments?student_id='+row.id)).length,0);
    const [draft]=await request('/guardian-contacts?student_id='+row.id);
    assert.equal(draft.is_import_draft,true);
    assert.equal(draft.is_authorized,false);
    assert.equal(draft.phone_number,null);
    await request('/guardian-contacts/'+draft.id,{is_authorized:true},400,'PATCH');
    const archived=await request('/guardian-contacts/'+draft.id,{is_authorized:false},200,'PATCH');
    assert.equal(archived.is_import_draft,false);
    assert.equal(archived.is_authorized,false);
    await request('/guardian-contacts/'+draft.id,{is_authorized:true},400,'PATCH');
    const complete=await request('/guardian-contacts/'+draft.id,{phone_number:'+15550001001',is_authorized:true},200,'PATCH');
    assert.equal(complete.is_import_draft,false);
    assert.equal(complete.is_authorized,true);
  });
});

test('concurrent school allocations remain unique and stable across edits',async()=>{
  const ids=await Promise.all([1,2,3].map(()=>inRollback(ownerConfig,async client=>{
    const {rows:[school]}=await client.query('INSERT INTO schools(school_code,school_name) VALUES($1,$2) RETURNING id,display_code',[randomCode(),'Synthetic']);
    assert.match(school.display_code,/^sch-[1-9]\d{2,}$/);
    const {rows:[updated]}=await client.query('UPDATE schools SET school_name=$2 WHERE id=$1 RETURNING display_code',[school.id,'Edited']);
    assert.equal(updated.display_code,school.display_code);
    return school.display_code;
  })));
  assert.equal(new Set(ids).size,ids.length);
});
