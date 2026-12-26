import { stopRows, activeEstimates } from '../eta/projection.js';
import { trackingColumns } from '../gps/tracking.js';
export function registerEta({ id, route, scoped, staff, tripScope, tripActor }) {
  route('get', '/trips/:id/eta', request => { staff(request); id(request.params.id,'trip id'); return scoped(request, async client => activeEstimates((await client.query(`SELECT ${trackingColumns},${stopRows('t.id')} FROM trip_sessions t JOIN bus_live_state l
    ON l.active_trip_session_id=t.id AND l.school_id=t.school_id AND l.bus_id=t.bus_id WHERE t.status='ongoing' AND t.id=$1 AND ${tripScope('t','$2','$3')}`, [request.params.id,...tripActor(request)])).rows)); });
}
