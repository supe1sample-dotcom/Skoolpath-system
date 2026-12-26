import { currentTripLocation } from '../../shared/authorization.js';

function threshold(key) {
  const seconds = Number(process.env[key] ?? 90);
  if (!Number.isSafeInteger(seconds) || seconds < 1 || seconds > 86400) throw Error('Invalid '+key);
  return seconds * 1000;
}
export const freshnessMs = () => threshold('GPS_STALE_SECONDS');
const fields = ['latitude','longitude','last_location_at','speed_kmh','heading','accuracy_meters'];

// Inactive management views retain the last known fix. Active views must prove provenance.
export const provenance = `(l.active_trip_session_id IS NULL OR ${currentTripLocation}) AS valid_fix`;
export const trackingColumns = `l.latitude,l.longitude,l.last_location_at,l.last_heartbeat_at,l.heading,l.speed_kmh,l.accuracy_meters,
  l.active_trip_session_id AS tracking_trip,${provenance}`;

export function tracking(row, now = Date.now()) {
  const active = Boolean(row.tracking_trip ?? row.active_trip_session_id);
  if (!row.valid_fix) for (const field of fields) if (field in row) row[field] = null;
  delete row.valid_fix;
  delete row.tracking_trip;
  const recent = (time, limit) => time != null && +time <= now && now - time < limit;
  row.connection_status = active && recent(row.last_heartbeat_at,threshold('GPS_CONTACT_SECONDS')) ? 'online' : 'offline';
  row.location_freshness = !row.last_location_at ? 'unavailable' :
    recent(row.last_location_at,freshnessMs()) ? 'fresh' : 'stale';
  row.tracking_available = active && row.location_freshness === 'fresh';
  row.tracking_active = active;
  return row;
}

export function project(rows) {
  const now = Date.now();
  return rows.map(row => tracking(row,now));
}

// Caller supplies a schoolTransaction client. One statement keeps trip and stops consistent.
export async function etaInput(client, tripId) {
  const {rows} = await client.query(`SELECT t.school_id,t.started_at,t.trip_type_snapshot,clock_timestamp() AS server_time,t.id AS trip_id,t.bus_id,t.route_id,${trackingColumns},
    (SELECT json_agg(json_build_object('route_stop_id',p.route_stop_id,'stop_id',s.id,
      'sequence',p.stop_sequence,'status',p.status,'eta_quality',p.eta_quality,'eta_source_at',p.eta_source_at,'eta_evaluated_at',p.eta_evaluated_at,'latitude',s.latitude,'longitude',s.longitude,
      'arrived_at',p.arrived_at,'average_travel_seconds_from_previous_stop',coalesce(p.segment_seconds,rs.average_travel_seconds_from_previous_stop))
      ORDER BY p.stop_sequence)
     FROM trip_stop_progress p JOIN route_stops rs ON rs.school_id=p.school_id
       AND rs.id=p.route_stop_id AND rs.route_id=p.route_id
     JOIN stops s ON s.school_id=p.school_id AND s.id=rs.stop_id
     WHERE p.school_id=t.school_id AND p.trip_session_id=t.id AND p.route_id=t.route_id) AS stops
    FROM trip_sessions t JOIN bus_live_state l ON l.school_id=t.school_id AND l.bus_id=t.bus_id
      AND l.active_trip_session_id=t.id WHERE t.id=$1 AND t.status='ongoing'`,[tripId]);
  return rows.length ? tracking(rows[0],+rows[0].server_time) : null;
}

