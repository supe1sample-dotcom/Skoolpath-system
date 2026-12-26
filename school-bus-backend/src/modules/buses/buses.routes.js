import { stopRows, fleetEta } from '../eta/projection.js';
import { provenance } from '../gps/tracking.js';

export function registerBuses({ route, scoped, staff, liveTripScope, activeAssignment, tripActor }) {
  route('get', '/fleet/live', request => { staff(request); return scoped(request, async client => (await client.query(`SELECT b.id,b.school_bus_number,l.*,${provenance},${stopRows('l.active_trip_session_id')} FROM buses b LEFT JOIN bus_live_state l ON l.bus_id=b.id AND l.school_id=b.school_id AND ${liveTripScope('$1','$2')} WHERE $1::boolean OR EXISTS (SELECT 1 FROM bus_staff_assignments a WHERE a.school_id=b.school_id AND a.bus_id=b.id AND a.user_id=$2 AND a.staff_role='conductor' AND ${activeAssignment}) ORDER BY b.school_bus_number`, tripActor(request))).rows.map(fleetEta)); });
}
