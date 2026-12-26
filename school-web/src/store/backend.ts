import {studentStopChoices} from './studentStops';
import { displayPhone } from '../utils/accountValidation';
import { dailyAttendance } from './dailyAttendance';
import { INITIAL_FEATURE_POLICIES } from './featurePolicies';
import type { Bus, Student, Conductor, FleetManager, Trip, RouteInfo, AttendanceRecord, HistoricalAlert } from '../types/transit';

const SESSION_KEY='skoolpath_backend_session';

export function schoolEtaLabel(bus: Bus, offline: boolean) {
  if (offline) return 'Offline';
  if (bus.etaAvailability==='stale') return 'GPS stale';
  if (bus.etaAvailability==='offline') return 'GPS offline';
  return bus.status==='Online' && bus.etaAvailability==='fresh' && bus.etaMinutes!=null
    ? `${bus.etaMinutes} min` : '—';
}
export type Session={token:string;school_id:string;user_id:string;role:string};
export function session():Session|null { try{return JSON.parse(sessionStorage.getItem(SESSION_KEY)||'null');}catch{return null;} }
export function setSession(value:Session|null){if(value)sessionStorage.setItem(SESSION_KEY,JSON.stringify(value));else sessionStorage.removeItem(SESSION_KEY);}
const root='/api/v1';
export async function api(path:string,method='GET',body?:unknown,signal?:AbortSignal){
  const token=session()?.token;
  const timeout=AbortSignal.timeout(20000);
  const response=await fetch(root+path,{method,cache:'no-store',signal:signal?AbortSignal.any([signal,timeout]):timeout,
    headers:{'Content-Type':'application/json',...(token?{Authorization:'Bearer '+token}:{})},
    body:body===undefined?undefined:JSON.stringify(body)}).catch(error=>{
      if(signal?.aborted)throw error;
      if(timeout.aborted)throw Error('The server took too long to respond. Refresh before retrying.');
      throw Error('Unable to connect to the server. Check your connection and refresh before retrying.');
    });
  if(response.status===401 && token && token===session()?.token && path!=='/auth/login'){
    setSession(null);
    window.dispatchEvent(new Event('session-expired'));
  }
  if(token && token!==session()?.token && path!=='/auth/logout' && response.status!==401)throw Error('Session changed');
  if(!response.ok){
    const {status}=response;
    const detail=(await response.json().catch(()=>null))?.error?.message;
    const messages:Record<number,string>={
      401:path==='/auth/login'?'Invalid sign-in details.':'Your session has expired. Sign in again.',
      403:'You do not have permission to perform this action.',
      404:'The selected record is unavailable.',
      409:'This record already exists or conflicts with a recent change.',
      429:'Too many requests. Please wait before retrying.',
      503:'The service is temporarily unavailable. Please try again later.',
    };
    const message=status>=500 ? messages[status] || 'The server could not complete this request. Refresh before retrying.'
      : [400,409,422].includes(status) && typeof detail==='string' && detail ? detail
      : messages[status] || 'Unable to complete this request. Check the information and try again.';
    throw Object.assign(Error(message),{status});
  }
  return response.status===204?null:response.json();
}

const retryDelay=(attempt:number)=>Math.min(30000,1000*2**attempt+Math.random()*500);

export function restoreSession(refresh:(signal:AbortSignal)=>Promise<void>,ready:()=>void,status:(message:string)=>void){
  const token=session()?.token;
  const controller=new AbortController();
  const current=()=>!controller.signal.aborted && token && session()?.token===token;
  let timer=0, attempt=0;
  async function restore(){
    if(!current())return;
    try{
      await refresh(controller.signal);
      if(current())ready();
    }catch(error){
      if(!current())return;
      const code=(error as {status?:number}).status;
      if(code && code<500 && code!==408 && code!==429){
        status('Unable to restore access. Please sign in again.');
        return;
      }
      status('Dashboard unavailable · retrying connection');
      timer=window.setTimeout(restore,retryDelay(attempt++));
    }
  }
  void restore();
  return ()=>{controller.abort();clearTimeout(timer)};
}

// SSE only invalidates views. Serialize authoritative reads and coalesce queued invalidations.
export function subscribe(refresh:(signal:AbortSignal)=>Promise<void>,status:(value:string)=>void){
  const token=session()?.token;
  let stopped=false,attempt=0,timer=0,idle=0,controller:AbortController;
  async function connect(){
    if(stopped||!token||token!==session()?.token)return;
    controller=new AbortController();
    const watchdog=()=>{clearTimeout(idle);idle=window.setTimeout(()=>controller.abort(),20000)};
    watchdog();
    try{
      const response=await fetch(root+'/events',{headers:{Authorization:'Bearer '+token},signal:controller.signal});
      if(stopped||token!==session()?.token)return;
      if(response.status===401){
        if(token===session()?.token){setSession(null);window.dispatchEvent(new Event('session-expired'))}
        return;
      }
      if(!response.ok||!response.body)throw Error();
      const reader=response.body.pipeThrough(new TextDecoderStream()).getReader();
      let buffer='';
      const seen=new Map<string,number>();
      while(!stopped){
        const chunk=await reader.read();
        if(chunk.done)throw Error();
        watchdog();
        const frames=(buffer+chunk.value).split('\n\n');
        buffer=frames.pop()!;
        let dirty=false;
        for(const frame of frames){
          const match=frame.match(/^id: (\d+):(state|refresh)$/m);
          if(!match||Number(match[1])<=(seen.get(match[2])||0))continue;
          seen.set(match[2],Number(match[1]));dirty=true;
        }
        if(dirty){
          clearTimeout(idle);
          await refresh(controller.signal);
          if(stopped||token!==session()?.token)return;
          watchdog();status('Connected');attempt=0;
        }
      }
    }catch{
      if(!stopped&&token===session()?.token){
        status('Disconnected · showing last confirmed data');
        timer=window.setTimeout(connect,retryDelay(attempt++));
      }
    }finally{clearTimeout(idle);controller.abort()}
  }
  void connect();
  return ()=>{stopped=true;controller?.abort();clearTimeout(idle);clearTimeout(timer)};
}
// Index snapshot relations once. Keep the first match, as the original find() calls did.
function firstBy(rows:any[], key='id', include=(row:any)=>true) {
  const index = new Map<string,any>();
  for(const row of rows) if(include(row) && !index.has(row[key])) index.set(row[key], row);
  return index;
}

export async function loadSnapshot(signal?:AbortSignal){
  const read=(path:string)=>api(path,'GET',undefined,signal);
  const [data,policy,config,effective]=await Promise.all([read('/me/snapshot'),read('/school/features'),read('/school/dashboard-config'),read('/me/features')]);

  data.contacts=[];
  data.config=config;
  data.effective=effective;
  data.policy=policy;
  async function loadContacts(){
    if(!effective['schoolDashboard.studentManagement']) return;
    for(let offset=0;;offset+=200){
      const page=await read('/guardian-contacts?limit=200&offset='+offset);
      data.contacts.push(...page);
      if(page.length<200)break;
    }
  }
  const [settings,liveFleet] = await Promise.all([
    effective['schoolDashboard.administrativeSettings'] ? read('/school/settings') : {address:''},
    effective['liveGps.schoolDashboardLiveMap'] && effective['schoolDashboard.liveTracking'] ? read('/fleet/live') : [],
    loadContacts()
  ]);
  const featurePolicies=INITIAL_FEATURE_POLICIES.map(c=>({...c,
    appPermissions:Object.fromEntries(c.affectedApps.map(app=>[app,policy[c.id+'.appPermissions.'+app]??true])),
    permissions:c.permissions.map(p=>({...p,effective:effective[c.id+'.'+p.key],enabled:policy[c.id+'.'+p.key]??true}))}));
  const individualFeatureOverrides:any[]=[];
  for(const entityType of Object.keys(config.overrides))for(const entityId of Object.keys(config.overrides[entityType]))
    for(const [permissionKey,enabled] of Object.entries(config.overrides[entityType][entityId]))
      individualFeatureOverrides.push({id:[data.school.id,entityType,entityId,permissionKey].join(':'),school_id:data.school.id,entityType,entityId,permissionKey,enabled});
  data.liveFleet=liveFleet;
  const points=[...liveFleet,...data.stops, data.school].filter(p=>p.latitude!=null&&p.longitude!=null);
  const bounds=(field:string)=>points.reduce(([min,max],p)=>[Math.min(min,+p[field]),Math.max(max,+p[field])],[Infinity,-Infinity]);
  const [west,east]=bounds('longitude'),[south,north]=bounds('latitude');
  function position(p:any){
    if(p?.latitude==null||p.longitude==null)return {x:NaN,y:NaN};
    return {x:east===west?50:8+84*(p.longitude-west)/(east-west),y:south===north?50:92-84*(p.latitude-south)/(north-south)};
  }
  if(data.actor.role!=='school_admin'||data.school.id!==session()?.school_id||data.actor.userId!==session()?.user_id)throw Error('School administrator access required');
  data.schoolPoint=position(data.school);
  const school_id=data.school.id;
  const busIndex=firstBy(data.buses);
  const busName=(id:string)=>busIndex.get(id)?.school_bus_number||'';
  const liveByBus=firstBy(liveFleet);
  // Contact is independent of map permission and GPS position freshness.
  const contactByBus=firstBy(data.bus_live_state ?? [], 'bus_id');
  const ongoingByBus=firstBy(data.trip_sessions,'bus_id',s=>s.status==='ongoing');
  const ongoingByTemplate=firstBy(data.trip_sessions,'trip_template_id',s=>s.status==='ongoing');
  const assignments = new Map<string, any[]>();
  for(const a of data.student_trip_assignments) if(a.is_active || a.needs_stop){
    if(!assignments.has(a.student_id)) assignments.set(a.student_id,[]);
    assignments.get(a.student_id)!.push(a.needs_stop ? {...a,assigned_route_stop_id:''} : a);
  }
  const templates=firstBy(data.trip_templates);
  const routeStops=firstBy(data.route_stops);
  const stops=firstBy(data.stops);
  const routesById=firstBy(data.routes);
  const contacts=firstBy(data.contacts,'student_id',c=>c.is_authorized || c.is_import_draft);
  const users=firstBy(data.users);
  const links=firstBy(data.parent_student_links,'student_id');

  const today=new Date().toLocaleDateString('en-CA',{timeZone:data.school.timezone});
  const buses:Bus[]=data.buses.filter((b:any)=>b.is_active).map((b:any)=>{
    const live=liveByBus.get(b.id);
    const contact=live ?? contactByBus.get(b.id);
    const running=contact?.tracking_active ?? ongoingByBus.has(b.id);
    const status = !running ? 'Offline' : contact?.connection_status === 'online' ? 'Online' : 'Inactive';
    const eta=live?.school_eta;
    return {id:b.id,school_id,number:b.school_bus_number,reg:b.registration_number,capacity:b.capacity,device:'Conductor GPS',status,location:live?.latitude==null?'No GPS received':`${live.latitude}, ${live.longitude} · ${live.location_freshness}`,
      etaAvailability:eta?.eta_availability ?? (live?.tracking_active && live.location_freshness==='stale' ? 'stale' : undefined),
      etaMinutes:eta?.eta_availability==='fresh'&&eta.remaining_seconds!=null?Math.ceil(eta.remaining_seconds/60):null,...position(live?.tracking_available?live:null),telemetrySource:'Last Known Position',lastPing:live?.last_location_at||'Never'};
  });
  const students:Student[]=data.students.filter((s:any)=>s.is_active).map((s:any)=>{
    const studentLinks = assignments.get(s.id) || [];
    const tripCodes = studentLinks.map(a=>templates.get(a.trip_template_id)?.display_code || 'Unknown trip');
    const stopNames = studentLinks.map(a=>stops.get(routeStops.get(a.assigned_route_stop_id)?.stop_id)?.stop_name || '');
    const buses = [...new Set(studentLinks.map(a=>busName(templates.get(a.trip_template_id)?.bus_id)))];
    const contact=contacts.get(s.id);
    const parent=users.get(links.get(s.id)?.parent_user_id);
    return {id:s.id,school_id,name:s.full_name||'',adm:s.admission_number||'',grade:s.class_name||'',section:s.section||'',assignments:studentLinks.map(({trip_template_id,assigned_route_stop_id})=>({trip_template_id,assigned_route_stop_id})),
      tripCodes,stopNames,buses,bus:buses.join(', ')||'Unassigned',stop:stopNames.join(', '),parent:contact?.guardian_name||parent?.full_name||'',phone:displayPhone(contact?.phone_number||parent?.phone_number)};
  });
  const conductors:Conductor[]=data.users.filter((u:any)=>u.role==='conductor').map((u:any)=>{
    const assigned=data.trip_templates.filter((t:any)=>t.is_active&&t.conductor_user_id===u.id);
    return {id:u.id,displayCode:u.display_code,school_id,name:u.full_name,phone:displayPhone(u.phone_number),
      tripIds:assigned.map((t:any)=>t.id),tripCodes:assigned.map((t:any)=>t.display_code),
      bus:assigned.map((t:any)=>busName(t.bus_id)).join(', ')||'Unassigned',status:u.is_active?'Active':'Disabled',history:[]};
  });
  const fleetManagers:FleetManager[]=data.users.filter((u:any)=>u.role==='fleet_manager').map((u:any)=>({id:u.id,displayCode:u.display_code,school_id,name:u.full_name,phone:displayPhone(u.phone_number),zone:'School fleet',status:u.is_active?'Active':'Disabled'}));
  const trips:Trip[]=data.trip_templates.filter((t:any)=>t.is_active).map((t:any)=>({id:t.id,displayCode:t.display_code,school_id,name:t.trip_name,type:t.trip_type==='pickup'?'Pickup':'Drop',route:routesById.get(t.route_id)?.route_name||'',bus:busName(t.bus_id),conductorId:t.conductor_user_id,recordedStops:t.route_recorded?studentStopChoices(data,t.id).map(o=>o.stop):undefined,conductor:users.get(t.conductor_user_id)?.full_name||'',status:ongoingByTemplate.has(t.id)?'Active':'Inactive',scheduledTime:t.scheduled_departure_time?.slice(0,5)||'',date:today}));
  const routes:RouteInfo[]=data.routes.map((r:any)=>({id:r.id,school_id,name:r.route_name,type:'Pickup & Drop',bus:busName(data.trip_templates.find((t:any)=>t.route_id===r.id)?.bus_id),assignedTrips:data.trip_templates.filter((t:any)=>t.route_id===r.id).map((t:any)=>t.trip_name).join(', '),distanceKm:r.distance_m == null ? 0 : r.distance_m/1000,color:'#2563eb',stops:data.route_stops.filter((rs:any)=>rs.route_id===r.id&&rs.is_active).sort((a:any,b:any)=>a.stop_sequence-b.stop_sequence).map((rs:any)=>({id:rs.id,name:stops.get(rs.stop_id)?.stop_name||'',timeOffset:rs.average_travel_seconds_from_previous_stop==null?"Unavailable":`${Math.round(rs.average_travel_seconds_from_previous_stop/60)} min`,distanceKm:0,...position(stops.get(rs.stop_id))}))}));
  const studentIndex=firstBy(students);
  const attendance: AttendanceRecord[] = dailyAttendance(data.attendance, data.trip_sessions, data.school.timezone)
    .map(({ busId, dropBusId, ...row }) => {
      const student = studentIndex.get(row.studentId);
      return { ...row, school_id, adm: student?.adm || '', name: student?.name || '',
        grade: student?.grade || '', section: student?.section || '', bus: busName(busId),
        dropBus: dropBusId ? busName(dropBusId) : undefined, synced: true };
    });
  const alerts:HistoricalAlert[]=data.notifications.map((n:any)=>({id:n.id,school_id,title:n.title,desc:n.message,bus:busName(n.bus_id),date:n.created_at.slice(0,10),time:n.created_at,type:'Attendance Synced'}));
  const user=users.get(data.actor.userId);
  return {raw:data,featurePolicies,individualFeatureOverrides,buses,students,conductors,fleetManagers,trips,routes,attendance,alerts,schoolProfile:{displayCode:data.school.display_code,school_id,name:data.school.school_name,address:settings.address||''},adminProfile:{name:user?.full_name||'',role:'School Administrator',email:user?.email||'',phone:displayPhone(user?.phone_number),initials:(user?.full_name||'').split(' ').map((n:string)=>n[0]).join('')}};
}
