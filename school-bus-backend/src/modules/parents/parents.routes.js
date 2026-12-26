export function registerParents({ lockManagement, id, must, route, scoped, linkedChild }) {
  route('put','/me/children/:id/stop',request=>{
    must(request.actor.role==='parent');id(request.params.id,'student id');
    const template=id(request.body?.trip_template_id,'trip_template_id'),stop=id(request.body?.route_stop_id,'route_stop_id');
    return scoped(request,async client=>{
      await lockManagement(client,request);
      must((await client.query(`SELECT 1 FROM parent_student_links link WHERE ${linkedChild}`,[request.actor.userId,request.params.id])).rowCount>0);
      must((await client.query(`SELECT 1 FROM student_trip_assignments a
      JOIN recorded_templates t ON t.id=a.trip_template_id AND t.school_id=a.school_id AND t.is_active AND t.route_recorded
      JOIN route_stops r ON r.route_id=t.route_id AND r.school_id=t.school_id AND r.is_active
      WHERE a.student_id=$1 AND t.id=$2 AND r.id=$3 AND a.is_active`,[request.params.id,template,stop])).rowCount>0);
      return (await client.query('INSERT INTO parent_stop_selections(school_id,parent_user_id,student_id,trip_template_id,route_stop_id) VALUES($1,$2,$3,$4,$5) ON CONFLICT(school_id,parent_user_id,student_id,trip_template_id) DO UPDATE SET route_stop_id=EXCLUDED.route_stop_id RETURNING *',[request.actor.schoolId,request.actor.userId,request.params.id,template,stop])).rows[0];
    });
  });
  route('patch','/me/children/:id/notification-preferences',request=>{
    must(request.actor.role==='parent');id(request.params.id,'student id');
    const allowed=['bus_started_enabled','bus_near_stop_enabled','picked_enabled','dropped_enabled','absent_enabled','near_stop_minutes'];
    const fields=Object.keys(request.body??{});
    must(fields.length>0&&fields.every(f=>allowed.includes(f) && (f==='near_stop_minutes' ? Number.isSafeInteger(request.body[f]) && request.body[f]>0 && request.body[f]<=2147483647 : typeof request.body[f]==='boolean')),400,'Unsupported preference');
    return scoped(request,async client=>{
      await lockManagement(client,request);
      must((await client.query(`SELECT 1 FROM parent_student_links link WHERE ${linkedChild}`,[request.actor.userId,request.params.id])).rowCount>0);
      await client.query('INSERT INTO notification_preferences(school_id,parent_user_id,student_id) VALUES($1,$2,$3) ON CONFLICT DO NOTHING',[request.actor.schoolId,request.actor.userId,request.params.id]);
      return (await client.query(`UPDATE notification_preferences SET ${fields.map((f,i)=>`${f}=$${i+3}`).join(',')} WHERE parent_user_id=$1 AND student_id=$2 RETURNING *`,[request.actor.userId,request.params.id,...fields.map(f=>request.body[f])])).rows[0];
    });
  });
}

