import assert from 'node:assert/strict';
import {test} from 'node:test';
import {once} from 'node:events';
import {randomUUID} from 'node:crypto';
import pg from 'pg';
import {appConfig,ownerConfig,TEST_DATABASE} from './helpers.js';

Object.assign(process.env,{DB_HOST:appConfig.host,DB_PORT:String(appConfig.port),DB_NAME:TEST_DATABASE,
  DB_USER:appConfig.user,DB_PASSWORD:appConfig.password});
const {app}=await import('../src/app.js');
const {pool,schoolTransaction}=await import('../src/config/database.js');
const {passwordHash}=await import('../src/api.js');

test('one-time school reset and scoped bulk actions',async t=>{
  const tag=randomUUID(), code='RESET-'+tag.slice(0,8), oldPassword='Old!1234';
  const owner=new pg.Client(ownerConfig);
  await owner.connect();
  t.after(()=>owner.end());
  const school=(await owner.query('INSERT INTO schools(school_code,school_name) VALUES($1,$2) RETURNING id',[code,'Synthetic reset school'])).rows[0];
  const user=(await owner.query('INSERT INTO users(full_name,email,password_hash) VALUES($1,$2,$3) RETURNING id',
    ['Synthetic admin',tag+'@example.invalid',passwordHash(oldPassword)])).rows[0];
  await owner.query("INSERT INTO school_memberships(school_id,user_id,role) VALUES($1,$2,'school_admin')",[school.id,user.id]);
  const server=app.listen(0,'127.0.0.1');
  await once(server,'listening');
  t.after(async()=>{await new Promise(resolve=>server.close(resolve));await pool.end();});
  const url='http://127.0.0.1:'+server.address().port+'/api/v1';
  const call=async(path,token,body,status=200)=>{
    const response=await fetch(url+path,{method:'POST',headers:{'content-type':'application/json',
      ...(token?{authorization:'Bearer '+token}:{})},body:JSON.stringify(body)});
    const json=await response.json();
    assert.equal(response.status,status,path+' '+(json.error?.message??''));
    return json;
  };
  const login=(admission_number,password,status=200)=>call('/auth/login',null,
    {school_code:code,admission_number,password,device_id:tag},status);
  const admin=await call('/auth/login',null,{school_code:code,email:tag+'@example.invalid',password:oldPassword,device_id:tag});
  const adm='00435'+tag.slice(0,5);
  const student=await call('/students/create-with-credential',admin.token,{admission_number:adm,
    full_name:'Vedant',class_name:'5',section:'A',guardian:{guardian_name:'Synthetic guardian',
      phone_number:'+1888'+parseInt(tag.slice(0,8),16),relationship:'Guardian'},password:oldPassword});
  await call('/student-import',admin.token,{rows:[{admission_number:'009'+tag.slice(0,5),full_name:'Ab',class_name:'5'}]});
  const before=await call('/students/password-formula-reset',admin.token,{preview:true});
  assert.equal(before.affected,1);
  assert.equal(before.skipped.length,1);
  await call('/students/password-formula-reset',admin.token,{confirm:true,expected_count:2,preview_digest:before.preview_digest},409);
  assert.equal((await schoolTransaction(school.id,user.id,c=>c.query('UPDATE students SET full_name=$2 WHERE id=$1',[student.id,'Vedika']))).rowCount,1);
  await call('/students/password-formula-reset',admin.token,{confirm:true,expected_count:1,preview_digest:before.preview_digest},409);
  assert.equal((await schoolTransaction(school.id,user.id,c=>c.query('UPDATE students SET full_name=$2 WHERE id=$1',[student.id,'Vedant']))).rowCount,1);
  const fresh=await call('/students/password-formula-reset',admin.token,{preview:true});
  assert.equal((await call('/students/password-formula-reset',admin.token,{confirm:true,expected_count:1,preview_digest:fresh.preview_digest})).updated,1);
  await call('/students/password-formula-reset',admin.token,{preview:true},409);
  await login(adm,oldPassword,401);
  const parent=await login(adm,'VEDA'+adm);
  await call('/students/bulk',parent.token,{ids:[student.id],changes:{section:'B'}},403);
  assert.equal((await call('/students/bulk',admin.token,{ids:[student.id],changes:{class_name:'6',section:'B'}})).updated,1);
  const updated=await schoolTransaction(school.id,user.id,c=>c.query('SELECT class_name,section FROM students WHERE id=$1',[student.id]));
  assert.deepEqual([updated.rows[0].class_name,updated.rows[0].section],['6','B']);
  await call('/students/bulk',admin.token,{ids:[student.id],changes:{password:'Next!123'} });
  await login(adm,'VEDA'+adm,401);
  await login(adm,'Next!123');
  await call('/students/bulk',admin.token,{ids:[student.id],delete:true});
  const inactive=await schoolTransaction(school.id,user.id,c=>c.query('SELECT is_active FROM students WHERE id=$1',[student.id]));
  assert.equal(inactive.rows[0].is_active,false);
});
