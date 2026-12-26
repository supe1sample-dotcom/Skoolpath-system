import {useState} from 'react';
import {useTransit} from '../store/TransitContext';
import {api} from '../store/backend';

const field='border border-outline-variant rounded bg-surface p-2 max-w-full';
const button='rounded bg-primary text-on-primary px-3 py-2 disabled:opacity-50';
const panel='border border-outline-variant rounded-lg bg-surface p-4 [&_summary]:cursor-pointer [&_summary]:font-semibold';

export function RouteSettings(){
  const {raw,commit}=useTransit();
  const [id,select]=useState('');
  const [pending,setPending]=useState(false);
  const links=raw.route_stops.filter((r:any)=>r.route_id===id&&r.is_active).sort((a:any,b:any)=>a.stop_sequence-b.stop_sequence);
  const stop=(link:any)=>raw.stops.find((s:any)=>s.id===link.stop_id);
  async function send(path:string,method:string,body:any){
    if(pending)return;
    setPending(true);
    try{return await commit(()=>api(path,method,body))}finally{setPending(false)}
  }
  function move(index:number,delta:number){
    const ids=links.map((link:any)=>link.id);
    const to=index+delta;
    [ids[index],ids[to]]=[ids[to],ids[index]];
    void send('/routes/'+id+'/stop-order','PUT',{stop_ids:ids});
  }
  return <details className={panel}><summary>Manage routes, stops and travel times</summary>
    <form className="flex flex-wrap gap-2 my-3" onSubmit={async e=>{
      e.preventDefault();const form=e.currentTarget;
      if((await send('/routes','POST',{route_name:new FormData(form).get('name')}))?.ok)form.reset()
    }}><input required className={field} name="name" placeholder="Route name"/><button disabled={pending} className={button}>Add route</button></form>
    <select aria-label="Configure route" className={field} value={id} onChange={e=>select(e.target.value)}>
      <option value="">Choose route</option>{raw.routes.filter((r:any)=>r.is_active).map((r:any)=><option key={r.id} value={r.id}>{r.route_name}</option>)}
    </select>
    {id&&<div key={id} className="grid gap-3 mt-3">
      <form className="flex flex-wrap gap-2" onSubmit={async e=>{
        e.preventDefault();const form=e.currentTarget,values=new FormData(form);
        if((await send('/stops','POST',{stop_name:values.get('name'),latitude:Number(values.get('lat')),longitude:Number(values.get('lng'))}))?.ok)form.reset()
      }}>
        <input className={field} required name="name" placeholder="Stop name"/>
        <input className={field} required type="number" step="any" min="-90" max="90" name="lat" placeholder="Latitude"/>
        <input className={field} required type="number" step="any" min="-180" max="180" name="lng" placeholder="Longitude"/>
        <button className={button} disabled={pending}>Create stop</button>
      </form>
      <form className="flex flex-wrap gap-2" onSubmit={e=>{
        e.preventDefault();const values=new FormData(e.currentTarget);
        void send('/route-stops','POST',{route_id:id,stop_id:values.get('stop'),stop_sequence:(links.at(-1)?.stop_sequence??0)+1,average_travel_seconds_from_previous_stop:Number(values.get('seconds'))})
      }}>
        <select className={field} required name="stop"><option value="">Select existing stop</option>{raw.stops.filter((s:any)=>s.is_active&&!links.some((l:any)=>l.stop_id===s.id)).map((s:any)=><option key={s.id} value={s.id}>{s.stop_name} · {s.latitude}, {s.longitude}</option>)}</select>
        <input required type="number" min="0" className={field} name="seconds" placeholder="Inbound seconds"/>
        <button className={button} disabled={pending}>Append stop</button>
      </form>
      {links.map((l:any,i:number)=><form key={l.id+':'+l.average_travel_seconds_from_previous_stop} className="flex flex-wrap items-center gap-3" onSubmit={e=>{
        e.preventDefault();void send('/route-stops/'+l.id,'PATCH',{average_travel_seconds_from_previous_stop:Number(new FormData(e.currentTarget).get('seconds'))})
      }}>
        <span>{i+1}. {stop(l)?.stop_name}</span>
        <button type="button" disabled={pending||!i} onClick={()=>move(i,-1)}>Move up</button>
        <button type="button" disabled={pending||i===links.length-1} onClick={()=>move(i,1)}>Move down</button>
        <label>{i?'From previous stop':'Inbound'} (s) <input className={field+' w-28'} name="seconds" type="number" min="0" required defaultValue={l.average_travel_seconds_from_previous_stop??''} placeholder="Missing"/></label>
        <button className={button} disabled={pending}>Save duration</button>
      </form>)}
      <form className="flex flex-wrap items-center gap-2" onSubmit={e=>{
        e.preventDefault();void send('/routes/'+id+'/school-destination','PUT',{route_stop_id:new FormData(e.currentTarget).get('destination')||null})
      }}>
        <label>School destination <select className={field} name="destination" key={String(raw.config.destinations[id])} defaultValue={raw.config.destinations[id]??''}>
          <option value="">No explicit stop</option>{links.map((l:any)=><option key={l.id} value={l.id}>{stop(l)?.stop_name}</option>)}
        </select></label>
        <button className={button} disabled={pending}>Save destination</button>
      </form>
    </div>}
  </details>
}

export function StudentLinks(){
  const {raw,commit}=useTransit();
  const [student,select]=useState('');
  return <details className={panel}><summary>Parent links</summary>
    <select className={field+' my-3'} aria-label="Choose student" value={student} onChange={e=>select(e.target.value)}>
      <option value="">Choose student</option>{raw.students.filter((s:any)=>s.is_active).map((s:any)=><option key={s.id} value={s.id}>{s.full_name} · {s.admission_number}</option>)}
    </select>
    {student&&<div key={student} className="grid gap-3">
      {raw.parent_student_links.filter((l:any)=>l.student_id===student&&l.is_active).map((l:any)=><div key={l.id}>
        {raw.users.find((u:any)=>u.id===l.parent_user_id)?.full_name} · {l.verification_status}
        {l.verification_status==='pending'&&<button className={field} onClick={()=>void commit(()=>api('/parent-links/'+l.id,'PATCH',{verification_status:'verified'}))}>Confirm verified relationship</button>}
        <button className={field} onClick={()=>void commit(()=>api('/parent-links/'+l.id,'PATCH',{is_active:false}))}>Deactivate link</button>
      </div>)}
      <form className="flex flex-wrap gap-2" onSubmit={e=>{
        e.preventDefault();const form=new FormData(e.currentTarget);
        void commit(()=>api('/parent-links','POST',{student_id:student,parent_user_id:form.get('parent'),relationship:form.get('relationship'),verification_status:'pending'}))
      }}>
        <select name="parent" className={field} required><option value="">Parent account</option>{raw.users.filter((u:any)=>u.role==='parent'&&u.is_active).map((u:any)=><option key={u.id} value={u.id}>{u.full_name} · {u.email}</option>)}</select>
        <input name="relationship" required className={field} placeholder="Relationship"/><button className={button}>Link for review</button>
      </form>
    </div>}
  </details>
}

export function TripRecords(){
  const {raw}=useTransit();
  return <details className={panel}><summary>Trip history and stop progress</summary>
    <div className="max-h-96 overflow-auto">{raw.trip_sessions.map((t:any)=><div key={t.id} className="border-b py-2">
      {t.display_code || '—'} · {t.trip_name_snapshot || 'Trip'} · {t.status} · {t.started_at} — {t.ended_at||'In progress'}
      {raw.liveFleet.find((b:any)=>b.active_trip_session_id===t.id)?.stop_etas?.map((s:any)=><p key={s.route_stop_id}>Stop {s.stop_sequence} · {s.progress_status} · {s.eta_availability==='fresh'?s.estimated_arrival_at:s.eta_availability}</p>)}
    </div>)}</div>
  </details>
}
