import {selectedStop} from '../eta/projection.js';
import {effective,readPolicy} from '../../features.js';

export async function tripAlerts(client,tripId,calculatedAt=null){
  const near=calculatedAt!==null;
  const rows=(await client.query(`SELECT r.school_id,t.bus_id,l.parent_user_id,r.student_id
    FROM trip_sessions t JOIN trip_session_students r ON r.trip_session_id=t.id
    JOIN students s ON s.id=r.student_id AND s.is_active
    JOIN parent_student_links l ON l.student_id=r.student_id AND l.is_active AND l.verification_status='verified'
    JOIN users u ON u.id=l.parent_user_id AND u.is_active
    JOIN school_memberships m ON m.user_id=u.id AND m.school_id=t.school_id AND m.is_active AND m.role='parent'
    LEFT JOIN notification_preferences p ON p.student_id=r.student_id AND p.parent_user_id=u.id
    LEFT JOIN trip_stop_eta e ON e.trip_session_id=t.id AND e.route_stop_id=${selectedStop("r.student_id","u.id","r.assigned_route_stop_id")}
    WHERE t.id=$1 AND t.status='ongoing' AND CASE WHEN $2::timestamptz IS NULL THEN coalesce(p.bus_started_enabled,true)
    ELSE coalesce(p.bus_near_stop_enabled,true) AND e.calculated_at=$2 AND e.remaining_seconds<=60::bigint*coalesce(p.near_stop_minutes,5) END`,
    [tripId,calculatedAt])).rows;
  if(!rows.length)return;
  const policy=await readPolicy(client,{actor:{schoolId:rows[0].school_id}});
  const type=near?'bus_near_stop':'bus_started';
  for(const row of rows){
    const rights=effective(policy,{role:'parent'},row.student_id);
    if(!rights['parentApp.notifications'] || near && (!rights['eta.parentEta'] || !rights['parentApp.etaVisibility']))continue;
    await client.query(`INSERT INTO notifications(school_id,recipient_user_id,student_id,bus_id,trip_session_id,notification_type,title,message,deduplication_key)
      VALUES($1,$2,$3,$4,$5,$6,$7,$8,$9) ON CONFLICT DO NOTHING`,[row.school_id,row.parent_user_id,row.student_id,row.bus_id,tripId,type,
      near?'Bus approaching':'Trip started',near?'The bus is approaching your stop.':'Your child’s trip has started.',
      [type,tripId,row.student_id].join(':')]);
  }
}
