import assert from 'node:assert/strict';
import {randomUUID} from 'node:crypto';
import {createServer,request} from 'node:http';
import {once} from 'node:events';

// Drop the connection once before forwarding, then once after the real API commits.
async function interrupt(base,token,events,forward){
  let acknowledgement;
  const server=createServer(async(req,res)=>{
    try {
      let body='';
      for await(const piece of req)body+=piece;
      if(forward){
        const upstream=await fetch(base+'/sync',{method:'POST',headers:{authorization:'Bearer '+token,'content-type':'application/json'},body});
        acknowledgement=await upstream.json();
      }
    }finally{res.destroy()}
  });
  server.listen(0,'127.0.0.1');
  await once(server,'listening');
  try {
    const dropped=new Promise((resolve,reject)=>{
      const client=request({host:'127.0.0.1',port:server.address().port,path:'/sync',method:'POST',agent:false},response=>{
        response.resume(); resolve();
      });
      client.on('error',reject);
      client.setTimeout(10000,()=>client.destroy(new Error('Proxy timed out')));
      client.end(JSON.stringify({events}));
    });
    await assert.rejects(dropped,{code:'ECONNRESET'});
    return acknowledgement;
  }finally{server.close()}
}

export async function lostSync(t,{base,token,trip,student,run,call,status,alerts}){
  const mark={type:'attendance',trip_id:trip.id,student_id:student.id,device_recorded_at:new Date().toISOString(),
    client_event_id:randomUUID(),action:'mark_boarded',expected_version:0};
  const undo={...mark,action:'undo',client_event_id:randomUUID(),expected_version:1,undo_of_client_event_id:mark.client_event_id};
  const events=[mark,undo];
  const row=async()=>await run(async c=>(await c.query('SELECT status,version FROM attendance WHERE trip_session_id=$1 AND student_id=$2',[trip.id,student.id])).rows[0]);
  await interrupt(base,token,events,false);
  assert.deepEqual(await row(),{status:'pending',version:0});
  const start=performance.now();
  const ack=await interrupt(base,token,events,true);
  t.diagnostic('Two-event sync through dropped-response proxy ms '+(performance.now()-start).toFixed(1));
  assert.deepEqual(ack.results.map(r=>[r.id,r.outcome,r.ok]),events.map(e=>[e.client_event_id,'applied',true]));
  assert.deepEqual(await row(),{status:'pending',version:2});
  const replay=await call('/sync',200,'POST',{events},token);
  assert.deepEqual(replay.results.map(r=>r.outcome),['duplicate','duplicate']);
  assert.equal((await status(student.id)).version,2);
  const {interruptServer}=await import('./interrupt-server.js');
  const next={...mark,client_event_id:randomUUID(),expected_version:2};
  const correction={...undo,client_event_id:randomUUID(),expected_version:3,undo_of_client_event_id:next.client_event_id};
  const interrupted=[next,correction];
  await interruptServer('commit',token,interrupted);
  assert.deepEqual(await row(),{status:'boarded',version:3});
  const recovery=await call('/sync',200,'POST',{events:interrupted},token);
  assert.deepEqual(recovery.results.map(r=>r.outcome),['duplicate','applied']);
  assert.deepEqual(await row(),{status:'pending',version:4});
  events.push(...interrupted);
  const keys=(await alerts()).map(n=>n.deduplication_key);
  for(const e of events)assert.equal(keys.filter(k=>k===e.client_event_id).length,1);
}

export async function compareAttendance({state,admin,fleet,token,parentToken,trip,student,version,expected}){
  const [school,manager,crew,parent]=await Promise.all([admin.token,fleet.token,token,parentToken].map(state));
  const counts=[school,manager,crew].map(rows=>rows.find(r=>r.trip_id===trip.id).attendance_totals);
  assert.deepEqual(counts[0],counts[1]);
  assert.deepEqual(counts[0],counts[2]);
  assert.equal(counts[0][expected],expected==='pending'?2:1);
  const child=parent.find(r=>r.student_id===student.id);
  assert.equal(child.version,version);
  assert.equal(child.status,expected);
  assert.equal(child.trip_id,trip.id);
  assert.equal(child.attendance_totals,undefined);
}
