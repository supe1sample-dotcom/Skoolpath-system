import test from 'node:test';
import assert from 'node:assert/strict';
import {appConfig} from './helpers.js';
import {once} from 'node:events';

test('production denies demo access, malformed payloads and URL credentials',async t=>{
  Object.assign(process.env,{NODE_ENV:'production',ENABLE_OAKRIDGE_DEMO_OTP:'true',
    DB_HOST:appConfig.host,DB_USER:appConfig.user,DB_PASSWORD:appConfig.password,DB_PORT:String(appConfig.port)});
  const {app}=await import('../src/app.js');
  const {pool}=await import('../src/config/database.js');
  const server=app.listen(0,'127.0.0.1');
  await once(server,'listening');
  t.after(async()=>{server.close();await pool.end()});
  const base='http://127.0.0.1:'+server.address().port+'/api/v1';
  async function check(path,status,body){
    const response=await fetch(base+path,{method:body?'POST':'GET',body,
      headers:{'content-type':'application/json',origin:'https://external.invalid'}});
    assert.equal(response.status,status);
    for(const h of ['x-powered-by','access-control-allow-origin'])assert.equal(response.headers.has(h),false);
    assert.equal(response.headers.get('x-content-type-options'),'nosniff');
    assert.equal(response.headers.get('cache-control'),'no-store');
    const text=await response.text();
    assert.doesNotMatch(text,/0000|synthetic-secret|password_hash|stack|refresh_token_hash/);
    return text;
  }
  for(const path of ['request','verify'])await check('/auth/demo-parent/'+path,404,'{"otp":"0000"}');
  await check('/events?access_token=synthetic-secret',401);
  await check('/me',401);
  await check('/auth/login',400,'{"synthetic-secret":');
  await check('/auth/login',413,JSON.stringify({value:'x'.repeat(1024*1024)}));
  const fail=email=>check('/auth/login',401,JSON.stringify({email,password:'synthetic-secret',school_code:'DEMO-NORTH',device_id:'test'}));
  assert.equal(await fail("O'Neil@example.invalid"),await fail('demo.person1@example.invalid'));
  for(const role of ['parent','fleet']) for(const path of ['request','verify'])
    await check('/auth/'+role+'/'+path,404,'{}');
});
