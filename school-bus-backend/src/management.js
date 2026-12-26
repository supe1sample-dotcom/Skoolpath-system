import { allowedFeatures, enforceFeatures, registerPolicies } from './features.js';
import { createHash } from 'node:crypto';
export { enforceFeatures };
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const str = value => typeof value === 'string' && value.trim().length > 0 && value.length <= 255;
const optionalText = value => value === null || typeof value === 'string' && value.length <= 1000;
const bool = value => typeof value === 'boolean';
const key = value => typeof value === 'string' && uuid.test(value);
const nullableKey = value => value===null || key(value);
const int = (value, min) => Number.isSafeInteger(value) && value >= min && value <= 2147483647;
const coord = max => value => typeof value === 'number' && Math.abs(value) <= max;
export const timestamp = value => typeof value === 'string' && /^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(?:\.\d+)?(?:Z|[+-]\d\d:\d\d)$/.test(value) && value.length<=40
  && value.slice(0,4)!=='0000' && value.slice(11,13)<'24' && Number.isFinite(Date.parse(value))
  && new Date(value.slice(0,10)).toISOString().slice(0,10)===value.slice(0,10);
const clock = value => value === null || typeof value === 'string' && /^(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d)?$/.test(value);
const normalizePhone = value => {
  if (typeof value !== 'string') return value;
  const number = value.trim().replace(/^\+91 +/, '+91');
  return /^[6-9]\d{9}$/.test(number) ? '+91'+number : number;
};
const phone = value => typeof value === 'string' && /^\+(?:91[6-9]\d{9}|(?!91)[1-9]\d{1,14})$/.test(value);
const oneOf = (...values) => value => values.includes(value);
const duration = 'average_travel_seconds_from_previous_stop';
const models = {
  students: ['students', { admission_number:str, full_name:str, class_name:str, section:optionalText, pending_bus_id:v=>v===null, is_active:bool }, 'admission_number full_name class_name', 'studentManagement'],
  buses: ['buses', { school_bus_number:str, registration_number:str, capacity:v=>int(v,1), is_active:bool }, 'school_bus_number registration_number capacity', 'busManagement'],
  routes: ['routes', { route_name:str, description:optionalText, is_active:bool }, 'route_name', 'tripManagement'],
  stops: ['stops', { stop_name:str, latitude:coord(90), longitude:coord(180), address:optionalText, is_active:bool }, 'stop_name latitude longitude', 'tripManagement'],
  'route-stops': ['route_stops', { route_id:key, stop_id:key, stop_sequence:v=>int(v,1), [duration]:v=>int(v,0), is_active:bool }, 'route_id stop_id stop_sequence', 'tripManagement'],
  'trip-templates': ['trip_templates', { bus_id:key, route_id:nullableKey, trip_name:str, trip_type:oneOf('pickup','drop'), is_active:bool, scheduled_departure_time:clock,
    conductor_user_id:nullableKey, operating_days:v=>Array.isArray(v) && v.length>0 && v.length===new Set(v).size && v.every(day=>int(day,0)&&day<=6) }, 'bus_id trip_name trip_type', 'tripManagement'],
  'student-assignments': ['student_trip_assignments', { student_id:key, trip_template_id:key, route_id:key, assigned_route_stop_id:key, is_active:bool }, 'student_id trip_template_id route_id assigned_route_stop_id', 'studentManagement'],
  'parent-links': ['parent_student_links', { parent_user_id:key, student_id:key, relationship:str, verification_status:oneOf('pending','verified','rejected'), verified_at:v=>v===null||timestamp(v), is_active:bool }, 'parent_user_id student_id relationship', 'studentManagement', true],
  'guardian-contacts': ['student_guardian_contacts', { student_id:key, guardian_name:str, phone_number:phone, relationship:str, is_authorized:bool }, 'student_id guardian_name phone_number relationship', 'studentManagement', true],
  'staff-assignments': ['bus_staff_assignments', { bus_id:key, user_id:key, assigned_from:timestamp, assigned_until:v=>v===null||timestamp(v), is_active:bool }, 'bus_id user_id', 'conductorManagement'],
};

export function lockManagement(client, request) {
  return client.query('SELECT pg_advisory_xact_lock(745310, hashtext($1))', [request.actor.schoolId]);
}

export function registerManagement({ route, scoped, admin, must, fail, passwordHash }) {
  const bad = message => fail(400,'INVALID_INPUT',message);
  const conflict = message => fail(409,'CONFLICT',message);
  const missing = () => fail(404,'NOT_FOUND','Record not found');
  const row = async (client, sql, values) => (await client.query(sql, values)).rows[0];
  const object = value => value && typeof value==='object' && !Array.isArray(value);
  const validate = (value, fields, required = []) => {
    if (!object(value) || !Object.keys(value).length) throw bad('Expected a nonempty object');
    for (const field of required) if (!Object.hasOwn(value,field)) throw bad(field+' is required');
    return Object.fromEntries(Object.entries(value).map(([field, entry]) => {
      if (field==='phone_number') entry=normalizePhone(entry);
      if (!Object.hasOwn(fields,field) || !fields[field](entry) || typeof entry==='string' && entry.includes('\u0000')) throw bad('Invalid '+field);
      return [field, typeof entry==='string' ? ((fields[field]===key || fields[field]===nullableKey) ? entry.toLowerCase() : entry.trim()) : entry];
    }));
  };
  const readRole = (request, adminOnly) => must(request.actor.role==='school_admin' || !adminOnly && request.actor.role==='fleet_manager');
  const feature = (client, request, group) => {
    const app = request.actor.role==='fleet_manager' ? 'fleetManager' : 'schoolDashboard';
    const name = app==='fleetManager' && group==='studentManagement' ? 'tripManagement' : group;
    return enforceFeatures(client,request,app+'.'+name);
  };
  const get = async (client, table, id, lock = false) => {
    if (!key(id)) throw bad('Invalid id');
    const result = await row(client,`SELECT * FROM ${table} WHERE id=$1${lock?' FOR UPDATE':''}`,[id]);
    if (!result) throw missing();
    return result;
  };
  const activeRef = async (client, table, id, active=true) => {
    const result = await row(client,`SELECT * FROM ${table} WHERE id=$1`,[id]);
    if (!result || active && !result.is_active) throw bad('Invalid or inactive relationship');
    return result;
  };
  const audit = (client, request, action, type, id, before, after) => client.query(
    'INSERT INTO audit_logs(school_id,performed_by_user_id,action,entity_type,entity_id,old_values,new_values) VALUES($1,$2,$3,$4,$5,$6,$7)',
    [request.actor.schoolId,request.actor.userId,action,type,id,before,after]);
  const noOngoing = async (client, predicate, values) => {
    if (await row(client,`SELECT id FROM trip_sessions WHERE status='ongoing' AND (${predicate}) LIMIT 1`,values)) {
      throw conflict('Change conflicts with an ongoing trip');
    }
  };
  async function check(client, table, value, previous, patch, request) {
    const enabled = value.is_active !== false;
    if (table==='route_stops' && Object.keys(patch).some(k=>k!==duration)) await guardRecordedRoute(client,value.route_id);
    if (table==='routes' && previous && !enabled) await guardRecordedRoute(client,previous.id);
    if (table==='stops' && previous && await row(client,`SELECT 1 FROM route_stops s JOIN route_recordings r
      ON r.route_id=s.route_id WHERE s.stop_id=$1`,[previous.id])) throw conflict('Recorded stops are immutable');
    if (previous && ['bus_staff_assignments','student_trip_assignments','parent_student_links','student_guardian_contacts','route_stops'].includes(table)) {
      for (const [field, entry] of Object.entries(patch)) {
        if (field.endsWith('_id') && previous[field] !== entry &&
            !(table==='student_trip_assignments' && field==='assigned_route_stop_id')) {
          throw bad(field+' is immutable. Create a new relationship.');
        }
      }
    }
    if (table==='students' && previous && !enabled) {
      await noOngoing(client,'id IN (SELECT trip_session_id FROM trip_session_students WHERE student_id=$1)',[previous.id]);
    }
    if (table==='buses' && previous && (!enabled || Object.hasOwn(patch,'capacity'))) {
      await noOngoing(client,'bus_id=$1',[previous.id]);
    }
    if ((table==='routes' || table==='stops') && previous && !enabled) {
      const predicate = table==='routes' ? 'route_id=$1' : 'route_id IN (SELECT route_id FROM route_stops WHERE stop_id=$1 AND is_active)';
      await noOngoing(client,predicate,[previous.id]);
    }
    if (table==='stops' && previous && !enabled &&
        await row(client,'SELECT id FROM route_stops WHERE stop_id=$1 AND is_active',[previous.id])) {
      throw conflict('Archive active route-stop links before deactivating the stop');
    }
    if (table==='stops' && previous && ('latitude' in patch || 'longitude' in patch)) {
      await noOngoing(client,'route_id IN (SELECT route_id FROM route_stops WHERE stop_id=$1 AND is_active)',[previous.id]);
    }
    if (table==='route_stops') {
      await noOngoing(client,'route_id=$1',[value.route_id]);
      await activeRef(client,'routes',value.route_id,enabled);
      await activeRef(client,'stops',value.stop_id,enabled);
      if (!enabled && await row(client,'SELECT id FROM student_trip_assignments WHERE assigned_route_stop_id=$1 AND is_active',[value.id])) {
        throw conflict('Reassign students before removing the route stop');
      }
      if (enabled && await row(client,'SELECT id FROM route_stops WHERE route_id=$1 AND stop_id=$2 AND is_active AND id IS DISTINCT FROM $3',
        [value.route_id,value.stop_id,value.id])) throw conflict('Stop already belongs to the route');
    }
    if (table==='trip_templates') {
      await client.query('SELECT expire_recordings()');
      if (patch.route_id && patch.route_id!==previous?.route_id) throw bad('Routes are created by recording');
      if (previous && ('route_id' in patch && patch.route_id!==previous.route_id ||
          await row(client,'SELECT id FROM route_recordings WHERE trip_template_id=$1 AND ended_at IS NULL',[previous.id])))
        throw conflict('Cannot change a recorded route or edit a recording in progress');
      await activeRef(client,'buses',value.bus_id,enabled);
      if (value.route_id) await activeRef(client,'routes',value.route_id,enabled);
      if (previous) {
        await noOngoing(client,'trip_template_id=$1',[previous.id]);
        if (['bus_id','route_id','trip_type'].some(field=>field in patch && value[field]!==previous[field]) &&
            await row(client,'SELECT id FROM trip_sessions WHERE trip_template_id=$1 LIMIT 1',[previous.id])) {
          throw conflict('Archive this template and create a replacement to preserve trip history');
        }
      }
      if (enabled && value.conductor_user_id && !await row(client,`SELECT id FROM bus_staff_assignments
          WHERE user_id=$1 AND bus_id=$2 AND is_active AND assigned_from<=now() AND (assigned_until IS NULL OR assigned_until>now())`,
          [value.conductor_user_id,value.bus_id])) await assignConductor(client,request,value.bus_id,value.conductor_user_id);
      if (enabled && value.conductor_user_id && !await row(client,`SELECT a.id FROM bus_staff_assignments a
        JOIN school_memberships m ON m.user_id=a.user_id AND m.school_id=a.school_id AND m.role='conductor' AND m.is_active
        JOIN users u ON u.id=a.user_id AND u.is_active
        WHERE a.user_id=$1 AND a.bus_id=$2 AND a.is_active AND (a.assigned_until IS NULL OR a.assigned_until>now())`,
        [value.conductor_user_id,value.bus_id])) throw bad('Conductor must be assigned to the template bus');
      if (enabled && !value.scheduled_departure_time && await row(client,`SELECT id FROM trip_templates
        WHERE bus_id=$1 AND lower(trip_name)=lower($2) AND trip_type=$3 AND conductor_user_id IS NOT DISTINCT FROM $4::uuid
        AND scheduled_departure_time IS NULL AND is_active AND id IS DISTINCT FROM $5`,
        [value.bus_id,value.trip_name,value.trip_type,value.conductor_user_id??null,value.id])) {
        throw conflict('An unscheduled trip with this name already exists for this bus, type and conductor');
      }
      if (enabled && value.scheduled_departure_time && await row(client,`SELECT id FROM trip_templates
        WHERE (bus_id=$1 OR conductor_user_id=$5) AND scheduled_departure_time=$2 AND operating_days && $3::smallint[]
        AND is_active AND id IS DISTINCT FROM $4`,[value.bus_id,value.scheduled_departure_time,value.operating_days??[1,2,3,4,5],value.id,value.conductor_user_id])) {
        throw conflict('Bus or conductor already has a departure at that time on an operating day');
      }
    }
    if (table==='student_trip_assignments') {
      await activeRef(client,'students',value.student_id,enabled);
      const template = await activeRef(client,'recorded_templates',value.trip_template_id,enabled);
      if (enabled && !template.route_recorded) throw bad('Record this trip before assigning stops');
      const stop = await activeRef(client,'route_stops',value.assigned_route_stop_id,enabled);
      await activeRef(client,'stops',stop.stop_id,enabled);
      if (value.route_id!==template.route_id || value.route_id!==stop.route_id) throw bad('Stop must belong to the template route');
    }
    if (table==='parent_student_links' || table==='student_guardian_contacts') {
      await activeRef(client,'students',value.student_id,enabled && value.is_authorized!==false);
    }
    if (table==='parent_student_links') {
      if (!await row(client,`SELECT m.id FROM school_memberships m JOIN users u ON u.id=m.user_id
        WHERE m.user_id=$1 AND m.role='parent' AND (NOT $2::boolean OR m.is_active AND u.is_active)`,[value.parent_user_id,enabled])) {
        throw bad('Invalid parent membership');
      }
      if ((value.verification_status==='verified') !== (value.verified_at!=null)) throw bad('Verification requires a matching verified_at value');
    }
    if (table==='bus_staff_assignments') {
      await activeRef(client,'buses',value.bus_id,enabled);
      if (!await row(client,`SELECT m.id FROM school_memberships m JOIN users u ON u.id=m.user_id
        WHERE m.user_id=$1 AND m.role='conductor' AND (NOT $2::boolean OR m.is_active AND u.is_active)`,[value.user_id,enabled])) throw bad('Invalid conductor membership');
      if (previous && 'assigned_from' in patch && Date.parse(previous.assigned_from)<=Date.now() &&
          Date.parse(patch.assigned_from)!==Date.parse(previous.assigned_from)) throw conflict('A started assignment retains its original start');
      if (value.assigned_until && value.assigned_from && Date.parse(value.assigned_until)<=Date.parse(value.assigned_from)) throw bad('Assignment end must follow its start');
      // Only the admin may extend the original unarchived assignment, including after expiry. All overlap checks remain.
      const extension=previous?.is_active && previous.assigned_until && Object.keys(patch).length===1 &&
        'assigned_until' in patch && (patch.assigned_until===null ||
          Date.parse(patch.assigned_until)>Math.max(Date.now(),+previous.assigned_until));
      if (extension) {
        await noOngoing(client,`bus_id=$1 AND NOT EXISTS (
            SELECT 1 FROM bus_staff_assignments a WHERE a.id=$2
            AND a.user_id=trip_sessions.started_by_user_id AND a.assigned_from<=trip_sessions.started_at
            AND a.assigned_until>trip_sessions.started_at)`,[value.bus_id,previous.id]);
      } else if (previous || enabled) await noOngoing(client,'bus_id=$1',[value.bus_id]);
      if (enabled && await row(client,`SELECT id FROM bus_staff_assignments WHERE is_active
        AND user_id=$1 AND id IS DISTINCT FROM $2 AND bus_id=$5
        AND coalesce(assigned_until,'infinity') > coalesce($3::timestamptz,now())
        AND assigned_from < coalesce($4::timestamptz,'infinity')`,[value.user_id,value.id,value.assigned_from,value.assigned_until,value.bus_id])) {
        throw conflict('Conductor already assigned during this interval');
      }
    }
  }
  const bind = (fields, offset=1) => fields.map((_, i)=>'$'+(i+offset));
  const insert = (client, request, table, patch) => {
    const fields = Object.keys(patch);
    return row(client,`INSERT INTO ${table}(school_id,${fields.join(',')}) VALUES($1,${bind(fields,2)}) RETURNING *`,
      [request.actor.schoolId,...Object.values(patch)]);
  };
  const write = (client, table, id, patch) => {
    const fields = Object.keys(patch);
    return row(client,`UPDATE ${table} SET ${fields.map((field,i)=>field+'=$'+(i+2)).join(',')} WHERE id=$1 RETURNING *`,
      [id,...Object.values(patch)]);
  };

  async function validateCapacity(client,table,value) {
    const filters={
      buses:'t.bus_id=$1', trip_templates:'t.id=$1', student_trip_assignments:'t.id=$1',
      students:'EXISTS (SELECT 1 FROM student_trip_assignments x WHERE x.trip_template_id=t.id AND x.student_id=$1 AND x.is_active)'
    };
    if (!filters[table] || value.is_active===false) return;
    const id=table==='student_trip_assignments'?value.trip_template_id:value.id;
    if (await row(client,`SELECT t.id FROM trip_templates t JOIN buses b ON b.id=t.bus_id
      JOIN student_trip_assignments a ON a.trip_template_id=t.id AND a.is_active
      JOIN students s ON s.id=a.student_id AND s.is_active
      WHERE t.is_active AND ${filters[table]} GROUP BY t.id,b.capacity HAVING count(*)>b.capacity LIMIT 1`,[id]))
      throw conflict('Active student assignments exceed bus capacity');
  }

  async function checkNamedTemplates(client,assignment) {
    if (!assignment) return;
    if (await row(client,`SELECT t.id FROM trip_templates t WHERE t.is_active AND t.bus_id=$1
      AND t.conductor_user_id=$2 AND NOT EXISTS (SELECT 1 FROM bus_staff_assignments a
        WHERE a.bus_id=t.bus_id AND a.user_id=t.conductor_user_id AND a.is_active
        AND (a.assigned_until IS NULL OR a.assigned_until>now())) LIMIT 1`,[assignment.bus_id,assignment.user_id]))
      throw conflict('Change or clear the named conductor on active templates before removing this assignment');
  }

  const routeOrder=async (client,id)=>(await client.query(
    'SELECT * FROM route_stops WHERE route_id=$1 AND is_active ORDER BY stop_sequence FOR UPDATE',[id])).rows;
  async function invalidateSegments(client,request,routeId,before,explicitId) {
    const old=new Map(before.map((stop,i)=>[stop.id,before[i-1]?.id]));
    const current=await routeOrder(client,routeId);
    for (const [i,stop] of current.entries()) {
      if (stop.id===explicitId || !stop[duration] || old.has(stop.id) && old.get(stop.id)===current[i-1]?.id) continue;
      const after=await write(client,'route_stops',stop.id,{[duration]:0});
      await audit(client,request,'update','route_stops',stop.id,stop,after);
      current[i]=after;
    }
    return current;
  }

  for (const [path,[table,fields,required,group,adminOnly]] of Object.entries(models)) {
    route('get','/'+path,request=>{
      readRole(request,adminOnly);
      return scoped(request,async client=>{
        await feature(client,request,group);
        const search = { students:['admission_number','full_name'], buses:['school_bus_number','registration_number'], routes:['route_name'], stops:['stop_name'], trip_templates:['trip_name'] }[table];
        const filters = Object.entries(fields).filter(([name,validator])=>(validator===key || validator===nullableKey) || ['class_name','section','trip_type'].includes(name));
        const query = request.query;
        const limit = query.limit ?? '200';
        const offset = query.offset ?? '0';
        if (typeof limit!=='string' || !/^\d{1,3}$/.test(limit) || +limit<1 || +limit>200 ||
            typeof offset!=='string' || !/^\d{1,7}$/.test(offset)) throw bad('Invalid pagination');
        const values = [];
        const predicates = [];
        for (const [name,value] of Object.entries(query)) {
          if (name==='limit' || name==='offset') continue;
          if (name==='q' && search && str(value)) {
            values.push(value.trim());
            predicates.push('('+search.map(column=>`strpos(lower(${column}),lower($${values.length}))>0`).join(' OR ')+')');
          } else if ((fields[name]===bool && ['true','false'].includes(value)) || filters.some(([field,valid])=>field===name&&valid(value))) {
            values.push(value);
            predicates.push(name+'=$'+values.length);
          } else throw bad('Invalid query parameter '+name);
        }
        const order = table==='route_stops' ? 'route_id,stop_sequence,id' : 'created_at DESC,id';
        return (await client.query(`SELECT * FROM ${table==='trip_templates'?'recorded_templates':table} ${predicates.length?'WHERE '+predicates.join(' AND '):''}
          ORDER BY ${order} LIMIT $${values.length+1} OFFSET $${values.length+2}`,[...values,+limit,+offset])).rows;
      });
    });
    route('get','/'+path+'/:id',request=>{
      readRole(request,adminOnly);
      return scoped(request,async client=>{
        await feature(client,request,group);
        return get(client,table==='trip_templates'?'recorded_templates':table,request.params.id);
      });
    });
    for (const method of ['post','patch']) route(method,'/'+path+(method==='patch'?'/:id':''),request=>{
      admin(request);
      const patch = validate(request.body,table==='students'?{...fields,trip_assignments:Array.isArray}:fields,method==='post'?required.split(' '):[]);
      const assignments=patch.trip_assignments;
      delete patch.trip_assignments;
      return scoped(request,async client=>{
        await lockManagement(client,request);
        await feature(client,request,group);
        const before = method==='patch' ? await get(client,table,request.params.id,true) : null;
        if (table==='student_guardian_contacts' && before && 'is_authorized' in patch) {
          if (patch.is_authorized && (!(patch.guardian_name??before.guardian_name) || !(patch.phone_number??before.phone_number))) throw bad('Complete the guardian contact before authorization');
          patch.is_import_draft=false;
        }
        if (table==='parent_student_links' && 'verification_status' in patch && !('verified_at' in patch)) {
          patch.verified_at = patch.verification_status==='verified' ? new Date().toISOString() : null;
        }
        await check(client,table,{...before,...patch},before,patch,request);
        const priorOrder=table==='route_stops'?await routeOrder(client,patch.route_id??before.route_id):null;
        let result = before ? Object.keys(patch).length?await write(client,table,before.id,patch):before : await insert(client,request,table,patch);
        if (assignments) await assignStudent(client,request,result,assignments);
        if (priorOrder) {
          const updated=await invalidateSegments(client,request,result.route_id,priorOrder,duration in patch?result.id:null);
          result=updated.find(s=>s.id===result.id)??result;
        }
        if (table==='bus_staff_assignments') await checkNamedTemplates(client,before);
        if (table==='student_trip_assignments' && result.is_active) {
          await client.query('UPDATE students SET pending_bus_id=NULL WHERE id=$1 AND pending_bus_id IS NOT NULL',[result.student_id]);
        }
        if (!before || 'capacity' in patch || 'is_active' in patch || 'bus_id' in patch) await validateCapacity(client,table,result);
        await audit(client,request,before?'update':'create',table,result.id,before,result);
        return result;
      });
    });
  }

  route('post','/staff-assignments/:id/reassign',request=>{
    admin(request);
    const patch = validate(request.body,{bus_id:key,user_id:key},['bus_id','user_id']);
    return scoped(request,async client=>{
      await lockManagement(client,request);
      await feature(client,request,'conductorManagement');
      const before = await get(client,'bus_staff_assignments',request.params.id,true);
      if (!before.is_active || (before.assigned_until && Date.parse(before.assigned_until)<=Date.now())) throw conflict('Assignment has already ended');
      await noOngoing(client,'bus_id=$1',[before.bus_id]);
      const after = await write(client,'bus_staff_assignments',before.id,{is_active:false});
      await check(client,'bus_staff_assignments',patch,null,patch);
      const replacement = await insert(client,request,'bus_staff_assignments',patch);
      await checkNamedTemplates(client,before);
      await audit(client,request,'update','bus_staff_assignments',before.id,before,after);
      await audit(client,request,'create','bus_staff_assignments',replacement.id,null,replacement);
      return replacement;
    });
  });

  route('get','/school/dashboard-config',request=>{
    admin(request);
    return scoped(request,async client=>{
      const policy=(await row(client,'SELECT management_features FROM schools WHERE id=$1',[request.actor.schoolId])).management_features;
      return {overrides:policy.overrides??{},destinations:policy.destinations??{}};
    });
  });
  route('put','/routes/:id/school-destination',request=>{
    admin(request);
    const {route_stop_id} = validate(request.body,{route_stop_id:nullableKey},['route_stop_id']);
    return scoped(request,async client=>{
      await lockManagement(client,request);
      await feature(client,request,'tripManagement');
      const target=await get(client,'routes',request.params.id,true);
      if (route_stop_id) {
        const stop=await get(client,'route_stops',route_stop_id);
        if (!target.is_active || !stop.is_active || stop.route_id!==target.id) throw bad('Expected active stop on this route');
      }
      const policy=(await row(client,'SELECT management_features FROM schools WHERE id=$1 FOR UPDATE',[request.actor.schoolId])).management_features;
      policy.destinations??={};
      const before={route_stop_id:policy.destinations[target.id]??null};
      policy.destinations[target.id]=route_stop_id;
      await client.query('UPDATE schools SET management_features=$2 WHERE id=$1',[request.actor.schoolId,policy]);
      await audit(client,request,'update','route_destination',target.id,before,{route_stop_id});
      return {route_stop_id};
    });
  });

  async function guardRecordedRoute(client,routeId) {
    if (await row(client,'SELECT 1 FROM route_recordings WHERE route_id=$1',[routeId])) throw conflict('Recorded stops are immutable');
  }
  route('put','/routes/:id/stop-order',request=>{
    admin(request);
    const { stop_ids: input } = request.body ?? {};
    const ids = Array.isArray(input) ? input.map(value=>key(value)?value.toLowerCase():value) : input;
    if (!Array.isArray(ids) || Object.keys(request.body).length!==1 || ids.length>200 || ids.some(value=>!key(value)) || new Set(ids).size!==ids.length) throw bad('Expected up to 200 unique route-stop IDs');
    return scoped(request,async client=>{
      await lockManagement(client,request);
      await feature(client,request,'tripManagement');
      const target = await get(client,'routes',request.params.id);
      await guardRecordedRoute(client,target.id);
      const rows=await routeOrder(client,target.id);
      // Freeze legacy ongoing inputs before changing any incoming segment.
      await client.query(`UPDATE trip_stop_progress p SET segment_seconds=r.average_travel_seconds_from_previous_stop
        FROM route_stops r,trip_sessions t WHERE p.route_id=$1 AND p.route_stop_id=r.id AND p.trip_session_id=t.id
        AND t.status='ongoing' AND p.segment_seconds IS NULL`,[target.id]);
      const byId = new Map(rows.map(stop=>[stop.id,stop]));
      if (ids.length!==byId.size || ids.some(id=>!byId.has(id))) throw bad('List every active route stop exactly once');
      // Keep archived rows addressable and move active rows temporarily out of the final range.
      const maximum = Math.max(ids.length,rows.at(-1)?.stop_sequence??0);
      if (maximum+rows.length>2147483647) throw conflict('Route sequence cannot be reordered');
      await client.query(`WITH ordered AS (SELECT id,row_number() OVER(ORDER BY stop_sequence) AS position FROM route_stops WHERE route_id=$1 AND is_active)
        UPDATE route_stops r SET stop_sequence=$2+ordered.position FROM ordered WHERE r.id=ordered.id`,[target.id,maximum]);
      await client.query(`UPDATE route_stops r SET stop_sequence=ordered.position
        FROM unnest($1::uuid[]) WITH ORDINALITY ordered(id,position) WHERE r.id=ordered.id`,[ids]);
      await audit(client,request,'reorder','routes',target.id,{stop_ids:[...byId.keys()]},{stop_ids:ids});
      return invalidateSegments(client,request,target.id,rows);
    });
  });

  const profile = 'm.user_id AS id,u.full_name,u.email,u.phone_number,m.role,m.display_code,(m.is_active AND u.is_active) AS is_active';
  const directory = 'FROM school_memberships m JOIN users u ON u.id=m.user_id';
  route('get','/staff',request=>{
    readRole(request,false);
    const role = request.query.role ?? 'conductor';
    if (!['conductor','fleet_manager','parent'].includes(role)) throw bad('Invalid role');
    if (role==='parent') admin(request);
    const limit = request.query.limit ?? '200';
    const offset = request.query.offset ?? '0';
    if (typeof limit!=='string'||!/^\d{1,3}$/.test(limit)||+limit<1||+limit>200||
        typeof offset!=='string'||!/^\d{1,7}$/.test(offset)||Object.keys(request.query).some(key=>!['role','limit','offset'].includes(key))) throw bad('Invalid directory query');
    return scoped(request,async client=>{
      await feature(client,request,role==='parent'?'studentManagement':'conductorManagement');
      return (await client.query(`SELECT ${profile} ${directory} WHERE m.role=$1 ORDER BY u.full_name,m.user_id LIMIT $2 OFFSET $3`,[role,+limit,+offset])).rows;
    });
  });
  const validPassword = value=>typeof value==='string' && value.trim()===value && !value.includes('\u0000') && value.length>=4 && value.length<=12;
  const studentFormula = student => {
    const letters = [...(student.full_name?.match(/\p{L}/gu) ?? [])].slice(0,4);
    return letters.length===4 && student.admission_number ? letters.join('').toUpperCase()+student.admission_number : null;
  };
  for(const [resource,role] of [['conductors','conductor'],['fleet-managers','fleet_manager']]){
    const invalidate=(client,user)=>client.query(`UPDATE otp_challenges SET consumed_at=clock_timestamp()
      WHERE purpose='fleet_login' AND consumed_at IS NULL AND membership_id IN
      (SELECT id FROM school_memberships WHERE user_id=$1 AND role='fleet_manager')`,[user]);
    const fleet=role==='fleet_manager';
    const profileById = async (client, id) => {
      if (!key(id)) throw bad('Invalid staff id');
      const result = await row(client,`SELECT ${profile} ${directory} WHERE m.user_id=$1 AND m.role=$2`,[id,role]);
      if (!result) throw missing();
      return result;
    };
    if(!fleet)route('get','/'+resource+'/:id',request=>{
      readRole(request,false);
      return scoped(request,async client=>{
        await feature(client,request,'conductorManagement');
        return profileById(client,request.params.id);
      });
    });
  
    const identity = (client,id,name,hasPhone,phone,credential,revoke) => client.query(
      'SELECT manage_staff_identity($1,$2,$3,$4,$5,$6,$7)',[role,id,name,phone,hasPhone,credential,revoke]);
    route('patch','/'+resource+'/:id',request=>{
      admin(request);
      const patch = validate(request.body,{full_name:str,phone_number:v=>(!fleet && v===null)||phone(v),is_active:bool,
        ...(!fleet && {trip_template_ids:Array.isArray})});
      return scoped(request,async client=>{
        await lockManagement(client,request);
        await feature(client,request,'conductorManagement');
        const before = await profileById(client,request.params.id);
        if (patch.trip_template_ids) await assignTrips(client,request,before.id,patch.trip_template_ids);
        if (!fleet && patch.is_active===false && await row(client,
          'SELECT id FROM trip_templates WHERE conductor_user_id=$1 AND is_active LIMIT 1',[before.id]))
          throw conflict('Change or clear the named conductor before deactivation');
        if (!fleet && patch.is_active===false) await noOngoing(client,`started_by_user_id=$1 OR bus_id IN (
          SELECT bus_id FROM bus_staff_assignments WHERE user_id=$1 AND is_active
          AND assigned_from<=now() AND (assigned_until IS NULL OR assigned_until>now()))`,[before.id]);
        await identity(client,before.id,patch.full_name,'phone_number' in patch,patch.phone_number,null,patch.is_active===false || fleet && 'phone_number' in patch);
        if(fleet && 'phone_number' in patch)await client.query(
          "UPDATE school_memberships SET confirmed_fleet_phone=$2 WHERE user_id=$1 AND role='fleet_manager'",[before.id,patch.phone_number]);
        if ('is_active' in patch) await client.query("UPDATE school_memberships SET is_active=$2 WHERE role=$3 AND user_id=$1",[before.id,patch.is_active,role]);
        if(fleet && (patch.is_active===false || 'phone_number' in patch)) await invalidate(client,before.id);
        const after = await profileById(client,before.id);
        await audit(client,request,'update',resource,before.id,before,after);
        return after;
      });
    });

    route('post','/'+resource+'/:id/reset-credential',request=>{
      admin(request);
      const { password } = validate(request.body,{password:validPassword},['password']);
      const credential = passwordHash(password);
      return scoped(request,async client=>{
        await lockManagement(client,request);
        await feature(client,request,'conductorManagement');
        const { id } = await profileById(client,request.params.id);
        await identity(client,id,null,false,null,credential,true);
        if (fleet) await client.query("UPDATE school_memberships SET fleet_password_enabled=true WHERE user_id=$1 AND role='fleet_manager'",[id]);
        await audit(client,request,'reset_credential',resource,id,null,null);
        return {ok:true};
      });
    });
  }

  const schoolFields = {school_name:str,address:optionalText,latitude:v=>v===null||coord(90)(v),
    longitude:v=>v===null||coord(180)(v),timezone:v=>{
      if (!str(v)) return false;
      try { Intl.DateTimeFormat('en',{timeZone:v}); return true; } catch { return false; }
    }};
  const school = (client,request)=>row(client,'SELECT id,display_code,school_code,school_name,address,latitude,longitude,timezone FROM schools WHERE id=$1',[request.actor.schoolId]);
  route('get','/school/settings',request=>{
    admin(request);
    return scoped(request,async client=>{
      await feature(client,request,'administrativeSettings');
      return school(client,request);
    });
  });
  route('patch','/school/settings',request=>{
    admin(request);
    const patch = validate(request.body,schoolFields);
    return scoped(request,async client=>{
      await lockManagement(client,request);
      await feature(client,request,'administrativeSettings');
      const before = await school(client,request);
      const fields = Object.keys(patch);
      await client.query(`UPDATE schools SET ${fields.map((field,i)=>field+'=$'+(i+2)).join(',')} WHERE id=$1`,[before.id,...Object.values(patch)]);
      const after = await school(client,request);
      await audit(client,request,'update','schools',before.id,before,after);
      return after;
    });
  });
  registerPolicies({route,scoped,admin,fail,lockManagement,audit});
  const featureState = async (client,request)=>{
    const current = await row(client,'SELECT management_features FROM schools WHERE id=$1',[request.actor.schoolId]);
    return Object.fromEntries([...allowedFeatures].map(name=>[name,current.management_features[name]!==false]));
  };
  route('get','/school/features',request=>{
    admin(request);
    return scoped(request,client=>featureState(client,request));
  });
  route('patch','/school/features',request=>{
    admin(request);
    const patch = validate(request.body,Object.fromEntries([...allowedFeatures].map(name=>[name,bool])));
    return scoped(request,async client=>{
      await lockManagement(client,request);
      const before = await featureState(client,request);
      await client.query('UPDATE schools SET management_features=management_features || $2::jsonb WHERE id=$1',[request.actor.schoolId,patch]);
      const after = {...before,...patch};
      await audit(client,request,'update','school_features',request.actor.schoolId,before,after);
      return after;
    });
  });

  const exportQueries = {
    students:'SELECT * FROM students ORDER BY admission_number,id',
    buses:'SELECT * FROM buses ORDER BY school_bus_number,id',
    conductors:`SELECT ${profile} ${directory} WHERE m.role='conductor' ORDER BY u.full_name,m.user_id`,
    fleetManagers:`SELECT m.user_id AS id,m.display_code,u.full_name,u.phone_number,(m.is_active AND u.is_active) AS is_active
      ${directory} WHERE m.role='fleet_manager' ORDER BY u.full_name,m.user_id`,
    attendance:`SELECT a.*,t.bus_id,t.started_at,s.full_name,s.admission_number,s.class_name,s.section,
      coalesce(t.resource_snapshot->>'school_bus_number',b.school_bus_number) AS school_bus_number
      FROM attendance a JOIN trip_sessions t ON t.id=a.trip_session_id
      JOIN buses b ON b.id=t.bus_id AND b.school_id=t.school_id
      JOIN students s ON s.id=a.student_id
      WHERE ($3::timestamptz IS NULL OR t.started_at >= $3) AND ($4::timestamptz IS NULL OR t.started_at < $4)
      ORDER BY t.started_at,a.id`,
    trips:`SELECT * FROM trip_sessions WHERE ($3::timestamptz IS NULL OR started_at >= $3)
      AND ($4::timestamptz IS NULL OR started_at < $4) ORDER BY started_at,id`,
  };
  route('get','/school/export/:resource',request=>{
    admin(request);
    const resource = request.params.resource;
    if (!Object.hasOwn(exportQueries,resource)) throw missing();
    const {limit='200',offset='0',from,to,...extra} = request.query;
    const historical = resource==='trips'||resource==='attendance';
    if (typeof limit!=='string'||!/^\d{1,3}$/.test(limit)||+limit<1||+limit>200||
        typeof offset!=='string'||!/^\d{1,7}$/.test(offset)||Object.keys(extra).length||
        [from,to].some(value=>value!==undefined&&(!historical||!timestamp(value))) ||
        (from&&to&&Date.parse(from)>=Date.parse(to))) throw bad('Invalid export query');
    return scoped(request,async client=>{
      await feature(client,request,'excelImportExport');
      await feature(client,request,'reports');
      if (resource==='attendance') await enforceFeatures(client,request,'schoolDashboard.attendanceMonitoring','attendance.attendanceHistory');
      const managementGroup = {students:'studentManagement',buses:'busManagement',conductors:'conductorManagement',fleetManagers:'conductorManagement',trips:'tripManagement'}[resource];
      if (managementGroup) await feature(client,request,managementGroup);
      const values = historical ? [+limit,+offset,from,to] : [+limit,+offset];
      return (await client.query(exportQueries[resource]+' LIMIT $1 OFFSET $2',values)).rows;
    });
  });

  async function studentPassword(client,request,student,password) {
    if (!student.is_active || !student.admission_number || !student.full_name || !student.class_name)
      throw bad('Complete and activate the student before setting a password');
    const school=request.actor.schoolId;
    const links=await client.query(`SELECT l.parent_user_id,l.is_active,l.verification_status,u.is_active AS enabled,
      m.is_active AS member FROM parent_student_links l JOIN users u ON u.id=l.parent_user_id
      JOIN school_memberships m ON m.user_id=u.id AND m.role='parent' WHERE l.student_id=$1`,[student.id]);
    let parent;
    if (links.rowCount) {
      const link=links.rows[0];
      if (links.rowCount!==1 || !link.is_active || link.verification_status!=='verified' || !link.enabled || !link.member)
        throw conflict('Resolve guardian access before setting a password');
      parent=link.parent_user_id;
    } else {
      const contacts=await client.query(`SELECT guardian_name,relationship FROM student_guardian_contacts
        WHERE student_id=$1 AND is_authorized AND NOT is_import_draft`,[student.id]);
      if (contacts.rowCount!==1) throw conflict('Exactly one authorized guardian is required');
      const contact=contacts.rows[0];
      parent=(await row(client,'INSERT INTO users(full_name) VALUES($1) RETURNING id',[contact.guardian_name])).id;
      await client.query("INSERT INTO school_memberships(school_id,user_id,role) VALUES($1,$2,'parent')",[school,parent]);
      await client.query(`INSERT INTO parent_student_links(school_id,parent_user_id,student_id,relationship,verification_status,verified_at)
        VALUES($1,$2,$3,$4,'verified',now())`,[school,parent,student.id,contact.relationship]);
    }
    const saved=await client.query(`INSERT INTO student_credentials(school_id,student_id,parent_user_id,password_hash)
      VALUES($1,$2,$3,$4) ON CONFLICT(student_id) DO UPDATE SET password_hash=excluded.password_hash
      WHERE student_credentials.parent_user_id=excluded.parent_user_id`,[school,student.id,parent,passwordHash(password)]);
    if (!saved.rowCount) throw conflict('Guardian identity changed');
    // Session RLS uses the session owner even during an administrator reset.
    await client.query("SELECT set_config('app.user_id',$1,true)",[parent]);
    await client.query('UPDATE auth_sessions SET revoked_at=now() WHERE school_id=$1 AND user_id=$2 AND revoked_at IS NULL',[school,parent]);
    await client.query("SELECT set_config('app.user_id',$1,true)",[request.actor.userId]);
    await audit(client,request,'reset_credential','students',student.id,null,null);
  }

  route('post','/students/:id/reset-credential',request=>{
    admin(request);
    const {password}=validate(request.body,{password:validPassword},['password']);
    return scoped(request,async client=>{
      await lockManagement(client,request);
      await feature(client,request,'studentManagement');
      await studentPassword(client,request,await get(client,'students',request.params.id,true),password);
      return {ok:true};
    });
  });

  route('post','/students/password-formula-reset',request=>{
    admin(request);
    const {preview,confirm,expected_count,preview_digest}=request.body??{};
    if (preview!==true && (confirm!==true || !Number.isSafeInteger(expected_count) || expected_count<0 ||
        typeof preview_digest!=='string' || !/^[a-f0-9]{64}$/.test(preview_digest)) ||
        Object.keys(request.body??{}).some(field=>!['preview','confirm','expected_count','preview_digest'].includes(field))) throw bad('Preview or confirm the reset with expected_count and preview_digest');
    return scoped(request,async client=>{
      await lockManagement(client,request);
      await feature(client,request,'studentManagement');
      if (await row(client,"SELECT id FROM audit_logs WHERE action='password_formula_reset' AND entity_type='schools' AND entity_id=$1 LIMIT 1",[request.actor.schoolId]))
        throw conflict('School password formula reset was already completed');
      const students=(await client.query('SELECT * FROM students ORDER BY id FOR UPDATE')).rows;
      const eligible=[],skipped=[];
      for (const student of students) {
        let reason=null;
        if (!studentFormula(student) || !student.is_active || !student.class_name) reason='Missing or incomplete student details';
        else {
          const links=await client.query(`SELECT l.is_active,l.verification_status,u.is_active AS enabled,m.is_active AS member
            FROM parent_student_links l JOIN users u ON u.id=l.parent_user_id
            JOIN school_memberships m ON m.user_id=u.id AND m.role='parent' WHERE l.student_id=$1`,[student.id]);
          if (links.rowCount) {
            const link=links.rows[0];
            if (links.rowCount!==1 || !link.is_active || link.verification_status!=='verified' || !link.enabled || !link.member)
              reason='Guardian access needs review';
          } else {
            const contacts=await client.query(`SELECT id FROM student_guardian_contacts WHERE student_id=$1
              AND is_authorized AND NOT is_import_draft`,[student.id]);
            if (contacts.rowCount!==1) reason='Exactly one authorized guardian is required';
          }
        }
        if (reason) skipped.push({id:student.id,reason}); else eligible.push(student);
      }
      const digest=createHash('sha256').update(JSON.stringify(eligible.map(student=>
        [student.id,student.full_name,student.admission_number,studentFormula(student)]))).digest('hex');
      if (preview) return {affected:eligible.length,skipped,preview_digest:digest};
      if (expected_count!==eligible.length || preview_digest!==digest) throw conflict('Student details changed; preview again');
      for (const student of eligible) await studentPassword(client,request,student,studentFormula(student));
      await audit(client,request,'password_formula_reset','schools',request.actor.schoolId,null,{updated:eligible.length});
      return {updated:eligible.length,skipped};
    });
  });

  route('post','/students/create-with-credential',request=>{
    admin(request);
    const {guardian,trip_assignments=[],password,auto_generate_password=false,...fields}=request.body??{};
    if (!object(guardian) || auto_generate_password && password!==undefined ||
        !auto_generate_password && !validPassword(password)) throw bad('Provide a valid password or choose automatic generation');
    const student=validate(fields,models.students[1],['admission_number','full_name','class_name']);
    const contact=validate(guardian,{guardian_name:str,phone_number:phone,relationship:str},['guardian_name','phone_number','relationship']);
    const credential=auto_generate_password ? studentFormula(student) : password;
    if (!credential) throw bad('Name needs four letters and an admission number');
    return scoped(request,async client=>{
      await lockManagement(client,request);
      await feature(client,request,'studentManagement');
      const assignments=await studentTrips(client,trip_assignments);
      await check(client,'students',student,null,student,request);
      const created=await insert(client,request,'students',student);
      await insert(client,request,'student_guardian_contacts',{student_id:created.id,...contact,is_authorized:true});
      if (assignments.length) await assignStudent(client,request,created,trip_assignments);
      await studentPassword(client,request,created,credential);
      await validateCapacity(client,'students',created);
      await audit(client,request,'create','students',created.id,null,created);
      return created;
    });
  });

  route('post','/students/bulk',request=>{
    admin(request);
    const {ids,changes,delete:remove}=request.body??{};
    if (!Array.isArray(ids) || !ids.length || ids.length>5000 || ids.some(id=>!key(id)) || new Set(ids).size!==ids.length ||
        (remove===true)===Boolean(changes) || Object.keys(request.body??{}).some(field=>!['ids','changes','delete'].includes(field)))
      throw bad('Provide student IDs and one bulk action');
    const patch=changes ? validate(changes,{class_name:str,section:optionalText,password:validPassword}) : null;
    return scoped(request,async client=>{
      await lockManagement(client,request);
      await feature(client,request,'studentManagement');
      for (const id of ids) {
        const before=await get(client,'students',id,true);
        if (remove) {
          await check(client,'students',{...before,is_active:false},before,{is_active:false},request);
          const after=await write(client,'students',id,{is_active:false});
          await audit(client,request,'archive','students',id,before,after);
        } else {
          const {password,...fields}=patch;
          if (Object.keys(fields).length) {
            await check(client,'students',{...before,...fields},before,fields,request);
            const after=await write(client,'students',id,fields);
            await audit(client,request,'update','students',id,before,after);
          }
          if (password) await studentPassword(client,request,before,password);
        }
      }
      return {updated:ids.length,failed:[]};
    });
  });

  route('post','/student-import', (request,response)=>{
    admin(request);
    const {rows, preview=false}=request.body??{};
    if (!Array.isArray(rows)||!rows.length||rows.length>100||!bool(preview)||Object.keys(request.body).some(field=>!['rows','preview'].includes(field))) {
      throw bad('Expected 1–100 rows and optional preview boolean');
    }
    return scoped(request,async client=>{
      await lockManagement(client,request);
      await feature(client,request,'studentManagement');
      await feature(client,request,'excelImportExport');
      const parsed = [], errors = [], seen = new Set(), seats = new Map();
      const blank=value=>value==null || (typeof value==='string' && !value.trim()) ? null : value;
      const nullable=check=>value=>value===null || check(value);
      for (const [index,input] of rows.entries()) {
        try {
          if (!object(input)) throw bad('Invalid student row');
          const { guardian, assignment, trip_assignments, pending_bus_id, password, ...fields } = input;
          if (trip_assignments!==undefined && (assignment || pending_bus_id)) throw bad('Conflicting trip assignments');
          const student = validate(Object.fromEntries(Object.entries({
            admission_number:null,full_name:null,class_name:null,section:null,...fields
          }).map(([k,v])=>[k,blank(v)])),{
            admission_number:nullable(str),full_name:nullable(str),class_name:nullable(str),section:optionalText,is_active:bool
          });
          if (student.admission_number && (seen.has(student.admission_number) || await row(client,'SELECT id FROM students WHERE admission_number=$1',[student.admission_number]))) {
            throw bad('Duplicate admission_number');
          }
          seen.add(student.admission_number);
          if (blank(pending_bus_id)!==null) {
            if (!key(pending_bus_id) || assignment || student.is_active===false) throw bad('Invalid pending bus');
            student.pending_bus_id=(await activeRef(client,'buses',pending_bus_id)).id;
          }
          let contact=null;
          if (guardian!=null) {
            if (!object(guardian)) throw bad('Invalid guardian');
            contact=validate({...guardian,guardian_name:blank(guardian.guardian_name),phone_number:blank(guardian.phone_number),
              relationship:blank(guardian.relationship)??'Guardian'},
              {guardian_name:nullable(str),phone_number:nullable(phone),relationship:str});
            if (!contact.guardian_name && !contact.phone_number) contact=null;
            else if (!contact.guardian_name || !contact.phone_number) Object.assign(contact,{is_import_draft:true,is_authorized:false});
          }
          if (!student.admission_number && !student.full_name && !student.class_name && !student.section && !contact && !student.pending_bus_id) throw bad('Empty student row');
          const transports = trip_assignments!==undefined ? await studentTrips(client,trip_assignments) : assignment===undefined ? [] : [validate(assignment,
            {trip_template_id:key,route_id:key,assigned_route_stop_id:key},['trip_template_id','route_id','assigned_route_stop_id'])];
          if (contact && student.is_active===false) throw bad('An inactive student cannot have an authorized guardian');
          for (const transport of transports) {
            if (student.is_active===false) throw bad('An inactive student cannot have an active assignment');
            const template = await activeRef(client,'recorded_templates',transport.trip_template_id);
            if (!template.route_recorded) throw bad('Record this trip before assigning stops');
            const stop = await activeRef(client,'route_stops',transport.assigned_route_stop_id);
            await activeRef(client,'stops',stop.stop_id);
            if (template.route_id!==transport.route_id || stop.route_id!==transport.route_id) throw bad('Stop must belong to the template route');
            if (!seats.has(template.id)) {
              const available=await row(client,`SELECT b.capacity-(SELECT count(*) FROM student_trip_assignments a
                JOIN students s ON s.id=a.student_id AND s.is_active WHERE a.trip_template_id=$1 AND a.is_active) AS remaining
                FROM buses b WHERE b.id=$2`,[template.id,template.bus_id]);
              seats.set(template.id,Number(available.remaining));
            }
            if (seats.get(template.id)<1) throw bad('Active student assignments exceed bus capacity');
            seats.set(template.id,seats.get(template.id)-1);
          }
          const complete=student.admission_number && student.full_name && student.class_name && contact && !contact.is_import_draft && student.is_active!==false;
          const initialPassword = password==null || password==='' ? (complete ? studentFormula(student) : null) : password;
          if (password!=null && password!=='' && !validPassword(password)) throw bad('Invalid password');
          if ((password==null || password==='') && complete && !initialPassword) throw bad('Name needs four letters for generated password');
          if (initialPassword) {
            if (!student.admission_number || !student.full_name || !student.class_name || !contact || contact.is_import_draft || student.is_active===false)
              throw bad('Complete the student and guardian before setting a password');
          }
          parsed.push({student,contact,transports,password:initialPassword});
        } catch (error) {
          if (error.status!==400) throw error;
          errors.push({row:index+1,message:error.message});
        }
      }
      if (errors.length && !preview) response.status(400);
      if (errors.length || preview) return {valid:!errors.length,imported:0,errors};
      for (const {student,contact,transports,password} of parsed) {
        const created = await insert(client,request,'students',student);
        for (const [table,details] of [['student_guardian_contacts',contact],...transports.map(a=>['student_trip_assignments',a])]) {
          if (!details) continue;
          const result = await insert(client,request,table,{student_id:created.id,...details});
          await audit(client,request,'import',table,result.id,null,result);
        }
        if (password) await studentPassword(client,request,created,password);
        await audit(client,request,'import','students',created.id,null,created);
      }
      return {valid:true,imported:parsed.length,errors:[]};
    });
  });
  async function assignConductor(client,request,bus_id,user_id) {
    const patch=validate({bus_id,user_id},models['staff-assignments'][1]);
    await check(client,'bus_staff_assignments',patch,null,patch);
    const assignment=await insert(client,request,'bus_staff_assignments',patch);
    await audit(client,request,'create','bus_staff_assignments',assignment.id,null,assignment);
  }
  async function studentTrips(client,items) {
    if (!Array.isArray(items)) throw bad('Expected trip assignments');
    const result=[];
    for (const item of items) {
      const a=validate(item,{trip_template_id:key,assigned_route_stop_id:key},['trip_template_id','assigned_route_stop_id']);
      if (result.some(b=>b.trip_template_id===a.trip_template_id)) throw bad('Duplicate trip');
      const trip=await activeRef(client,'recorded_templates',a.trip_template_id);
      const stop=await activeRef(client,'route_stops',a.assigned_route_stop_id);
      if (!trip.route_recorded || trip.route_id!==stop.route_id) throw bad('Choose a stop from this recorded trip');
      result.push({...a,route_id:trip.route_id});
    }
    return result;
  }
  async function assignStudent(client,request,student,items) {
    const next=await studentTrips(client,items);
    const reviewed=await client.query('UPDATE student_trip_assignments SET needs_stop=false WHERE student_id=$1 AND needs_stop RETURNING *',[student.id]);
    for (const a of reviewed.rows) await audit(client,request,'update','student_trip_assignments',a.id,{...a,needs_stop:true},a);
    const current=(await client.query('SELECT * FROM student_trip_assignments WHERE student_id=$1 AND is_active',[student.id])).rows;
    for (const a of current) {
      const index=next.findIndex(b=>b.trip_template_id===a.trip_template_id && b.assigned_route_stop_id===a.assigned_route_stop_id);
      if (index>=0) {next.splice(index,1);continue;}
      const after=await write(client,'student_trip_assignments',a.id,{is_active:false});
      await audit(client,request,'update','student_trip_assignments',a.id,a,after);
    }
    for (const a of next) {
      const patch={...a,student_id:student.id};
      await check(client,'student_trip_assignments',patch,null,patch);
      const saved=await insert(client,request,'student_trip_assignments',patch);
      await validateCapacity(client,'student_trip_assignments',saved);
      await audit(client,request,'create','student_trip_assignments',saved.id,null,saved);
    }
    if (items.length && student.pending_bus_id) await write(client,'students',student.id,{pending_bus_id:null});
  }
  async function assignTrips(client,request,user,ids) {
    await feature(client,request,'tripManagement');
    if (!Array.isArray(ids)||!ids.every(key)||new Set(ids).size!==ids.length) throw bad('Invalid trip list');
    const trips=(await client.query('SELECT * FROM trip_templates WHERE is_active AND (conductor_user_id=$1 OR id=ANY($2::uuid[])) FOR UPDATE',[user,ids])).rows;
    if (trips.filter(t=>ids.includes(t.id)).length!==ids.length) throw bad('Invalid trip');
    for (const t of trips) {
      const conductor=ids.includes(t.id)?user:null;
      if (t.conductor_user_id===conductor) continue;
      if (t.conductor_user_id && conductor) throw conflict('Trip already assigned');
      const patch={conductor_user_id:conductor};
      await check(client,'trip_templates',{...t,...patch},t,patch,request);
      const after=await write(client,'trip_templates',t.id,patch);
      await audit(client,request,'update','trip_templates',t.id,t,after);
    }
  }
  return {audit,feature,phone,normalizePhone,validPassword,assignConductor,assignTrips};
}
