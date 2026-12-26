import { fail, must } from './validation.js';

const totals = `(SELECT json_build_object(
  'total',count(*),'pending',count(*) FILTER (WHERE status='pending'),
  'boarded',count(*) FILTER (WHERE status='boarded'),
  'deboarded',count(*) FILTER (WHERE status='deboarded'),
  'absent',count(*) FILTER (WHERE status='absent'))
  FROM attendance WHERE trip_session_id=t.id) AS attendance_totals`;
const summary = `t.*,extract(epoch FROM (t.ended_at-t.started_at))::float8 AS duration_seconds,${totals}`;

// Serialize the school-wide client UUID namespace across both write routes.
async function lockEvent(client,school,key,locationBus=null) {
  await client.query('SELECT pg_advisory_xact_lock(hashtextextended($1,9))',[school+':'+key.toLowerCase()]);
  const collision = await client.query(`SELECT 1 FROM bus_location_history
    WHERE school_id=$1 AND client_location_id=$2 AND bus_id IS DISTINCT FROM $3::uuid
    UNION ALL SELECT 1 FROM attendance_events WHERE school_id=$1 AND client_event_id=$2 AND $3::uuid IS NOT NULL LIMIT 1`,
    [school,key,locationBus]);
  must(!collision.rowCount,409,'Event ID conflict');
}

function checkCapture(trip,recorded,location) {
  if (recorded < trip.started_at || recorded > Date.now()+60000)
    throw fail(400,'INVALID_INPUT','Capture outside trip or clock tolerance');
  if (trip.status!=='ongoing') {
    must(trip.ended_at && recorded<=trip.ended_at,409,'Captured after trip completion');
    must(location,409,'Completed trip requires attendance reconciliation');
  }
}


export { totals, summary, lockEvent, checkCapture };
