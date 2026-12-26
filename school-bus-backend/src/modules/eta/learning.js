import { freshnessMs } from '../gps/tracking.js';

export function meters(a,b) {
  const rad=Math.PI/180;
  const h=Math.sin((a.latitude-b.latitude)*rad/2)**2+
    Math.cos(a.latitude*rad)*Math.cos(b.latitude*rad)*Math.sin((a.longitude-b.longitude)*rad/2)**2;
  return 12742000*Math.asin(Math.min(1,Math.sqrt(h)));
}

function locate(fix,points) {
  const error=Number(fix.accuracy_meters ?? 10);
  const lat=Number(fix.latitude),lon=Number(fix.longitude);
  let best=null, distance=Infinity, first, onRoute=!points.length;
  for (const point of points) {
    if (Math.abs(lat-point.latitude)>.0015) continue;
    const delta=Math.abs(lon-point.longitude);
    if (Math.abs(lat)<80 && delta>.01 && delta<359.99) continue;
    const d=meters(fix,point);
    if (d<=150) onRoute=true;
    if (error>30 || d+error>30) continue;
    first??=point.sequence;
    if (point.sequence-first>10) return {onRoute,point:null}; // Repeated road or long stationary cluster.
    if (d<distance) { best=point.sequence; distance=d; }
  }
  return {onRoute,point:best};
}

export const matchPoint=(fix,points)=>locate(fix,points).point;

export function observations(fixes,points,gap,start=fixes[0]?.device_recorded_at) {
  if (fixes.length<2) return [];
  const end=fixes.at(-1).device_recorded_at;
  const delay=fixes[0].device_recorded_at-start;
  if (delay<0 || end-fixes[0].device_recorded_at<5000 || end-start>7200000) return [];
  // A delayed first fix can teach the remaining time but not the entire leg.
  const samples=delay<=10000 && delay<gap ? [[0,Math.round((end-start)/1000)]] : [];
  let last=0;
  for (const [i,fix] of fixes.entries()) {
    if (Number(fix.accuracy_meters??10)>30) return [];
    if (i) {
      const dt=fix.device_recorded_at-fixes[i-1].device_recorded_at;
      if (dt<=0 || dt>=gap || meters(fix,fixes[i-1])>dt*.04+30) return [];
    }
    const {point,onRoute}=locate(fix,points);
    if (!onRoute) return [];
    const left=Math.round((end-fix.device_recorded_at)/1000);
    if (point && point<last-2) return [];
    if (point>last && left>0) { samples.push([point,left]); last=point; }
  }
  return samples;
}

async function checkpoints(client,input,next) {
  return (await client.query(`SELECT sequence,latitude,longitude FROM route_checkpoints
    WHERE school_id=$1 AND route_id=$2 AND stop_sequence=$3 ORDER BY sequence`,
    [input.school_id,input.route_id,next.sequence])).rows;
}

export async function learn(client,input,previous,next) {
  if (['possible_skip','ambiguous'].includes(next.eta_quality)) return;
  const start=new Date(previous ? previous.arrived_at : input.started_at);
  const end=input.last_location_at;
  if (end-start<5000 || end-start>7200000) return;
  const {rows}=await client.query(`SELECT device_recorded_at,latitude,longitude,accuracy_meters
    FROM bus_location_history WHERE school_id=$1 AND trip_session_id=$2 AND bus_id=$3
    AND device_recorded_at BETWEEN $4 AND $5 ORDER BY device_recorded_at LIMIT 14401`,
    [input.school_id,input.trip_id,input.bus_id,start,end]);
  if (!rows.length || +rows.at(-1).device_recorded_at!==+end ||
      (previous && +rows[0].device_recorded_at!==+start)) return;
  const samples=observations(rows,await checkpoints(client,input,next),freshnessMs(),start);
  if (!samples.length) return;
  await client.query(`INSERT INTO eta_observations(school_id,trip_session_id,route_stop_id,previous_stop_id,checkpoint,seconds)
    SELECT $1,$2,$3,$4,(v->>0)::int,(v->>1)::int FROM jsonb_array_elements($5::jsonb) v
    ON CONFLICT DO NOTHING`,[input.school_id,input.trip_id,next.route_stop_id,previous?.route_stop_id,JSON.stringify(samples)]);
}

const history=`FROM eta_observations o JOIN trip_sessions t
  ON t.school_id=o.school_id AND t.id=o.trip_session_id
  WHERE o.school_id=$1 AND t.route_id=$2 AND t.trip_type_snapshot=$3 AND t.status='completed'`;

export async function remaining(client,input,previous,next) {
  const point=matchPoint(input,await checkpoints(client,input,next));
  if (!point) return null;
  const {rows}=await client.query(`SELECT round(avg(o.seconds))::int AS seconds ${history}
    AND o.route_stop_id=$4 AND o.previous_stop_id IS NOT DISTINCT FROM $5 AND o.checkpoint=$6`,
    [input.school_id,input.route_id,input.trip_type_snapshot,next.route_stop_id,previous?.route_stop_id,point]);
  return rows[0].seconds;
}

export async function applyHistory(client,trip) {
  await client.query(`WITH ordered AS (
    SELECT route_stop_id,lag(route_stop_id) OVER (ORDER BY stop_sequence) AS previous
    FROM trip_stop_progress WHERE school_id=$1 AND trip_session_id=$4
  ), averages AS (
    SELECT o.route_stop_id,o.previous_stop_id,round(avg(o.seconds))::int AS seconds ${history}
    AND o.checkpoint=0 GROUP BY o.route_stop_id,o.previous_stop_id
  )
  UPDATE trip_stop_progress p SET segment_seconds=a.seconds FROM ordered s JOIN averages a
    ON a.route_stop_id=s.route_stop_id AND a.previous_stop_id IS NOT DISTINCT FROM s.previous
  WHERE p.school_id=$1 AND p.trip_session_id=$4 AND p.route_stop_id=s.route_stop_id`,
  [trip.school_id,trip.route_id,trip.trip_type_snapshot,trip.id]);
}
