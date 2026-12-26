import assert from 'node:assert/strict';
import os from 'node:os';
import {randomUUID} from 'node:crypto';
import {openStream} from './realtime.js';
import {refreshActive} from '../src/modules/eta/refresh.js';
import {activeStreams} from '../src/modules/realtime/realtime.routes.js';

export async function measure({base,call,admin,fleet,parent,child,buses,pool,schoolTransaction,roster,busId,eventId,parentId}){
  assert.equal(pool.options.database,'school_bus_tracking_test');
  const actor=(await call('/me','GET',null,admin)).body;
  const run=work=>schoolTransaction(actor.schoolId,actor.userId,work);
  const history=()=>run(async c=>(await c.query('SELECT count(*),sum(pg_column_size(h)) bytes FROM bus_location_history h')).rows[0]);
  const readings=[],streams=[];
  const sample=()=>readings.push({rss:process.memoryUsage().rss,free:os.freemem(),connections:pool.totalCount,waiting:pool.waitingCount,streams:activeStreams()});
  const timer=setInterval(sample,100);
  const initial=await history();
  const start=performance.now(),cpu=process.cpuUsage();
  const rows=[];
  async function time(label,fn){
    const now=performance.now();
    const r=await fn();
    rows.push({label,ms:performance.now()-now,status:r?.status??200});
    if(r?.status)assert.equal(r.status,200,label);
    return r;
  }
  const get=(label,path,token)=>time(label,()=>call(path,'GET',null,token));
  const post=(label,path,data,token)=>time(label,()=>call(path,'POST',data,token));
  const fix=()=>({latitude:12.91,longitude:77.51,client_location_id:randomUUID(),device_recorded_at:new Date().toISOString()});
  try{
    for(const level of [1,2]){
      if(os.freemem()<360*1024*1024){console.log('Memory stop');break}
      for(const token of level===1?[admin,parent]:[fleet,buses[0][1]]){
        const stream=await openStream(base,token);
        streams.push(stream);
        assert.equal((await stream.next()).id,'1:state');
      }
      console.log('stage',level,'streams',streams.length);
      for(let i=0;i<5;i++){
        const [trip,token]=buses[0];
        const mark={action:'mark_boarded',expected_version:0,student_id:roster[1+i+(level-1)*5].student_id,
          client_event_id:randomUUID(),device_recorded_at:new Date().toISOString()};
        await Promise.all(buses.slice(0,level).map(async ([id,key])=>{
          await post('gps','/trips/'+id+'/locations',fix(),key);
          await post('heartbeat','/trips/'+id+'/heartbeat',{},key);
          const events=Array.from({length:4},()=>({...fix(),type:'location',trip_id:id}));
          const batch=await post('sync','/sync',{events},key);
          assert.deepEqual(batch.body.results.map(x=>x.outcome),Array(4).fill('applied'));
        }));
        await post('attendance','/trips/'+trip+'/attendance-events',mark,token);
        await Promise.all([get('fleet','/fleet/live',fleet),get('parent','/me/children/'+child+'/status',parent),
          get('dashboard','/buses',admin),get('alerts','/notifications',parent),time('eta',refreshActive)]);
        assert.equal(activeStreams(),streams.length);
      }
    }
    const used=process.cpuUsage(cpu);
    console.log('summary',JSON.stringify({initial,final:await history(),rows,readings,used,elapsed:performance.now()-start,max:pool.options.max}));
    await run(async c=>{
      for(const sql of [
        'SELECT * FROM bus_live_state WHERE bus_id=$1',
        "SELECT * FROM trip_sessions WHERE status='ongoing'",
        'SELECT * FROM attendance WHERE trip_session_id=$1',
        'SELECT * FROM parent_student_links WHERE parent_user_id=$1',
        'SELECT * FROM students WHERE school_id=$1 LIMIT 200',
        'SELECT * FROM bus_location_history WHERE bus_id=$1 ORDER BY device_recorded_at DESC LIMIT 1',
        'SELECT * FROM trip_stop_eta WHERE trip_session_id=$1',
        'SELECT * FROM notifications WHERE recipient_user_id=$1 ORDER BY created_at DESC LIMIT 20',
        'SELECT * FROM attendance_events WHERE client_event_id=$1']){
        const id=sql.includes('client_event_id')?eventId:sql.includes('bus_id')?busId:sql.includes('school_id')?actor.schoolId:sql.includes('user_id')?parentId:buses[0][0];
        console.log('plan',sql,JSON.stringify((await c.query('EXPLAIN (ANALYZE,BUFFERS) '+sql,sql.includes('$1')?[id]:[])).rows));
      }
    });
  }finally{
    clearInterval(timer);
    await Promise.allSettled(streams.map(s=>s.close()));
  }
}
