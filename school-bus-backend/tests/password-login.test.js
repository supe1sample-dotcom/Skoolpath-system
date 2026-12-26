import assert from 'node:assert/strict';
import {test} from 'node:test';
import {once} from 'node:events';
import {randomUUID} from 'node:crypto';
import {appConfig,TEST_DATABASE} from './helpers.js';

Object.assign(process.env,{DB_HOST:appConfig.host,DB_PORT:String(appConfig.port),DB_NAME:TEST_DATABASE,
  DB_USER:appConfig.user,DB_PASSWORD:appConfig.password});
const {app}=await import('../src/app.js');
const {pool,schoolTransaction}=await import('../src/config/database.js');
const {passwordHash}=await import('../src/api.js');

test('password provisioning and replacement',async t=>{
  const server=app.listen(0,'127.0.0.1');
  t.after(async()=>{
    await new Promise(resolve=>server.close(resolve));
    await pool.end();
  });
  await once(server,'listening');
  const url='http://127.0.0.1:'+server.address().port+'/api/v1';
  const tag=randomUUID(), password='00@A'+tag.slice(0,8);
  const call=async(path,token,body,status=200,method=body?'POST':'GET')=>{
    const result=await fetch(url+path,{method,headers:{'content-type':'application/json',
      ...(token?{authorization:'Bearer '+token}:{})},body:body?JSON.stringify(body):undefined});
    const json=await result.json();
    assert.equal(result.status,status,path+' '+(json.error?.message??result.status));
    return json;
  };
  const login=(fields,status=200)=>call('/auth/login',null,{school_code:'DEMO-NORTH',password,device_id:tag,...fields},status);
  const email=tag+'@example.invalid';
  const school=(await pool.query("SELECT id FROM schools WHERE school_code='DEMO-NORTH'")).rows[0];
  await schoolTransaction(school.id,school.id,async client=>{
    const user=(await client.query('INSERT INTO users(full_name,email,password_hash) VALUES($1,$2,$3) RETURNING id',
      [tag,email,passwordHash(password)])).rows[0];
    await client.query("INSERT INTO school_memberships(school_id,user_id,role) VALUES($1,$2,'school_admin')",[school.id,user.id]);
  });
  const admin=await login({email});
  const request=(path,body,status,method)=>call(path,admin.token,body,status,method);
  const scoped=(sql,args)=>schoolTransaction(admin.school_id,admin.user_id,c=>c.query(sql,args));
  const south=(await pool.query("SELECT id FROM schools WHERE school_code='DEMO-SOUTH'")).rows[0];
  const admission_number='00'+tag;
  const phone_number='+1888'+parseInt(tag.slice(0,8),16);
  for(const [role,resource] of [['parent','students'],['fleet_manager','fleet-managers'],['conductor','conductors']]){
    await t.test(role,async()=>{
      let id,identifier;
      if(role==='parent'){
        const rows=[{admission_number,full_name:tag,class_name:'5',section:'A',password,
          guardian:{guardian_name:'Synthetic',phone_number}}];
        assert.equal((await request('/student-import',{rows})).imported,1);
        await request('/student-import',{rows:[{...rows[0],password:'different'}]},400);
        const result=await scoped('SELECT id,password_hash FROM students JOIN student_credentials ON student_id=id WHERE admission_number=$1',[admission_number]);
        assert.ok(result.rows[0]?.password_hash.startsWith('scrypt:'));
        id=result.rows[0].id;
        identifier={admission_number};
      }else{
        const profile=await request('/users',{full_name:tag,role,password,...(role==='fleet_manager'?{phone_number}:{})});
        id=profile.id;
        identifier={staff_code:profile.display_code};
        if(role==='fleet_manager') identifier.role=role;
      }
      const reset='/'+resource+'/'+id+'/reset-credential';
      const original=await login(identifier);
      if(role==='parent'){
        const sibling='01'+tag;
        await request('/student-import',{rows:[{admission_number:sibling,full_name:tag,class_name:'5',
          guardian:{guardian_name:'Synthetic',phone_number},password:'Other!'+tag.slice(0,5)}]});
        const children=await call('/me/children',original.token);
        assert.equal(children.length,1,'Matching contact details cannot grant sibling access');
        const generatedAdmission='00435'+tag.slice(0,8);
        const generated=await request('/students/create-with-credential',{
          admission_number:generatedAdmission,full_name:'Vedant',class_name:'5',section:'A',
          guardian:{guardian_name:'Synthetic',phone_number,relationship:'Guardian'},auto_generate_password:true});
        const stored=await scoped('SELECT password_hash FROM student_credentials WHERE student_id=$1',[generated.id]);
        assert.ok(stored.rows[0]?.password_hash.startsWith('scrypt:'));
        assert.equal((await request('/students/bulk',{ids:[generated.id],changes:{section:'B'}})).updated,1);
        assert.equal((await scoped('SELECT section FROM students WHERE id=$1',[generated.id])).rows[0].section,'B');
        assert.equal((await request('/students/password-formula-reset',{preview:true})).affected>=1,true);
        const foreign=await schoolTransaction(south.id,admin.user_id,async c=>
          (await c.query("INSERT INTO students(school_id,full_name,class_name,admission_number) VALUES($1,$2,'5',$3) RETURNING id",
          [south.id,tag,admission_number])).rows[0]);
        await request('/students/'+foreign.id+'/reset-credential',{password},404);
        await request('/students/bulk',{ids:[foreign.id],changes:{section:'X'}},404);
        await request('/student-import',{preview:true,rows:[{admission_number:sibling+'1',password:123456}]})
          .then(result=>assert.deepEqual(result.errors,[{row:1,message:'Invalid password'}]));
      }
      assert.equal(original.role,role);
      assert.equal((await call('/me',original.token)).role,role);
      const replacement={password:'Ab!'+tag.slice(-8)};
      await call(reset,original.token,replacement,403);
      await request(reset,{password:'a'},400);
      await request(reset,replacement);
      await call('/me',original.token,undefined,401);
      await login(identifier,401);
      const current=await login({...identifier,...replacement});
      assert.equal(current.user_id,original.user_id);
      await call('/auth/logout',current.token,{});
      await call('/me',current.token,undefined,401);
    });
  }
  await login({admission_number},429);
});
