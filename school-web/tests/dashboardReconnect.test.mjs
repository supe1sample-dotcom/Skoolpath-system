import test from 'node:test';
import assert from 'node:assert/strict';
import {tsImport} from 'tsx/esm/api';
const {restoreSession,subscribe,session}=await tsImport('../src/store/backend.ts',import.meta.url);

function browser(t){
  const timers=new Map();
  let token='saved',id=0;
  const events=[];
  const globals={
    sessionStorage:{getItem:()=>token&&JSON.stringify({token}),removeItem:()=>token=null},
    window:{setTimeout:(run,ms)=>{timers.set(++id,{run,ms});return id},dispatchEvent:event=>events.push(event.type)}
  };
  for(const [key,value] of Object.entries(globals)){
    const old=Object.getOwnPropertyDescriptor(globalThis,key);
    Object.defineProperty(globalThis,key,{configurable:true,value});
    t.after(()=>old?Object.defineProperty(globalThis,key,old):delete globalThis[key]);
  }
  t.mock.method(globalThis,'clearTimeout',id=>timers.delete(id));
  return {events,timers,retry:async()=>{
    assert.equal(timers.size,1);
    const [[id,{run,ms}]]=timers;
    timers.delete(id);await run();return ms;
  }};
}
const flush=()=>new Promise(resolve=>setImmediate(resolve));

test('saved sessions retry with capped backoff and stop on recovery or cancellation',async t=>{
  const {timers,retry}=browser(t);
  let attempts=0,ready=0;
  const stop=restoreSession(async()=>{if(++attempts<=7)throw Error('offline')},()=>ready++,()=>{});
  await flush();
  for(let i=0;i<7;i++){
    const ms=await retry();
    assert.ok(ms>=Math.min(30000,1000*2**i)&&ms<=30000);
  }
  assert.equal(ready,1);
  assert.equal(timers.size,0);
  stop();
  const cancel=restoreSession(async()=>{throw Error('offline')},()=>ready++,()=>{});
  await flush();cancel();
  assert.equal(timers.size,0);
  assert.equal(session().token,'saved');
});

test('SSE reconnect refreshes once for duplicate frames and expires only on 401',async t=>{
  const {events,timers,retry}=browser(t);
  let calls=0,refreshes=0;
  t.mock.method(globalThis,'fetch',async()=>{
    if(++calls===1)return new Response(null,{status:403});
    if(calls===2)return new Response('id: 1:state\n\nid: 1:state\n\n');
    return new Response(null,{status:401});
  });
  const stop=subscribe(async()=>{refreshes++},()=>{});
  await flush();
  assert.equal(session().token,'saved');
  await retry();
  assert.equal(refreshes,1);
  await retry();
  assert.equal(session(),null);
  assert.deepEqual(events,['session-expired']);
  stop();assert.equal(timers.size,0);
});
