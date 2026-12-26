export function registerAttendance({ readPolicy, effective, timestamp, enforceFeatures, fail, required, id, must, route, scoped, staff, tripScope, tripActor, tripForWrite, page, lockEvent, checkCapture }) {
  async function applyAttendance(request, client, entry) {
    const tripId = id(request.params.id ?? entry.trip_id, 'trip id');
    if (request.params.id && entry.trip_id != null && id(entry.trip_id,'trip id').toLowerCase() !== tripId.toLowerCase()) {
      throw fail(400,'INVALID_INPUT','Trip identifiers must match');
    }
    const studentId = id(entry.student_id, 'student id');
    const eventId = id(entry.client_event_id, 'client_event_id');
    const trip = await tripForWrite(request, client, tripId);
    if (!timestamp(entry.device_recorded_at) || typeof entry.action!=='string')
      throw fail(400,'INVALID_INPUT','Valid action and device_recorded_at required');
    const recorded = new Date(entry.device_recorded_at);
    const action = entry.action;
    const statuses = { mark_boarded: 'boarded', mark_deboarded: 'deboarded', mark_absent: 'absent', undo: 'pending' };
    if (!Object.hasOwn(statuses, action)) throw fail(400, 'INVALID_INPUT', 'Invalid attendance action');
    const attendanceFeature = {mark_boarded:'markBoarded',mark_deboarded:'markDeboarded',mark_absent:'markAbsent',undo:'undoAttendance'}[action];
    await enforceFeatures(client,request,'attendance.'+attendanceFeature,
      ...(action==='undo'?['attendance.editAttendance']:[]),
      ...(request.actor.role==='conductor'?['conductor.attendanceAccess','attendance.busAppMarking',...(action==='undo'?['conductor.attendanceCorrections']:[])]:[]));
    let target = entry.undo_of_event_id==null ? null : id(entry.undo_of_event_id,'undo target').toLowerCase();
    if(entry.undo_of_client_event_id!=null){
      const ref=(await client.query('SELECT id FROM attendance_events WHERE trip_session_id=$1 AND student_id=$2 AND client_event_id=$3',
        [tripId,studentId,id(entry.undo_of_client_event_id,'undo client target')])).rows[0];
      must(ref && (!target || target===ref.id),409,'Undo target conflict');
      target=ref.id;
    }
    must((entry.action==='undo')===Boolean(target),409,'Undo target conflict');
    await lockEvent(client,request.actor.schoolId,eventId);
    const existing = (await client.query('SELECT * FROM attendance_events WHERE client_event_id=$1', [eventId])).rows[0];
    if (existing) {
      must(existing.trip_session_id === trip.id && existing.student_id === studentId.toLowerCase()
        && existing.performed_by_user_id === request.actor.userId && existing.action_type === entry.action
        && existing.undo_of_event_id===target && existing.previous_version === entry.expected_version
        && existing.device_recorded_at.getTime() === recorded.getTime(), 409, 'Event ID conflict');
      return { duplicate: true, event: existing, attendance:(await client.query('SELECT * FROM attendance WHERE id=$1',[existing.attendance_id])).rows[0] };
    }
    checkCapture(trip,recorded,false);
    must(trip.status === 'ongoing', 409, 'Trip is completed');
    const row = (await client.query('SELECT * FROM attendance WHERE trip_session_id=$1 AND student_id=$2 FOR UPDATE', [tripId, studentId])).rows[0];
    if (!row) throw fail(404, 'NOT_FOUND', 'Student is not on trip roster');
    must(row.version === entry.expected_version, 409, 'Attendance version conflict');
    const status = statuses[action];
    if (status === 'boarded' && trip.trip_type_snapshot !== 'pickup' || status === 'deboarded' && trip.trip_type_snapshot !== 'drop') throw fail(400, 'INVALID_INPUT', 'Action does not match trip type');
    if (action === 'undo') {
      const last = (await client.query('SELECT * FROM attendance_events WHERE attendance_id=$1 ORDER BY resulting_version DESC LIMIT 1', [row.id])).rows[0];
      must(last && last.id === target && last.action_type !== 'undo' && last.resulting_version===row.version &&
        last.new_status===row.status && last.previous_status==='pending',409,'Undo must target latest action');
    } else must(row.status === 'pending', 409, 'Attendance has already been marked');
    const saved = (await client.query(`UPDATE attendance SET status=$2,boarded_time=CASE WHEN $2='boarded' THEN now() END,deboarded_time=CASE WHEN $2='deboarded' THEN now() END,absent_time=CASE WHEN $2='absent' THEN now() END,marked_by_user_id=$3,recorded_at=$4,server_received_at=now(),version=version+1 WHERE id=$1 RETURNING *`, [row.id, status, request.actor.userId, recorded.toISOString()])).rows[0];
    const event = (await client.query('INSERT INTO attendance_events(school_id,attendance_id,trip_session_id,student_id,performed_by_user_id,client_event_id,action_type,previous_status,new_status,previous_version,resulting_version,undo_of_event_id,device_recorded_at) VALUES($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13) RETURNING *', [request.actor.schoolId,row.id,tripId,studentId,request.actor.userId,eventId,action,row.status,status,row.version,saved.version,target,recorded.toISOString()])).rows[0];
    const notificationPolicy = effective(await readPolicy(client,request),{role:'parent'},studentId.toLowerCase());
    const original=status==='pending'?row.status:status;
    if (notificationPolicy['attendance.attendanceNotifications'] && notificationPolicy['attendance.parentVisibility'] && notificationPolicy['parentApp.attendanceVisibility'] && notificationPolicy['parentApp.notifications']) await client.query(`INSERT INTO notifications(school_id,recipient_user_id,student_id,bus_id,trip_session_id,notification_type,title,message,deduplication_key)
    SELECT $1,l.parent_user_id,$2,$3,$4,$5,$6,$7,$8 FROM parent_student_links l
    JOIN users u ON u.id=l.parent_user_id AND u.is_active
    JOIN school_memberships m ON m.user_id=u.id AND m.school_id=l.school_id AND m.is_active AND m.role='parent'
    LEFT JOIN notification_preferences p ON p.parent_user_id=l.parent_user_id AND p.student_id=l.student_id AND p.school_id=l.school_id
    WHERE ($9::uuid IS NULL OR EXISTS (SELECT 1 FROM notifications n JOIN attendance_events ae ON ae.client_event_id::text=n.deduplication_key WHERE ae.id=$9 AND n.recipient_user_id=l.parent_user_id AND n.trip_session_id=$4 AND n.student_id=$2)) AND l.student_id=$2 AND l.is_active AND l.verification_status='verified' AND
    ($5='picked' AND coalesce(p.picked_enabled,true) OR $5='dropped' AND coalesce(p.dropped_enabled,true) OR $5='absent' AND coalesce(p.absent_enabled,true))
    ON CONFLICT DO NOTHING`, [request.actor.schoolId,studentId,trip.bus_id,tripId,original === 'boarded' ? 'picked' : original === 'deboarded' ? 'dropped' : 'absent',target?'Attendance corrected':'Student status updated',target?'Previous mark undone. Status is pending.':`Student is ${status}`,event.client_event_id,target]);
    return { attendance: saved, event };
  }

  route('post', '/trips/:id/attendance-events', request => { staff(request); return scoped(request, client => applyAttendance(request, client, request.body ?? {})); });
  route('get', '/trips/:id/attendance-events', request => { staff(request); id(request.params.id, 'trip id'); return scoped(request, async client => (await client.query(`SELECT r.* FROM attendance_events r JOIN trip_sessions t ON t.id=r.trip_session_id AND t.school_id=r.school_id WHERE t.id=$1 AND ${tripScope('t','$2','$3')} ORDER BY r.server_received_at DESC,r.resulting_version DESC,r.id DESC LIMIT $4 OFFSET $5`, [request.params.id,...tripActor(request),...page(request.query)])).rows); });
  return { applyAttendance };
}

