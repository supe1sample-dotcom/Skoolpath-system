import { tripAlerts } from '../notifications/trip-alerts.js';
import { etaInput } from '../gps/tracking.js';
import { learn, remaining, meters } from './learning.js';
export { meters };

function setting(key, fallback, max) {
  const n=Number(process.env[key] ?? fallback);
  if (!Number.isInteger(n) || n<1 || n>max) throw Error('Invalid '+key);
  return n;
}
export const intervalMs=()=>setting('ETA_REFRESH_SECONDS',15,3600)*1000;

export function estimate(input, radius=setting('ETA_ARRIVAL_METERS',30,200)) {
  const stops=input.stops ?? [];
  const i=stops.findIndex(s=>s.status==='upcoming');
  if (i<0) return [];
  const distances=stops.map(s=>meters(input,s));
  const error=Number(input.accuracy_meters ?? 10);
  const close=distances.flatMap((d,k)=>d<=radius+error ? [k] : []);
  const reliable=error<=radius;
  const reached=reliable && close.length===1 && close[0]===i && distances[i]+error<=radius;
  // Never infer visits to intervening stops. Ambiguous or missed fixes suspend publication.
  let quality='fallback';
  let fraction=1;
  if (!reached && (stops[i].eta_quality==='possible_skip' || reliable && close[0]>i)) quality='possible_skip';
  else if (reliable && close.length>1) quality='ambiguous';
  else if (!reached && reliable && i>0) {
    const length=meters(stops[i-1],stops[i]);
    const from=distances[i-1], to=distances[i];
    // Project only inside a narrow corridor between distinct confirmed endpoints.
    if (length>4*radius && from<length && to<length && from+to<=length*1.05) {
      fraction=Math.min(1,Math.max(0.05,(length**2+to**2-from**2)/(2*length**2)));
      quality='projected';
    }
  }
  let total=0;
  return stops.slice(i).map((stop,k)=>{
    const id=stop.route_stop_id;
    if (!k && reached) return {id,quality:'reached',seconds:null};
    const checkpoint=!k && !reached && reliable && input.checkpointSeconds;
    const duration=checkpoint || stop.average_travel_seconds_from_previous_stop;
    if (!Number.isInteger(duration) || duration<=0) quality='missing_duration';
    if (quality==='fallback' || quality==='projected') {
      if (checkpoint) quality='projected';
      total+=Math.ceil(duration*(k || checkpoint ? 1 : fraction)-1e-8);
      if (total<=2147483647) return {id,quality,seconds:total};
      quality='missing_duration';
    }
    return {id,quality,seconds:null};
  });
}

// The writer already owns the trip row. Periodic callers take the same lock with SKIP LOCKED.
export async function calculate(client,tripId,periodic=false) {
  const input=await etaInput(client,tripId);
  if (!input?.tracking_available || input.connection_status!=='online' || !input.stops?.length) return false;
  const source=input.last_location_at;
  const now=input.server_time;
  const next=input.stops.find(s=>s.status==='upcoming');
  if (!next || input.stops.some(s=>Date.parse(s.eta_source_at)>+source || Date.parse(s.eta_evaluated_at)>=+now)) return false;
  if (+source===Date.parse(next.eta_source_at) && (!periodic || now-Date.parse(next.eta_evaluated_at)<intervalMs())) return false;
  const previous=input.stops[input.stops.indexOf(next)-1];
  input.checkpointSeconds=await remaining(client,input,previous,next);
  const updates=estimate(input);
  if (updates[0]?.quality==='reached') {
    await learn(client,input,previous,next);
    await client.query(`UPDATE trip_stop_progress SET status='passed',departed_at=$2
      WHERE trip_session_id=$1 AND status='arrived' AND arrived_at<=$2`,[tripId,source]);
  }
  await client.query(`WITH batch AS (
      SELECT * FROM jsonb_to_recordset($2::jsonb) AS x(id uuid,quality text,seconds integer)
    ), changed AS (
      UPDATE trip_stop_progress p SET eta_source_at=$3,eta_evaluated_at=$4,eta_quality=x.quality,
        status=CASE WHEN x.quality='reached' THEN 'arrived' ELSE p.status END,
        arrived_at=CASE WHEN x.quality='reached' THEN $3 ELSE p.arrived_at END
      FROM batch x WHERE p.trip_session_id=$1 AND p.route_stop_id=x.id AND p.status='upcoming'
      RETURNING p.school_id,p.trip_session_id,p.route_id,p.route_stop_id,x.seconds
    )
    INSERT INTO trip_stop_eta(school_id,trip_session_id,route_id,route_stop_id,remaining_seconds,calculated_at,estimated_arrival_at)
    SELECT school_id,trip_session_id,route_id,route_stop_id,seconds,$4,$4::timestamptz+seconds*interval '1 second'
    FROM changed WHERE seconds IS NOT NULL
    ON CONFLICT(school_id,trip_session_id,route_stop_id) DO UPDATE SET
      remaining_seconds=excluded.remaining_seconds,calculated_at=excluded.calculated_at,
      estimated_arrival_at=excluded.estimated_arrival_at
    WHERE trip_stop_eta.calculated_at<excluded.calculated_at`,[tripId,JSON.stringify(updates),source,now]);
  await tripAlerts(client,tripId,now);
  return true;
}

export async function onSignal(client,tripId) {
  await client.query('SAVEPOINT eta_signal');
  try {
    await calculate(client,tripId);
  } catch (error) {
    await client.query('ROLLBACK TO SAVEPOINT eta_signal');
    console.error('ETA deferred',error.code ?? error.name);
  }
  await client.query('RELEASE SAVEPOINT eta_signal');
}

