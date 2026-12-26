export function registerOfflineSync({ timestamp, uuid, fail, id, route, scoped, staff, applyAttendance, applyLocation, publicError }) {
  const attendanceFields = ['student_id','client_event_id','action','expected_version','undo_of_event_id','undo_of_client_event_id'];
  const gpsFields = ['client_location_id','latitude','longitude','speed_kmh','heading','accuracy_meters'];
  function validateSync(entry) {
    const attendance = entry.type==='attendance';
    const fields = ['type','trip_id','device_recorded_at',...(attendance?attendanceFields:gpsFields)];
    const reject = () => { throw fail(400,'INVALID_INPUT','Invalid sync event'); };
    if ((!attendance && entry.type!=='location') || Object.keys(entry).some(k=>!fields.includes(k)) ||
        Buffer.byteLength(JSON.stringify(entry))>4096) reject();
    id(entry.trip_id,'trip_id');
    if (attendance) {
      const time=entry.device_recorded_at;
      if (!timestamp(time)) reject();
      id(entry.student_id,'student_id');
      id(entry.client_event_id,'client_event_id');
      if (!Number.isSafeInteger(entry.expected_version) || entry.expected_version<0 ||
          entry.expected_version>2147483647 || !['mark_boarded','mark_deboarded','mark_absent','undo'].includes(entry.action)) reject();
      for (const key of ['undo_of_event_id','undo_of_client_event_id']) if(entry[key]!=null) id(entry[key],key);
      if ((entry.action==='undo')!==Boolean(entry.undo_of_event_id || entry.undo_of_client_event_id)) reject();
    }
  }

  async function syncOne(request,client,entry) {
    const {userId,role,sessionId}=request.actor;
    const active=await client.query(`SELECT 1 FROM lookup_api_session($1) s
    JOIN school_memberships m ON m.user_id=s.session_user_id AND m.school_id=s.session_school_id
    JOIN users u ON u.id=m.user_id AND u.is_active JOIN schools c ON c.id=m.school_id AND c.is_active
    WHERE s.session_id=$2 AND m.user_id=$3 AND m.role=$4 AND m.is_active`,
      [request.tokenDigest,sessionId,userId,role]);
    if(!active.rowCount) throw fail(401,'UNAUTHORIZED','Session no longer active');
    if(entry.type==='location') return applyLocation(request,client,entry,true);
    try {
      return await applyAttendance(request,client,entry);
    } catch(error) {
      if(error.status===409) {
        const state=(await client.query('SELECT status,version FROM attendance WHERE trip_session_id=$1 AND student_id=$2',
          [entry.trip_id,entry.student_id])).rows[0];
        if(state) error.current=state;
      }
      throw error;
    }
  }

  route('post', '/sync', async request => {
    staff(request);
    const events=request.body?.events;
    if (!Array.isArray(events) || events.length>100 || Object.keys(request.body).length!==1)
      throw fail(400,'INVALID_INPUT','Expected events array of up to 100');
    const results=[], blocked=new Set();
    for (const item of events) {
      const entry=item ?? {};
      const raw=entry.type==='location'?entry.client_location_id:entry.client_event_id;
      const key=typeof raw==='string' && uuid.test(raw)?raw:null;
      const chain=entry.type==='attendance' && typeof entry.trip_id==='string' && typeof entry.student_id==='string'
        ? (entry.trip_id+':'+entry.student_id).toLowerCase():null;
      try {
        validateSync(entry);
        if(chain && blocked.has(chain)) throw fail(409,'DEPENDENCY_FAILED','Earlier attendance event failed');
        const value=await scoped(request,client=>syncOne(request,client,entry));
        results.push({id:key,ok:true,outcome:value.duplicate?'duplicate':'applied',value});
      } catch(error) {
        if(chain) blocked.add(chain);
        const {status,code,message}=publicError(error);
        const outcome=status>=500||status===429?'retryable':status===409?'conflict':[401,403,404].includes(status)?'unauthorized':'invalid';
        results.push({id:key,ok:false,outcome,code,message,...(error.current?{current:error.current}:{})});
      }
    }
    return {results};
  });
}
