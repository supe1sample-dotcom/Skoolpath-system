import { schoolTransaction } from '../config/database.js';
import { filterOperational, guardOperation, effective } from '../features.js';
import { fail, must } from './validation.js';

const protectedViews = new Set([
  '/me/snapshot','/me/children/:id/status','/me/children/:id/notification-preferences',
  '/me/trip-templates','/trips','/trips/:id/roster','/trips/:id/attendance-events',
  '/trips/:id/end','/fleet/live','/trips/:id/eta','/notifications','/notifications/:id/read','/events',
]);
const scoped = (request, work) => schoolTransaction(request.actor.schoolId, request.actor.userId, async client => {
  const path = request.route?.path;
  if (!protectedViews.has(path) || path==='/trips/:id/attendance-events' && request.method==='POST') return work(client);
  const policy = await guardOperation(client,request,path);
  const result = await work(client,policy);
  if (path==='/me/snapshot' && request.actor.role==='parent' && policy.overrides?.student) {
    const visible = new Set();
    const roster = await client.query(`SELECT trip_session_id,student_id,assigned_route_stop_id FROM trip_session_students
      WHERE student_id=ANY($1::uuid[]) AND trip_session_id=ANY($2::uuid[])`,
      [result.students.map(student=>student.id),result.trip_sessions.filter(t=>t.status==='ongoing').map(t=>t.id)]);
    for (const record of roster.rows) {
      const rights = effective(policy,request.actor,record.student_id);
      if (!rights['parentApp.etaVisibility']) continue;
      visible.add(record.trip_session_id+':'+record.assigned_route_stop_id);
      const trip=result.trip_sessions.find(t=>t.id===record.trip_session_id);
      const selection=result.parent_stop_selections.find(s=>s.student_id===record.student_id && s.trip_template_id===trip?.trip_template_id);
      if (selection) visible.add(record.trip_session_id+':'+selection.route_stop_id);
    }
    result.trip_stop_eta=result.trip_stop_eta.filter(row=>visible.has(row.trip_session_id+':'+row.route_stop_id));
  }
  return result == null ? result : filterOperational(request,path,result,policy);
},request.route?.path==='/me/snapshot');
const staff = request => must(['school_admin', 'fleet_manager', 'conductor'].includes(request.actor.role));
const admin = request => must(request.actor.role === 'school_admin');
// The bus row can retain the previous trip's coordinates until a new fix arrives.
const currentTripLocation = `(l.last_location_at IS NULL OR EXISTS (
  SELECT 1 FROM bus_location_history h WHERE h.school_id=l.school_id AND h.bus_id=l.bus_id
  AND h.trip_session_id=l.active_trip_session_id AND h.device_recorded_at=l.last_location_at
  AND h.latitude=l.latitude AND h.longitude=l.longitude
))`;
const liveTripScope = (manager, user) => `(${manager}::boolean OR EXISTS (
  SELECT 1 FROM trip_sessions t WHERE t.id=l.active_trip_session_id AND t.school_id=l.school_id
  AND t.bus_id=l.bus_id AND t.started_by_user_id=${user} AND t.status='ongoing'
))`;
export const assignedAt = instant => `a.is_active AND a.assigned_from <= ${instant} AND (a.assigned_until IS NULL OR a.assigned_until > ${instant})`;
const activeAssignment = assignedAt('now()');
const tripScope = (alias, manager, user) => `(${manager}::boolean OR (${alias}.started_by_user_id=${user} AND EXISTS (
  SELECT 1 FROM bus_staff_assignments a WHERE a.school_id=${alias}.school_id
  AND a.bus_id=${alias}.bus_id AND a.user_id=${user} AND a.staff_role='conductor' AND ${activeAssignment}
)))`;
const tripActor = request => [request.actor.role !== 'conductor', request.actor.userId];
const tripForWrite = async (request, client, tripId) => {
  const trip = (await client.query(`SELECT t.* FROM trip_sessions t WHERE t.id=$1 AND ${tripScope('t','$2','$3')} FOR UPDATE`, [tripId, ...tripActor(request)])).rows[0];
  if (!trip) throw fail(404,'NOT_FOUND','Trip not found');
  return trip;
};
const linkedChild = "link.parent_user_id=$1 AND link.student_id=$2 AND link.is_active AND link.verification_status='verified' AND EXISTS (SELECT 1 FROM students s WHERE s.id=link.student_id AND s.school_id=link.school_id AND s.is_active)";

export { scoped, staff, admin, currentTripLocation, liveTripScope, activeAssignment, tripScope, tripActor, tripForWrite, linkedChild };
