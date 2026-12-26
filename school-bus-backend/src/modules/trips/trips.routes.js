import { assignedAt } from '../../shared/authorization.js';
import { tripAlerts } from '../notifications/trip-alerts.js';
import { applyHistory } from '../eta/learning.js';
export function registerTrips({ timestamp, enforceFeatures, lockManagement, uuid, fail, id, must, route, scoped, staff, activeAssignment, tripScope, tripActor, tripForWrite, page, summary }) {
  async function roster(client,request,tripId) {
    return (await client.query(`SELECT a.*,ss.student_snapshot,ss.stop_sequence_snapshot,
    coalesce(ss.student_snapshot->>'full_name',s.full_name) AS full_name,
    coalesce(ss.student_snapshot->>'admission_number',s.admission_number) AS admission_number,
    ss.assigned_route_stop_id FROM attendance a
    JOIN students s ON s.id=a.student_id AND s.school_id=a.school_id
    JOIN trip_session_students ss ON ss.trip_session_id=a.trip_session_id AND ss.student_id=a.student_id AND ss.school_id=a.school_id
    JOIN trip_sessions t ON t.id=a.trip_session_id AND t.school_id=a.school_id
    WHERE a.trip_session_id=$1 AND ${tripScope('t','$2','$3')} ORDER BY full_name,a.student_id`,
      [tripId,...tripActor(request)])).rows;
  }

  route('post', '/trips', (request,response) => { staff(request); const templateId = id(request.body?.trip_template_id, 'trip_template_id'); return scoped(request, async client => {
    await lockManagement(client,request);
    if (request.app.locals.stopping) {
      response.status(503);
      return {error:{code:'SERVICE_UNAVAILABLE',message:'Server shutdown check in progress. Retry shortly.'}};
    }
    if (request.actor.role==='conductor') {
      await enforceFeatures(client,request,'conductor.tripStart');
      if (!(await client.query("SELECT 1 FROM school_memberships WHERE user_id=$1 AND role='conductor' AND is_active",[request.actor.userId])).rowCount) throw fail(401,'UNAUTHORIZED','Invalid session');
    }
    const template = (await client.query(`SELECT t.* FROM trip_templates t WHERE t.id=$1 AND t.is_active
    AND EXISTS (SELECT 1 FROM buses b WHERE b.id=t.bus_id AND b.is_active)
    AND (t.route_id IS NULL OR EXISTS (SELECT 1 FROM routes r WHERE r.id=t.route_id AND r.is_active)) AND ($2::boolean OR t.conductor_user_id=$3 AND EXISTS (SELECT 1 FROM bus_staff_assignments a WHERE a.school_id=t.school_id AND a.bus_id=t.bus_id AND a.user_id=$3 AND a.staff_role='conductor' AND ${activeAssignment})) FOR UPDATE OF t`, [templateId, ...tripActor(request)])).rows[0];
    if (!template) throw fail(404, 'NOT_FOUND', 'Trip template not found');
    await client.query('SELECT expire_recordings()');
    must(!(await client.query(`SELECT 1 FROM trip_sessions s JOIN trip_templates t ON t.id=s.trip_template_id
      WHERE s.status='ongoing' AND s.bus_id<>$1 AND (t.conductor_user_id=$2 OR s.started_by_user_id=$2)`,
      [template.bus_id,template.conductor_user_id])).rowCount,409,'Conductor already on another active trip');
    must(!(await client.query('SELECT 1 FROM student_trip_assignments WHERE trip_template_id=$1 AND needs_stop LIMIT 1',[template.id])).rowCount,
      409,'School must review student stops for the new route before starting this trip');
    must(template.conductor_user_id && template.route_id && (await client.query(`SELECT 1 FROM recorded_templates
      WHERE id=$1 AND route_recorded AND NOT EXISTS (SELECT 1 FROM route_recordings WHERE (bus_id=$2 OR conductor_id=$3) AND ended_at IS NULL)`,
      [template.id,template.bus_id,template.conductor_user_id])).rowCount,409,'Assign a conductor and complete route recording before starting this trip');
    const active = (await client.query("SELECT * FROM trip_sessions WHERE bus_id=$1 AND status='ongoing' FOR UPDATE",[template.bus_id])).rows[0];
    if (active) {
      must(active.started_by_user_id===request.actor.userId && active.trip_template_id===template.id,409,'Bus already in use');
      response.status(409);
      return {error:{code:'CONFLICT',message:'Trip already active'},active_trip:{...active,roster:await roster(client,request,active.id)}};
    }
    const trip = (await client.query(`INSERT INTO trip_sessions(school_id,trip_template_id,bus_id,route_id,started_by_user_id,trip_name_snapshot,trip_type_snapshot,started_at,resource_snapshot)
    SELECT $1,$2,$3,$4,$5,$6,$7,clock_timestamp(),jsonb_build_object(
      'school_bus_number',b.school_bus_number,'registration_number',b.registration_number,
      'route_name',r.route_name,'started_by_name',u.full_name,'conductor_user_id',c.id,
      'conductor_name',c.full_name)
    FROM buses b JOIN routes r ON r.id=$4 JOIN users u ON u.id=$5 JOIN trip_templates tt ON tt.id=$2
    LEFT JOIN users c ON c.id=coalesce(tt.conductor_user_id,$8::uuid) WHERE b.id=$3 RETURNING *`, [request.actor.schoolId, template.id, template.bus_id, template.route_id, request.actor.userId, template.trip_name, template.trip_type,request.actor.role==='conductor'?request.actor.userId:null])).rows[0];
    // Lock waits can cross an assignment boundary. Compare against the database instant, without JS rounding.
    if (request.actor.role==='conductor') {
      const valid=await client.query(`SELECT 1 FROM trip_sessions t JOIN bus_staff_assignments a
        ON a.school_id=t.school_id AND a.bus_id=t.bus_id AND a.user_id=t.started_by_user_id
        WHERE t.id=$1 AND a.staff_role='conductor' AND ${assignedAt('t.started_at')}`,[trip.id]);
      if (!valid.rowCount) throw fail(409,'CONFLICT','Trip start outside assignment window');
    }
    await client.query(`INSERT INTO trip_session_students(school_id,trip_session_id,route_id,student_id,assigned_route_stop_id,stop_sequence_snapshot,student_snapshot) SELECT $1,$2,$3,a.student_id,a.assigned_route_stop_id,rs.stop_sequence,
    jsonb_build_object('full_name',s.full_name,'admission_number',s.admission_number,'class_name',s.class_name,'section',s.section,'assignment_id',a.id,'stop_id',rs.stop_id,'stop_name',st.stop_name) FROM student_trip_assignments a JOIN route_stops rs ON rs.id=a.assigned_route_stop_id AND rs.school_id=a.school_id JOIN students s ON s.id=a.student_id AND s.school_id=a.school_id JOIN stops st ON st.id=rs.stop_id WHERE a.trip_template_id=$4 AND a.is_active AND rs.is_active AND s.is_active ORDER BY a.student_id`, [request.actor.schoolId, trip.id, trip.route_id, template.id]);
    await client.query('INSERT INTO attendance(school_id,trip_session_id,student_id,trip_type_snapshot) SELECT school_id,trip_session_id,student_id,$2 FROM trip_session_students WHERE trip_session_id=$1', [trip.id, trip.trip_type_snapshot]);
    await client.query('INSERT INTO trip_stop_progress(school_id,trip_session_id,route_id,route_stop_id,stop_sequence,segment_seconds,eta_quality) SELECT $1,$2,$3,id,stop_sequence,average_travel_seconds_from_previous_stop,\'unavailable\' FROM route_stops WHERE route_id=$3 AND is_active', [request.actor.schoolId, trip.id, trip.route_id]);
    await client.query('INSERT INTO bus_live_state(school_id,bus_id,active_trip_session_id,last_heartbeat_at) VALUES($1,$2,$3,now()) ON CONFLICT(school_id,bus_id) DO UPDATE SET active_trip_session_id=EXCLUDED.active_trip_session_id,last_heartbeat_at=EXCLUDED.last_heartbeat_at', [request.actor.schoolId, trip.bus_id, trip.id]);
    await applyHistory(client,trip);
    await tripAlerts(client,trip.id);
    return {...trip,roster:await roster(client,request,trip.id)};
  }); });

  route('get','/trips',request=>{
    staff(request);
    const {status=null,bus_id=null,started_by_user_id=null,trip_template_id=null,from=null,to=null}=request.query;
    for (const value of [bus_id,started_by_user_id,trip_template_id]) if(value!==null) id(value,'resource');
    if (![null,'ongoing','completed'].includes(status) ||
        [from,to].some(v=>v!==null && (!timestamp(v))) ||
        (from && to && Date.parse(from)>=Date.parse(to))) throw fail(400,'INVALID_INPUT','Invalid trip filter');
    return scoped(request,async client=>(await client.query(`SELECT ${summary} FROM trip_sessions t
    WHERE ${tripScope('t','$1','$2')} AND ($3::text IS NULL OR status=$3)
    AND ($4::uuid IS NULL OR bus_id=$4) AND ($5::uuid IS NULL OR started_by_user_id=$5)
    AND ($6::uuid IS NULL OR trip_template_id=$6)
    AND ($7::timestamptz IS NULL OR started_at >= $7) AND ($8::timestamptz IS NULL OR started_at < $8)
    ORDER BY started_at DESC,t.id DESC LIMIT $9 OFFSET $10`,
      [...tripActor(request),status,bus_id,started_by_user_id,trip_template_id,from&&new Date(from),to&&new Date(to),...page(request.query)])).rows);
  });
  route('get','/trips/:id/roster',request=>{
    staff(request);
    return scoped(request,client=>roster(client,request,id(request.params.id,'trip id')));
  });
  route('post','/trips/:id/end',request=>{
    staff(request);
    return scoped(request,async client=>{
      if(request.actor.role==='conductor') await enforceFeatures(client,request,'conductor.tripEnd');
      const trip=await tripForWrite(request,client,id(request.params.id,'trip id'));
      if(trip.status==='ongoing') {
        await client.query("UPDATE trip_stop_progress SET status='passed',departed_at=greatest(arrived_at,clock_timestamp()) WHERE trip_session_id=$1 AND status='arrived'",[trip.id]);
        await client.query("UPDATE trip_sessions SET status='completed',ended_at=clock_timestamp(),ended_by_user_id=$2 WHERE id=$1",[trip.id,request.actor.userId]);
      }
      return (await client.query(`SELECT ${summary} FROM trip_sessions t WHERE id=$1`,[trip.id])).rows[0];
    });
  });
}

