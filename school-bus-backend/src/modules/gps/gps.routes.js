import { onSignal } from '../eta/engine.js';
import { perMinute } from '../../shared/rate-limit.js';
import { freshnessMs } from './tracking.js';

const directLimit = perMinute(120);
const syncLimit = perMinute(600);
const telemetry = {heading:359.99,speed_kmh:999999.99,accuracy_meters:99999999.99};

export function registerGps({ timestamp, enforceFeatures, fail, id, must, route, scoped, staff, currentTripLocation, tripForWrite, lockEvent, checkCapture }) {
  async function authorize(request, client, queued) {
    (queued ? syncLimit : directLimit)(request.actor.userId);
    if (request.actor.role==='conductor') await enforceFeatures(client,request,'conductor.gpsAccess','liveGps.busAppGpsCollection');
  }
  async function applyLocation(request, client, entry, queued=false) {
    await authorize(request,client,queued);
    if (Buffer.byteLength(JSON.stringify(entry))>4096) throw fail(413,'PAYLOAD_TOO_LARGE','GPS sample exceeds 4096 bytes');
    const tripId = id(request.params.id ?? entry.trip_id, 'trip id');
    if (request.params.id && entry.trip_id !== undefined && id(entry.trip_id,'trip id').toLowerCase() !== tripId.toLowerCase()) {
      throw fail(400,'INVALID_INPUT','Trip identifiers must match');
    }
    const locationId = id(entry.client_location_id, 'client_location_id');
    const {latitude,longitude,device_recorded_at:time} = entry;
    for (const [key,max] of Object.entries(telemetry)) {
      const n=entry[key];
      if(n!=null && (!Number.isFinite(n) || n<0 || n>max)) throw fail(400,'INVALID_INPUT','Invalid '+key);
    }
    if (!Number.isFinite(latitude) || latitude < -90 || latitude > 90 || !Number.isFinite(longitude) || longitude < -180 || longitude > 180) throw fail(400,'INVALID_INPUT','Invalid coordinates');
    if (!timestamp(time)) throw fail(400,'INVALID_INPUT','Valid device_recorded_at required');
    const recorded = new Date(time);
    const trip = await tripForWrite(request, client, tripId);
    await lockEvent(client,request.actor.schoolId,locationId,trip.bus_id);
    const previous = (await client.query(`SELECT trip_session_id, device_recorded_at,
    latitude=$3::numeric(9,6) AND longitude=$4::numeric(9,6)
    AND speed_kmh IS NOT DISTINCT FROM $5::numeric(8,2)
    AND heading IS NOT DISTINCT FROM $6::numeric(6,2)
    AND accuracy_meters IS NOT DISTINCT FROM $7::numeric(10,2) AS matches
    FROM bus_location_history WHERE bus_id=$1 AND client_location_id=$2`,
      [trip.bus_id,locationId,latitude,longitude,entry.speed_kmh,entry.heading,entry.accuracy_meters])).rows[0];
    if (previous) {
      must(previous.trip_session_id===trip.id && previous.matches && previous.device_recorded_at.getTime()===recorded.getTime(),409,'Location ID conflict');
      return {duplicate:true};
    }
    checkCapture(trip,recorded,true);
    const result = await client.query('INSERT INTO bus_location_history(school_id,bus_id,trip_session_id,client_location_id,latitude,longitude,speed_kmh,heading,accuracy_meters,device_recorded_at) VALUES($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) ON CONFLICT (school_id,bus_id,client_location_id) DO NOTHING RETURNING *', [request.actor.schoolId,trip.bus_id,tripId,locationId,latitude,longitude,entry.speed_kmh ?? null,entry.heading ?? null,entry.accuracy_meters ?? null,recorded.toISOString()]);
    must(result.rowCount,409,'Location ID conflict');
    const received = result.rows[0].server_received_at;
    if (trip.status !== 'ongoing' || recorded <= received.getTime()-freshnessMs() || recorded > received) return {stored:true,live:false};
    const live = (await client.query(`INSERT INTO bus_live_state(school_id,bus_id,active_trip_session_id,latitude,longitude,speed_kmh,heading,accuracy_meters,last_location_at,last_heartbeat_at)
    VALUES($1,$2,$3,$4,$5,$6,$7,$8,$9,CASE WHEN $10::boolean THEN NULL ELSE now() END)
    ON CONFLICT(school_id,bus_id) DO UPDATE SET active_trip_session_id=$3,
    last_heartbeat_at=greatest(bus_live_state.last_heartbeat_at,excluded.last_heartbeat_at),
    latitude=$4,longitude=$5,speed_kmh=$6,heading=$7,accuracy_meters=$8,last_location_at=$9
    WHERE bus_live_state.last_location_at IS NULL OR bus_live_state.last_location_at<$9 RETURNING *`,
      [request.actor.schoolId,trip.bus_id,tripId,latitude,longitude,entry.speed_kmh,entry.heading,entry.accuracy_meters,recorded.toISOString(),queued])).rows[0];
    if (!live) return {stored:true,live:false};
    await onSignal(client,tripId);
    const visible = await client.query(`SELECT 1 FROM bus_live_state l WHERE l.bus_id=$1 AND ${currentTripLocation}`, [trip.bus_id]);
    return visible.rowCount ? { stored: true, live: true, location: live } : { stored: true, live: false };
  }
  route('post', '/trips/:id/heartbeat', request => {
    must(request.actor.role==='conductor');
    if (Object.keys(request.body ?? {}).length || Array.isArray(request.body)) throw fail(400,'INVALID_INPUT','Expected empty object');
    return scoped(request, async client => {
      await authorize(request,client,false);
      const trip = await tripForWrite(request,client,id(request.params.id,'trip id'));
      must(trip.status==='ongoing',409,'Trip is complete');
      const result = await client.query(`UPDATE bus_live_state SET last_heartbeat_at=greatest(last_heartbeat_at,now())
        WHERE bus_id=$1 AND active_trip_session_id=$2 RETURNING last_heartbeat_at`,[trip.bus_id,trip.id]);
      must(result.rowCount,409,'Inactive tracking session');
      await onSignal(client,trip.id);
      return result.rows[0];
    });
  });
  route('post', '/trips/:id/locations', request => { staff(request); return scoped(request, client => applyLocation(request, client, request.body ?? {})); });
  return { applyLocation };
}
