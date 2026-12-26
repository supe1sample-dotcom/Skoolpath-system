import { page } from '../../shared/validation.js';
import {attachGeometry} from './geometry.js';
import {visibleMapRoutes} from '../../features.js';
import { inbox } from '../notifications/notifications.routes.js';
import { provenance, project } from '../gps/tracking.js';

import { stopRows, activeEstimates } from '../eta/projection.js';
import { trackingColumns } from '../gps/tracking.js';
export function registerSnapshot({ route, scoped, activeAssignment }) {
  route('get', '/me/snapshot', request => scoped(request, async (client,policy) => {
    const role=request.actor.role, userId=request.actor.userId;
    const manager=['school_admin','fleet_manager'].includes(role);
    const parent=role==='parent';
    const rows=async (sql,args=[]) => (await client.query(sql,args)).rows;
    const all={};
    const myLinks=parent?await rows(`SELECT l.* FROM parent_student_links l JOIN students s ON s.id=l.student_id
      WHERE l.parent_user_id=$1 AND l.is_active AND l.verification_status='verified' AND s.is_active`,[userId]):[];
    all.parent_student_links=role==='school_admin'?await rows('SELECT * FROM parent_student_links'):myLinks;
    const children=myLinks.map(l=>l.student_id), childIds=new Set(children);
    all.bus_staff_assignments=manager?await rows('SELECT * FROM bus_staff_assignments'):parent?[]:
      await rows(`SELECT a.* FROM bus_staff_assignments a WHERE a.user_id=$1 AND a.staff_role='conductor' AND ${activeAssignment}`,[userId]);
    const myBusIds=new Set(all.bus_staff_assignments.map(a=>a.bus_id));
    const scope=manager?'TRUE':parent?
      'EXISTS (SELECT 1 FROM attendance a WHERE a.student_id=ANY($1::uuid[]) AND a.trip_session_id=t.id)':
      't.started_by_user_id=$1 AND t.bus_id=ANY($2::uuid[])';
    const args=manager?[]:parent?[children]:[userId,[...myBusIds]];
    // Legacy clients expect full authorized history. Paged clients always receive active sessions.
    const paged=request.query.limit!==undefined || request.query.offset!==undefined;
    const window=paged?` LIMIT $${args.length+1} OFFSET $${args.length+2}`:'';
    const sessions=await rows(`WITH visible AS (SELECT t.* FROM trip_sessions t WHERE ${scope})
      SELECT * FROM visible WHERE status='ongoing' UNION ALL
      (SELECT * FROM visible WHERE status='completed' ORDER BY started_at DESC,id DESC${window})`,
      paged?[...args,...page(request.query)]:args);
    const sessionIds=new Set(sessions.map(t=>t.id));
    const activeIds=sessions.filter(t=>t.status==='ongoing').map(t=>t.id);
    const visibleAttendance=await rows(`SELECT * FROM attendance WHERE trip_session_id=ANY($1::uuid[])
      ${parent?'AND student_id=ANY($2::uuid[])':''}`,parent?[[...sessionIds],children]:[[...sessionIds]]);
    all.trip_stop_eta=activeEstimates(await rows(`SELECT ${trackingColumns},${stopRows('t.id')} FROM trip_sessions t
      JOIN bus_live_state l ON l.active_trip_session_id=t.id AND l.school_id=t.school_id AND l.bus_id=t.bus_id
      WHERE t.status='ongoing' AND t.id=ANY($1::uuid[])`,[activeIds]));
    all.bus_live_state=project(await rows(`SELECT l.*,${provenance} FROM bus_live_state l
      WHERE $1::boolean OR l.active_trip_session_id=ANY($2::uuid[])`,[manager,activeIds]));
    const templates=manager?await rows('SELECT * FROM recorded_templates'):parent?
      await rows(`SELECT * FROM recorded_templates WHERE id IN (SELECT trip_template_id FROM student_trip_assignments
        WHERE student_id=ANY($1::uuid[]) AND is_active)`,[children]):
      await rows(`SELECT * FROM recorded_templates WHERE is_active AND bus_id=ANY($1::uuid[])
        AND conductor_user_id=$2`,[[...myBusIds],userId]);
    const assignments=manager?await rows('SELECT * FROM student_trip_assignments'):parent?
      await rows('SELECT * FROM student_trip_assignments WHERE is_active AND student_id=ANY($1::uuid[])',[children]):
      await rows(`SELECT a.* FROM student_trip_assignments a JOIN students s ON s.id=a.student_id AND s.is_active
        WHERE a.is_active AND a.trip_template_id=ANY($1::uuid[])`,[templates.map(t=>t.id)]);
    const studentIds=manager?[]:parent?childIds:new Set([...assignments,...visibleAttendance].map(a=>a.student_id));
    const busIds=new Set([...templates,...sessions].map(t=>t.bus_id)), routeIds=new Set([...templates,...sessions].map(t=>t.route_id));
    const routeStops=await rows('SELECT * FROM route_stops WHERE is_active AND ($1::boolean OR route_id=ANY($2::uuid[])) ORDER BY route_id,stop_sequence',[manager,[...routeIds]]);
    const stopIds=new Set(routeStops.map(s=>s.stop_id));
    for (const [table,ids] of [['students',studentIds],['buses',busIds],['routes',routeIds],['stops',stopIds]]) {
      all[table]=await rows(`SELECT * FROM ${table} WHERE $1::boolean OR id=ANY($2::uuid[])`,[manager,manager?[]:[...ids]]);
    }
    const allowed=visibleMapRoutes(request.actor,policy,all.routes,templates,assignments);
    await attachGeometry(client,request.actor.schoolId,all.routes.filter(r=>allowed.has(r.id)),all.stops,routeStops);
    const users=await rows(`SELECT u.id,u.full_name,u.email,u.phone_number,m.role,m.display_code,m.is_active,
      coalesce(m.confirmed_fleet_phone=u.phone_number,false) AS fleet_phone_confirmed
      FROM users u JOIN school_memberships m ON m.user_id=u.id
      WHERE $1::text='school_admin' OR u.id=$2 OR ($1='fleet_manager' AND m.role='conductor')`,[role,userId]);
    const selectedStops=(await client.query(`SELECT p.* FROM parent_stop_selections p JOIN student_trip_assignments a
      ON a.student_id=p.student_id AND a.trip_template_id=p.trip_template_id AND a.is_active
      JOIN route_stops rs ON rs.route_id=a.route_id AND rs.id=p.route_stop_id AND rs.is_active
      WHERE p.parent_user_id=$1`,[userId])).rows.filter(s=>childIds.has(s.student_id));
    const parentEtaStops=new Set();
    if (role==='parent') {
      const ownRoster=(await client.query('SELECT trip_session_id,student_id,assigned_route_stop_id FROM trip_session_students WHERE student_id=ANY($1::uuid[]) AND trip_session_id=ANY($2::uuid[])',[Array.from(childIds),activeIds])).rows;
      const sessionTemplates=new Map(sessions.map(t=>[t.id,t.trip_template_id]));
      for (const row of ownRoster) {
        if (!childIds.has(row.student_id) || !sessionIds.has(row.trip_session_id)) continue;
        parentEtaStops.add(row.trip_session_id+':'+row.assigned_route_stop_id);
        const selected=selectedStops.find(s=>s.student_id===row.student_id&&s.trip_template_id===sessionTemplates.get(row.trip_session_id));
        if (selected) parentEtaStops.add(row.trip_session_id+':'+selected.route_stop_id);
      }
    }
    return {actor:request.actor,school:(await client.query('SELECT id,display_code,school_code,school_name,latitude,longitude,timezone FROM schools WHERE id=$1',[request.actor.schoolId])).rows[0],users,
      buses:all.buses,routes:all.routes,stops:all.stops,route_stops:routeStops,trip_templates:templates,
      students:all.students,student_trip_assignments:assignments,
      bus_staff_assignments:all.bus_staff_assignments,parent_student_links:all.parent_student_links,
      trip_sessions:role==="parent"?sessions.map(({resource_snapshot,...trip})=>trip):sessions,attendance:visibleAttendance,
      bus_live_state:all.bus_live_state.filter(l=>manager||sessionIds.has(l.active_trip_session_id)),
      trip_stop_eta:all.trip_stop_eta.filter(e=>sessionIds.has(e.trip_session_id)&&(role!=='parent'||parentEtaStops.has(e.trip_session_id+':'+e.route_stop_id))),
      parent_stop_selections:selectedStops,
      notification_preferences:(await client.query('SELECT * FROM notification_preferences WHERE parent_user_id=$1',[userId])).rows.filter(p=>childIds.has(p.student_id)),
      notifications:await inbox(client,request.actor)};
  }));
}

