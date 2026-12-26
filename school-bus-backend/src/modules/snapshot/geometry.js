import {createHash} from 'node:crypto';
import {mkdir,readFile,writeFile,rename} from 'node:fs/promises';
import {meters} from '../eta/engine.js';

const directory=new URL('../../../private/route-cache/',import.meta.url);
const pending=new Map();
let retryAfter=0;
const valid=points=>Array.isArray(points)&&points.length>=2&&points.every(p=>
  Array.isArray(p)&&p.length===2&&Number.isFinite(p[0])&&Math.abs(p[0])<=180&&Number.isFinite(p[1])&&Math.abs(p[1])<=90);
const digest=value=>createHash('sha256').update(value).digest('hex');

function budget(){
  const ms=Number(process.env.OSRM_TIMEOUT_MS);
  return Number.isInteger(ms)&&ms>0&&ms<=5000?ms:1500;
}

async function preview(key,points,url,signal){
  const file=new URL(digest(key)+'.json',directory);
  const version=digest(JSON.stringify([url,points,process.env.OSRM_CACHE_VERSION,100]));
  try{
    const saved=JSON.parse(await readFile(file,'utf8'));
    if(saved.version===version&&valid(saved.coordinates)&&Number.isFinite(saved.distance)&&saved.distance>=0)
      return {geometry:{type:'LineString',coordinates:saved.coordinates},distance_m:saved.distance};
  }catch(error){
    if(error.code!=='ENOENT') console.warn('Route cache read failed');
  }
  if(Date.now()<retryAfter)return null;
  try{
    const path=points.map(p=>p.join(',')).join(';');
    const radiuses=points.map(()=>100).join(';');
    const res=await fetch(url+'/route/v1/driving/'+path+'?overview=full&geometries=geojson&steps=false&radiuses='+radiuses,{
      redirect:'error',signal
    });
    if(!res.ok)return null;
    const result=await res.json();
    const {geometry,distance}=result.routes?.[0]??{};
    if(result.code!=='Ok'||geometry?.type!=='LineString'||!valid(geometry.coordinates)||!Number.isFinite(distance)||distance<0)return null;
    const coordinates=geometry.coordinates;
    try{
      await mkdir(directory,{recursive:true,mode:0o700});
      const temp=new URL(file.href+'.'+process.pid+'.tmp');
      await writeFile(temp,JSON.stringify({version,coordinates,distance}),{mode:0o600});
      await rename(temp,file);
    }catch{console.warn('Route cache write failed');}
    return {geometry:{type:'LineString',coordinates},distance_m:distance};
  }catch{
    retryAfter=Date.now()+30000;
    console.warn('Local routing unavailable, retrying after 30 seconds');
    return null;
  }
}

export async function roadPreview(key,points,url=process.env.OSRM_URL??'http://127.0.0.1:5000',signal=AbortSignal.timeout(budget())){
  if(!/^http:\/\/127\.0\.0\.1:\d{1,5}$/.test(url)||!valid(points)||points.length>100)return null;
  const id=digest(JSON.stringify([key,url,points]));
  if(pending.has(id))return pending.get(id);
  if(pending.size>=8)return null;
  const task=preview(key,points,url,signal).finally(()=>pending.delete(id));
  pending.set(id,task);
  return task;
}

export async function attachGeometry(client,school,routes,stops,links){
  if(!routes.length)return;
  const {rows}=await client.query(`SELECT r.route_id,p.latitude,p.longitude FROM route_recordings r
    JOIN recording_points p ON p.school_id=r.school_id AND p.recording_id=r.id
    WHERE r.school_id=$1 AND r.status='completed' AND r.route_id=ANY($2::uuid[])
    ORDER BY r.route_id,p.sequence`,[school,routes.map(r=>r.id)]);
  const recorded=new Map();
  for(const point of rows){
    if(!recorded.has(point.route_id))recorded.set(point.route_id,[]);
    recorded.get(point.route_id).push(point);
  }
  const index=new Map(stops.map(s=>[s.id,s]));
  const previews=[];
  for(const route of routes){
    const path=recorded.get(route.id);
    if(path){
      route.geometry={type:'LineString',coordinates:path.map(p=>[+p.longitude,+p.latitude])};
      route.distance_m=Math.round(path.reduce((sum,p,i)=>i?sum+meters(path[i-1],p):0,0));
    }else{
      const ordered=links.filter(s=>s.route_id===route.id).sort((a,b)=>a.stop_sequence-b.stop_sequence).map(s=>index.get(s.stop_id));
      if(ordered.length>=2&&ordered.every(s=>s?.longitude!=null&&s.latitude!=null))
        previews.push([route,ordered.map(s=>[+s.longitude,+s.latitude])]);
    }
  }
  const signal=AbortSignal.timeout(budget());
  const queue=previews.values();
  async function worker(){
    for(const [route,points] of queue){
      if(signal.aborted)return;
      Object.assign(route,await roadPreview(school+':'+route.id,points,undefined,signal));
    }
  }
  await Promise.all(Array.from({length:Math.min(4,previews.length)},worker));
}
