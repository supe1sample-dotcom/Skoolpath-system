import pg from 'pg';
import assert from 'node:assert/strict';
assert.equal(process.env.DB_NAME,'school_bus_tracking_test');
const query=pg.Client.prototype.query;
const mode=process.env.CRASH_STAGE;

const writing=new WeakSet();
pg.Client.prototype.query=function(sql,...args){
  const operation=query.call(this,sql,...args);
  if(String(sql).includes('INSERT INTO attendance_events')) writing.add(this);
  if((mode==='commit' && writing.has(this) && sql==='COMMIT') ||
     (mode==='gps' && String(sql).includes('INSERT INTO bus_location_history')) ||
     (mode==='eta' && String(sql).includes('INSERT INTO trip_stop_eta'))){
    return operation.then(()=>process.exit(73));
  }
  return operation;
};
process.on('message',()=>{process.disconnect();process.emit('SIGTERM')});
await import('../src/server.js');
