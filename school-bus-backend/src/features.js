export const categories = {
  "attendance": {
    "apps": [
      "busApp",
      "parentApp",
      "fleetManager",
      "schoolDashboard"
    ],
    "keys": [
      "busAppMarking",
      "markBoarded",
      "markDeboarded",
      "markAbsent",
      "editAttendance",
      "undoAttendance",
      "parentVisibility",
      "attendanceHistory",
      "fleetMonitoring",
      "attendanceNotifications"
    ]
  },
  "liveGps": {
    "apps": [
      "busApp",
      "parentApp",
      "fleetManager",
      "schoolDashboard"
    ],
    "keys": [
      "busAppGpsCollection",
      "parentLiveTracking",
      "fleetLiveMap",
      "schoolDashboardLiveMap"
    ]
  },
  "eta": {
    "apps": [
      "parentApp",
      "fleetManager",
      "schoolDashboard"
    ],
    "keys": [
      "parentEta",
      "fleetEta",
      "schoolDashboardEta"
    ]
  },
  "conductor": {
    "apps": [
      "busApp",
      "fleetManager",
      "schoolDashboard"
    ],
    "keys": [
      "tripStart",
      "tripEnd",
      "attendanceAccess",
      "attendanceCorrections",
      "routeViewing",
      "gpsAccess",
      "tripHistoryAccess",
      "disabledAccountBlock"
    ]
  },
  "conductorCalling": {
    "apps": [
      "parentApp",
      "busApp"
    ],
    "keys": [
      "parentCallConductor",
      "activeTripOnlyRestriction"
    ]
  },
  "parentApp": {
    "apps": [
      "parentApp"
    ],
    "keys": [
      "liveTracking",
      "etaVisibility",
      "busDetails",
      "attendanceVisibility",
      "attendanceHistory",
      "notifications",
      "multipleChildren"
    ]
  },
  "fleetManager": {
    "apps": [
      "fleetManager"
    ],
    "keys": [
      "fleetDashboard",
      "liveMap",
      "alerts",
      "attendanceMonitoring",
      "busManagement",
      "conductorManagement",
      "tripManagement",
      "tripRecords"
    ]
  },
  "schoolDashboard": {
    "apps": [
      "schoolDashboard"
    ],
    "keys": [
      "studentManagement",
      "busManagement",
      "conductorManagement",
      "tripManagement",
      "attendanceMonitoring",
      "liveTracking",
      "etaDisplay",
      "notifications",
      "reports",
      "excelImportExport",
      "administrativeSettings",
      "featureControlSecurity"
    ]
  }
};
const locked = new Set(['conductor.disabledAccountBlock','schoolDashboard.featureControlSecurity']);
const apps = {school_admin:'schoolDashboard',fleet_manager:'fleetManager',conductor:'busApp',parent:'parentApp'};
const scopes = {student:'parentApp',conductor:'conductor',fleetManager:'fleetManager'};
const types = {parent:'student',conductor:'conductor',fleet_manager:'fleetManager'};
export const editable = {
  student: categories.parentApp.keys,
  conductor: categories.conductor.keys.filter(key=>key!=='disabledAccountBlock'),
  fleetManager: ['fleetDashboard','liveMap','tripRecords','busManagement','conductorManagement','alerts'],
};
export const allowedFeatures = new Set(Object.entries(categories).flatMap(([name,category])=>[
  ...category.keys.map(key=>name+'.'+key).filter(key=>!locked.has(key)),
  ...category.apps.map(app=>name+'.appPermissions.'+app),
]));

export async function readPolicy(client,request) {
  const result = await client.query('SELECT management_features FROM schools WHERE id=$1',[request.actor.schoolId]);
  return result.rows[0].management_features;
}

export function effective(policy,actor,studentId) {
  const app = apps[actor.role];
  const type = types[actor.role];
  const id = actor.role==='parent'?studentId:actor.userId;
  const overrides = policy.overrides?.[type]?.[id] ?? {};
  const result = {};
  for (const [name,category] of Object.entries(categories)) {
    const enabled = category.apps.some(target=>policy[name+'.appPermissions.'+target]!==false)
      && category.keys.some(key=>!locked.has(name+'.'+key) && policy[name+'.'+key]!==false)
      && policy[name+'.appPermissions.'+app]!==false;
    for (const key of category.keys) {
      const path = name+'.'+key;
      const value = scopes[type]===name ? overrides[key] : undefined;
      result[path] = locked.has(path) || enabled && (value ?? policy[path] ?? true);
    }
  }
  return result;
}

function deny() {
  throw Object.assign(new Error('Feature disabled for this school'),{status:403,code:'FEATURE_DISABLED'});
}

export async function enforceFeatures(client,request,...keys) {
  const permissions = effective(await readPolicy(client,request),request.actor);
  if (keys.some(key=>permissions[key]===false)) deny();
}

export function registerPolicies({route,scoped,admin,fail,lockManagement,audit}) {
  async function target(client,request) {
    const {type,id} = request.params;
    if (!Object.hasOwn(editable,type) || !/^[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}$/i.test(id)) throw fail(400,'INVALID_INPUT','Invalid feature target');
    const exists = type==='student'
      ? await client.query('SELECT id FROM students WHERE id=$1',[id])
      : await client.query('SELECT id FROM school_memberships WHERE user_id=$1 AND role=$2',[id,type==='conductor'?'conductor':'fleet_manager']);
    if (!exists.rowCount) throw fail(404,'NOT_FOUND','Feature target not found');
    return id.toLowerCase();
  }
  for (const method of ['get','put']) route(method,'/school/features/:type/:id',request=>{
    admin(request);
    return scoped(request,async client=>{
      if (method==='put') await lockManagement(client,request);
      const id = await target(client,request);
      const {type} = request.params;
      const policy = await readPolicy(client,request);
      const previous = policy.overrides?.[type]?.[id] ?? {};
      if (method==='put') {
        const input = request.body;
        if (!input || typeof input!=='object' || Array.isArray(input)) throw fail(400,'INVALID_INPUT','Expected an override object');
        const next = {};
        for (const [key,value] of Object.entries(input)) {
          if (!editable[type].includes(key) || typeof value!=='boolean') throw fail(400,'INVALID_INPUT','Invalid individual permission');
          if (value !== (policy[scopes[type]+'.'+key]??true)) next[key]=value;
        }
        policy.overrides ??= {};
        policy.overrides[type] ??= {};
        if (Object.keys(next).length) policy.overrides[type][id]=next;
        else delete policy.overrides[type][id];
        await client.query('UPDATE schools SET management_features=$2 WHERE id=$1',[request.actor.schoolId,policy]);
        await audit(client,request,'replace','feature_'+type,id,previous,next);
      }
      const role = {student:'parent',conductor:'conductor',fleetManager:'fleet_manager'}[type];
      return {overrides:policy.overrides?.[type]?.[id]??{},effective:effective(policy,{role,userId:id},id)};
    });
  });
  route('get','/me/features',request=>scoped(request,async client=>{
    const student = request.query.student_id;
    if (Object.keys(request.query).some(key=>key!=='student_id') || (student!==undefined && request.actor.role!=='parent')) throw fail(400,'INVALID_INPUT','Invalid feature query');
    if (request.actor.role==='parent') {
      if (typeof student!=='string'||!/^[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}$/i.test(student)) throw fail(400,'INVALID_INPUT','A student UUID is required');
      const link = await client.query(`SELECT 1 FROM parent_student_links l JOIN students s ON s.id=l.student_id
        WHERE l.parent_user_id=$1 AND l.student_id=$2 AND l.is_active AND s.is_active AND l.verification_status='verified'`,[request.actor.userId,student]);
      if (!link.rowCount) throw fail(403,'FORBIDDEN','Forbidden');
    }
    return effective(await readPolicy(client,request),request.actor,student?.toLowerCase());
  }));
}

function visibility(actor,permissions) {
  const has = (...keys)=>keys.every(key=>permissions[key]!==false);
  switch (actor.role) {
    case 'parent': return {
      gps:has('liveGps.parentLiveTracking','parentApp.liveTracking'),
      eta:has('eta.parentEta','parentApp.etaVisibility'),
      attendance:has('attendance.parentVisibility','parentApp.attendanceVisibility'),
      history:has('attendance.attendanceHistory','parentApp.attendanceHistory'),
      alerts:has('parentApp.notifications'),bus:has('parentApp.busDetails'),
    };
    case 'fleet_manager': return {
      gps:has('liveGps.fleetLiveMap','fleetManager.liveMap'),eta:has('eta.fleetEta'),
      attendance:has('attendance.fleetMonitoring','fleetManager.attendanceMonitoring'),
      history:has('attendance.attendanceHistory'),alerts:has('fleetManager.alerts'),
      trips:has('fleetManager.tripRecords'),bus:has('fleetManager.busManagement'),
      crew:has('fleetManager.conductorManagement'),templates:has('fleetManager.tripManagement'),
    };
    case 'school_admin': return {
      gps:has('liveGps.schoolDashboardLiveMap','schoolDashboard.liveTracking'),
      eta:has('eta.schoolDashboardEta','schoolDashboard.etaDisplay'),
      attendance:has('schoolDashboard.attendanceMonitoring'),history:has('attendance.attendanceHistory'),
      alerts:has('schoolDashboard.notifications'),bus:has('schoolDashboard.busManagement'),
      crew:has('schoolDashboard.conductorManagement'),templates:has('schoolDashboard.tripManagement'),
      students:has('schoolDashboard.studentManagement'),
    };
    default: return {attendance:has('conductor.attendanceAccess'),history:has('attendance.attendanceHistory'),
      templates:has('conductor.routeViewing'),trips:has('conductor.tripHistoryAccess'),gps:has('conductor.gpsAccess')};
  }
}

export function visibleMapRoutes(actor,policy,routes,templates,assignments){
  const view=visibility(actor,effective(policy,actor));
  if(actor.role!=='parent')return new Set(view.gps&&view.templates!==false?routes.map(r=>r.id):[]);
  const assigned=new Set(assignments.filter(a=>a.is_active&&visibility(actor,effective(policy,actor,a.student_id)).gps)
    .map(a=>a.trip_template_id));
  return new Set(templates.filter(t=>t.is_active&&assigned.has(t.id)&&t.route_id).map(t=>t.route_id));
}

export function filterOperational(request,path,data,policy) {
  const actor=request.actor;
  const permissions=effective(policy,actor);
  const view=visibility(actor,permissions);
  const parent=actor.role==='parent';
  const childViews=new Map();
  function child(id) {
    if (!parent || !id) return view;
    if (!childViews.has(id)) childViews.set(id,visibility(actor,effective(policy,actor,id)));
    return childViews.get(id);
  }
  function hideTracking(item) {
    for (const field of ['latitude','longitude','heading','speed_kmh','accuracy_meters','last_location_at','last_heartbeat_at','connection_status','location_freshness','tracking_available','tracking_active']) item[field]=null;
  }
  function hideEta(item) {
    for (const field of ['route_stop_id','estimated_arrival_at','remaining_seconds','calculated_at','eta_availability','eta_quality','progress_status','school_eta','stop_etas','stop_sequence','school_destination'])
      if (field in item) item[field]=null;
  }
  if (path==='/fleet/live' && view.eta===false) data.forEach(hideEta);
  if (path==='/events' && !parent && view.eta===false) {
    data=[...new Map(data.map(row=>[row.trip_id,row])).values()];
  }
  if (path==='/events') {
    for (const item of data) {
      const access=child(item.student_id);
      if (access.attendance===false) delete item.attendance_totals;
      if (access.gps===false) hideTracking(item);
      if (access.eta===false) hideEta(item);
      if (parent && !access.attendance) item.status=item.version=null;
    }
    return data;
  }
  if (path==='/me/children/:id/status') {
    const access=child(request.params.id.toLowerCase());
    if (!access.attendance || (!access.history && data?.trip_status==='completed')) deny();
    if (data && !access.eta) hideEta(data);
    if (data && !access.gps) hideTracking(data);
    if (data && !access.bus) data.bus_id=null;
  }
  if (path==='/trips/:id/eta' && view.gps===false) {
    for (const row of data) delete row.source_location_at;
  }
  if (path==='/me/snapshot') {
    for (const row of data.trip_stop_eta) delete row.source_location_at;
  }
  if (path==='/notifications') return data.filter(item=>child(item.student_id).alerts!==false);
  if (path==='/trips' || path==='/trips/:id/end') {
    for (const item of Array.isArray(data)?data:[data.active_trip??data]) {
      if (view.attendance===false || view.history===false && item.status==='completed') {
        delete item.attendance_totals;
        if (item.roster) item.roster=[];
      }
    }
  }
  if (path==='/trips' && Array.isArray(data) && view.trips===false) return data.filter(item=>item.status==='ongoing');
  if (path!=='/me/snapshot') return data;
  if (permissions['fleetManager.fleetDashboard']===false && actor.role==='fleet_manager') deny();
  const sessions=new Map(data.trip_sessions.map(t=>[t.id,t]));
  const linked=(tripId,field)=>!parent || data.attendance.some(a=>a.trip_session_id===tripId && child(a.student_id)[field]);
  const mapRoutes=visibleMapRoutes(actor,policy,data.routes,data.trip_templates,data.student_trip_assignments);
  const mapStops=new Set(data.route_stops.filter(s=>mapRoutes.has(s.route_id)).map(s=>s.stop_id));
  for(const stop of data.stops) if(!mapStops.has(stop.id) && (parent || !view.gps)) stop.latitude=stop.longitude=null;
  if(data.school && (parent ? !mapRoutes.size : !view.gps)) data.school.latitude=data.school.longitude=null;
  for(const route of data.routes) if(!mapRoutes.has(route.id)) {
    delete route.geometry;
    delete route.distance_m;
  }
  if (parent) {
    data.bus_live_state=data.bus_live_state.filter(row=>linked(row.active_trip_session_id,'gps'));
    data.trip_stop_eta=data.trip_stop_eta.filter(row=>linked(row.trip_session_id,'eta'));
    const buses=new Set(data.student_trip_assignments.filter(a=>child(a.student_id).bus).map(a=>data.trip_templates.find(t=>t.id===a.trip_template_id)?.bus_id));
    for (const trip of data.trip_sessions) if (linked(trip.id,'bus')) buses.add(trip.bus_id);
    data.buses=data.buses.filter(bus=>buses.has(bus.id));
  } else {
    if (view.gps===false) data.bus_live_state=[];
    if (view.eta===false) data.trip_stop_eta=[];
    if (view.bus===false) data.buses=[];
  }
  data.attendance=data.attendance.filter(row=>{
    const access=child(row.student_id);
    return access.attendance!==false && (sessions.get(row.trip_session_id)?.status==='ongoing'||access.history!==false && view.trips!==false);
  });
  if (view.trips===false) data.trip_sessions=data.trip_sessions.filter(t=>t.status==='ongoing');
  if (view.templates===false) {
    data.routes=[]; data.stops=[]; data.route_stops=[]; data.trip_templates=[]; data.student_trip_assignments=[];
  }
  if (view.students===false) {
    data.students=[]; data.student_trip_assignments=[]; data.parent_student_links=[];
  }
  if (view.crew===false) {
    data.users=data.users.filter(user=>user.id===actor.userId);
    data.bus_staff_assignments=[];
  }
  data.notifications=data.notifications.filter(item=>child(item.student_id).alerts!==false);
  return data;
}

export async function guardOperation(client,request,path) {
  const policy=await readPolicy(client,request);
  const actor=request.actor;
  const permissions=effective(policy,actor,request.params.id?.toLowerCase());
  const view=visibility(actor,permissions);
  if (path==='/fleet/live' && view.gps===false || path==='/trips/:id/eta' && view.eta===false ||
      path==='/me/trip-templates' && view.templates===false ||
      path==='/me/children/:id/notification-preferences' && view.alerts===false) deny();
  if (path==='/notifications/:id/read') {
    if (!/^[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}$/i.test(request.params.id)) return policy;
    const item=(await client.query('SELECT student_id FROM notifications WHERE id=$1 AND recipient_user_id=$2',[request.params.id,actor.userId])).rows[0];
    if (visibility(actor,effective(policy,actor,item?.student_id)).alerts===false) deny();
  }
  if (path==='/trips/:id/roster'||path==='/trips/:id/attendance-events' && request.method==='GET') {
    if (view.attendance===false) deny();
    if (view.history===false||view.trips===false) {
      const trip=(await client.query('SELECT status FROM trip_sessions WHERE id=$1',[request.params.id])).rows[0];
      if (trip?.status==='completed') deny();
    }
  }
  return policy;
}
