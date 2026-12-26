import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { activeStreams } from '../src/modules/realtime/realtime.routes.js';

export async function openStream(base,token) {
  const res=await fetch(base+'/events',{headers:{authorization:'Bearer '+token},signal:AbortSignal.timeout(18000)});
  assert.equal(res.status,200);
  const reader=res.body.pipeThrough(new TextDecoderStream()).getReader();
  let buffer='';
  async function next() {
    while (!buffer.includes('\n\n')) {
      const chunk=await reader.read();
      assert.ok(!chunk.done);
      buffer+=chunk.value;
    }
    const end=buffer.indexOf('\n\n');
    const [event,data,id]=buffer.slice(0,end).split('\n');
    buffer=buffer.slice(end+2);
    if (!data) return next();
    return {event:event.slice(7),data:JSON.parse(data.slice(6)),id:id.slice(4)};
  }
  return {next,close:()=>reader.cancel()};
}

export async function concurrentStreams({base,admin,fleet,token,parentToken,trip,schoolTransaction,create,call}) {
  const start=performance.now(),rss=process.memoryUsage().rss;
  const streams=await Promise.all([admin.token,fleet.token,token,parentToken].map(key=>openStream(base,key)));
  try {
    const frames=await Promise.all(streams.map(s=>s.next()));
    for(const frame of frames) {
      assert.equal(frame.id,'1:state');
      assert.ok(frame.data.some(row=>row.trip_id===trip.id));
    }
    console.log('Four SSE snapshots ms',Math.round(performance.now()-start),'RSS delta bytes',process.memoryUsage().rss-rss);
    assert.equal(activeStreams(),4);
    await create('/students',{full_name:'Stream fixture',admission_number:randomUUID(),class_name:'7'});
    const result=await schoolTransaction(admin.school_id,admin.user_id,c=>c.query(
      `INSERT INTO notifications(school_id,recipient_user_id,notification_type,title,message,deduplication_key)
       VALUES($1,$2,'bus_started','Test','Test',$3) RETURNING id`,[admin.school_id,admin.user_id,randomUUID()]));
    async function refresh() {
      let frame;
      do { frame=await streams[0].next(); } while (frame.event!=='refresh');
      return frame.data;
    }
    assert.deepEqual(await refresh(),['notifications','management']);
    await call('/notifications/'+result.rows[0].id+'/read',200,'PATCH',{});
    assert.deepEqual(await refresh(),['notifications']);
  } finally { await Promise.all(streams.map(s=>s.close())); }
  for(let i=0;i<50 && activeStreams();i++) await new Promise(resolve=>setTimeout(resolve,20));
  assert.equal(activeStreams(),0);
}
