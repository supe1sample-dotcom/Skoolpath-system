import assert from 'node:assert/strict';
import {fork} from 'node:child_process';
import {once} from 'node:events';
import {openStream} from './realtime.js';

export async function interruptServer(stage,token,events){
  const child=fork('tests/recovery-server.js',[],{silent:true,windowsHide:true,
    env:{...process.env,HOST:'127.0.0.1',PORT:'0',CRASH_STAGE:stage}});
  const exit=once(child,'exit');
  const timer=setTimeout(()=>child.kill(),15000);
  try {
    const [chunk]=await once(child.stdout,'data',{signal:AbortSignal.timeout(10000)});
    const base='http://127.0.0.1:'+String(chunk).match(/127\.0\.0\.1:(\d+)/)[1]+'/api/v1';
    const stream=await openStream(base,token);
    assert.equal((await stream.next()).id,'1:state');
    if(stage==='graceful') child.send('stop');
    else await assert.rejects(fetch(base+'/sync',{method:'POST',body:JSON.stringify({events}),
      headers:{authorization:'Bearer '+token,'content-type':'application/json'}}),TypeError);
    assert.equal((await exit)[0],stage==='graceful'?0:73,stage);
    await stream.close().catch(()=>{});
  } finally {clearTimeout(timer);if(child.exitCode===null)child.kill()}
}
