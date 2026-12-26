import { mobileHint, mobileNumber } from '../utils/accountValidation';
import { studentStopChoices } from './studentStops';
import { api } from './backend';
import type { Student, Trip, Conductor, Bus, FeaturePolicyCategory } from '../types/transit';

function one(rows:any[],label:string){
  if(rows.length!==1)throw Error('Select one unambiguous '+label);
  return rows[0];
}
function findBus(data:any,label:string){
  return one(data.buses.filter((b:any)=>b.school_bus_number===label&&b.is_active),'bus');
}
function save(path:string,id:string|undefined,body:unknown){
  return api(id?path+'/'+id:path,id?'PATCH':'POST',body);
}
export function policyPatch(category:FeaturePolicyCategory){
  return Object.fromEntries([
    ...category.permissions.filter(p=>!p.locked).map(p=>[category.id+'.'+p.key,p.enabled]),
    ...Object.entries(category.appPermissions).map(([app,value])=>[category.id+'.appPermissions.'+app,value])
  ]);
}
export function busWrite(b:Partial<Bus>){
  return save('/buses',b.id,{school_bus_number:b.number,registration_number:b.reg,capacity:Number(b.capacity)});
}
export function tripWrite(data:any,t:Partial<Trip>){
  // The minute-only editor must not erase stored seconds on unrelated edits.
  const previousTime=data.trip_templates.find((row:any)=>row.id===t.id)?.scheduled_departure_time;
  const bus=findBus(data,t.bus!);
  const conductor=t.conductorId?one(data.users.filter((u:any)=>u.role==='conductor'&&u.id===t.conductorId&&u.is_active),'conductor'):null;
  return save('/trip-templates',t.id,{trip_name:t.name,bus_id:bus.id,trip_type:t.type==='Pickup'?'pickup':'drop',
    scheduled_departure_time:t.scheduledTime===previousTime?.slice(0,5)?undefined:t.scheduledTime||undefined,
    conductor_user_id:conductor?.id??null});
}
export async function crewWrite(data:any,c:Partial<Conductor>&{password?:string}){
  const profile={full_name:c.name,phone_number:mobileNumber(c.phone || '')};
  if (c.phone && !profile.phone_number) throw Error(mobileHint);
  const trip_template_ids=c.tripIds;
  if(!c.id)return api('/users','POST',{...profile,password:c.password,role:'conductor',trip_template_ids});
  await save('/conductors',c.id,{...profile,trip_template_ids});
}
type Draft=Omit<Student,'id'|'school_id'>&{id?:string;password?:string;auto_generate_password?:boolean};
export function studentRow(data:any,s:Draft){
  const guardian=s.parent||s.phone?{guardian_name:s.parent,phone_number:mobileNumber(s.phone),relationship:'Guardian'}:undefined;
  if (s.phone && !guardian?.phone_number) throw Error(mobileHint);
  const trip_assignments=s.assignments;
  for(const a of trip_assignments||[]){
    if(!studentStopChoices(data,a.trip_template_id).some(o=>o.stopId===a.assigned_route_stop_id))
      throw Error('Choose a recorded stop for each assigned trip.');
  }
  return {admission_number:s.adm,full_name:s.name,class_name:s.grade,section:s.section||null,guardian,trip_assignments};
}
export async function studentWrite(data:any,s:Draft,previous?:Student){
  const moved=s.assignments?.some(a=>!a.assigned_route_stop_id) || JSON.stringify(previous?.assignments)!==JSON.stringify(s.assignments);
  const {guardian,...profile}=studentRow(data,moved?s:{...s,assignments:undefined});
  const changed=!previous||previous.phone!==s.phone||previous.parent!==s.parent;
  const contacts=data.contacts.filter((g:any)=>g.student_id===s.id&&(g.is_authorized || g.is_import_draft));
  if(changed&&contacts.length>1)throw Error('Review multiple contacts individually');
  if(changed && guardian && (!guardian.guardian_name.trim() || !guardian.phone_number))throw Error('Complete both guardian fields before authorizing this contact.');
  // Leave absent imported values untouched when only the stop or another field changes.
  const changes=previous ? Object.fromEntries(Object.entries(profile).filter(([key,value]) =>
    key==='section' || value || ({admission_number:previous.adm,full_name:previous.name,class_name:previous.grade} as Record<string,string>)[key]
  )) : profile;
  if (!s.id) return api('/students/create-with-credential','POST',{...profile,guardian,...(s.auto_generate_password?{auto_generate_password:true}:{password:s.password})});
  const student=await save('/students',s.id,changes);
  if(changed&&guardian)await save('/guardian-contacts',contacts[0]?.id,{...guardian,is_authorized:true,student_id:student.id,relationship:contacts[0]?.relationship||guardian.relationship});
  if(changed&&!guardian&&contacts.length)await save('/guardian-contacts',contacts[0].id,{is_authorized:false});

}
