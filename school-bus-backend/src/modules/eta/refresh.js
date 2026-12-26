import { pool, schoolTransaction } from '../../config/database.js';
import { calculate, intervalMs } from './engine.js';
import { freshnessMs } from '../gps/tracking.js';

// This service performs no user-scoped reads. RLS is set separately for every school.
const service='00000000-0000-0000-0000-000000000000';
async function pages(read,visit) {
  let cursor=null;
  for (;;) {
    const {rows}=await read(cursor);
    for (const row of rows) await visit(row.id);
    if (rows.length<32) break;
    cursor=rows.at(-1).id;
  }
}

export async function refreshTrip(client,id) {
  const lock=await client.query("SELECT id FROM trip_sessions WHERE id=$1 AND status='ongoing' FOR UPDATE SKIP LOCKED",[id]);
  return lock.rowCount>0 && calculate(client,id,true);
}

export async function refreshActive() {
  await pages(cursor=>pool.query('SELECT id FROM schools WHERE is_active AND ($1::uuid IS NULL OR id>$1) ORDER BY id LIMIT 32',[cursor]),
    school=>{
      const run=work=>schoolTransaction(school,service,work);
      return pages(cursor=>run(client=>client.query(`SELECT t.id FROM trip_sessions t
        JOIN bus_live_state l ON l.school_id=t.school_id AND l.active_trip_session_id=t.id AND l.bus_id=t.bus_id
        WHERE t.status='ongoing' AND ($1::uuid IS NULL OR t.id>$1)
        AND l.last_location_at>now()-$2*interval '1 millisecond'
        AND EXISTS (SELECT 1 FROM trip_stop_progress p WHERE p.trip_session_id=t.id AND p.status='upcoming'
          AND (p.eta_source_at IS DISTINCT FROM l.last_location_at OR p.eta_evaluated_at<=now()-$3*interval '1 millisecond'))
        ORDER BY t.id LIMIT 32`,[cursor,freshnessMs(),intervalMs()])),async id=>{
          try { await run(client=>refreshTrip(client,id)); }
          catch (error) { console.error('ETA refresh failed',error.code ?? error.name); }
        });
    });
}

export function startRefresh() {
  let busy=false;
  async function tick() {
    if (busy) return;
    busy=true;
    try { await refreshActive(); }
    catch (error) { console.error('ETA scan failed',error.code ?? error.name); }
    finally { busy=false; }
  }
  const timer=setInterval(tick,intervalMs());
  timer.unref();
  void tick();
  return ()=>clearInterval(timer);
}
