import test from 'node:test';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {once} from 'node:events';
import {appConfig} from './helpers.js';
import {pool,transaction} from '../src/config/database.js';
import {publicError} from '../src/shared/errors.js';

test('refusal, timeout, restoration, pool and transaction recovery',async t=>{
  assert.equal(pool.options.database,appConfig.database);
  t.after(()=>pool.end());
  const server=createServer((req,res)=>setTimeout(()=>res.end('restored'),150));
  server.listen(0,'127.0.0.1');
  await once(server,'listening');
  const port=server.address().port;
  const url='http://127.0.0.1:'+port;
  await assert.rejects(fetch(url,{signal:AbortSignal.timeout(40)}),{name:'TimeoutError'});
  assert.equal(await (await fetch(url)).text(),'restored');
  server.close();
  await once(server,'close');
  for(let i=0;i<3;i++)await assert.rejects(fetch(url),TypeError);
  const saved=pool.options.port;
  try{
    pool.options.port=port;
    await assert.rejects(transaction(()=>{}),{code:'ECONNREFUSED'});
  }finally{pool.options.port=saved}
  assert.ok(pool.emit('error',Object.assign(Error('synthetic'),{code:'ECONNRESET'})));
  await assert.rejects(transaction(async c=>{
    await c.query("SET LOCAL statement_timeout='30ms'");
    await c.query('SELECT pg_sleep(1)');
  }),e=>e.code==='57014' && publicError(e).message==='Server error');
  assert.equal((await transaction(c=>c.query('SELECT 1'))).rowCount,1);
  assert.equal(pool.totalCount,pool.idleCount);
  assert.equal(pool.waitingCount,0);
});
