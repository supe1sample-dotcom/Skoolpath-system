import {fail,id,must} from '../../shared/validation.js';
import {timestamp,lockManagement,enforceFeatures} from '../../management.js';
import {activeAssignment} from '../../shared/authorization.js';

const valid=condition=>{if(!condition) throw fail(400,'INVALID_INPUT','Invalid recording data');};
const positive=n=>Number.isSafeInteger(n)&&n>0&&n<=2147483647;
const conflict=condition=>must(condition,409,'Conflicting or incomplete recording');
const one=async (client,sql,args)=>(await client.query(sql,args)).rows[0];

async function append(client,session,items,stops=false){
  valid(Array.isArray(items)&&items.length<=100);
  if(!items.length)return;
  const table=stops?'recording_stops':'recording_points';
  const fields=stops?['event_id','sequence','captured_at','point_sequence','name']:
    ['event_id','sequence','captured_at','elapsed_ms','latitude','longitude','accuracy'];
  const args=[session.school_id,session.id];
  let last=await one(client,`SELECT * FROM ${table} WHERE school_id=$1 AND recording_id=$2 ORDER BY sequence DESC LIMIT 1`,args);
  for(const x of items){
    valid(positive(x?.sequence)&&timestamp(x.captured_at)&&Date.parse(x.captured_at)<=Date.now()+30000);
    id(x.event_id,'event_id');
    if(stops){
      valid(positive(x.point_sequence)&&typeof x.name==='string'&&x.name.trim()&&x.name.length<=255&&!x.name.includes('\0'));
      x.name=x.name.trim();
    }else{
      valid(Number.isFinite(x.latitude)&&Math.abs(x.latitude)<=90&&Number.isFinite(x.longitude)&&Math.abs(x.longitude)<=180&&
        Number.isFinite(x.accuracy)&&x.accuracy>=0&&x.accuracy<=100&&Number.isInteger(x.elapsed_ms)&&x.elapsed_ms>=0&&x.elapsed_ms<=43200000);
    }
    if(last&&x.sequence<=last.sequence){
      const saved=await one(client,`SELECT * FROM ${table} WHERE school_id=$1 AND recording_id=$2 AND sequence=$3`,[...args,x.sequence]);
      conflict(saved&&fields.every(k=>k==='captured_at'?+saved[k]===Date.parse(x[k]):saved[k]===x[k]));
      continue;
    }
    conflict((!session.ended_at||session.status==='pending')&&x.sequence===(last?.sequence??0)+1);
    if(stops){
      const point=await one(client,'SELECT captured_at FROM recording_points WHERE school_id=$1 AND recording_id=$2 AND sequence=$3',[...args,x.point_sequence]);
      const age=Date.parse(x.captured_at)-point?.captured_at;
      valid(age>=0&&age<=3000&&x.point_sequence>=(last?.point_sequence??1));
    }else{
      const captured=Date.parse(x.captured_at);
      const delta=captured-last?.captured_at;
      valid(Math.abs(captured-session.started_at-x.elapsed_ms)<=30000);
      valid(last?delta>0&&delta<=30000&&x.elapsed_ms>last.elapsed_ms&&x.elapsed_ms-last.elapsed_ms<=30000:x.elapsed_ms===0);
    }
    last=await one(client,`INSERT INTO ${table}(school_id,recording_id,${fields.join(',')})
      VALUES($1,$2,${fields.map((_,i)=>'$'+(i+3)).join(',')}) ON CONFLICT DO NOTHING RETURNING *`,
      [...args,...fields.map(k=>x[k])]);
    conflict(last);
  }
}

async function publish(client,session,body){
  const {school_id:school,id:recording,trip_template_id:template}=session;
  const points=await one(client,'SELECT count(*)::int AS n FROM recording_points WHERE school_id=$1 AND recording_id=$2',[school,recording]);
  const stops=(await client.query(`SELECT s.*,p.latitude,p.longitude FROM recording_stops s JOIN recording_points p
    ON p.school_id=s.school_id AND p.recording_id=s.recording_id AND p.sequence=s.point_sequence
    WHERE s.school_id=$1 AND s.recording_id=$2 ORDER BY s.sequence`,[school,recording])).rows;
  conflict(points.n>=2&&points.n===body.point_count&&stops.length===body.stop_count);
  if(session.status==='completed')return session.route_id;
  conflict(!await one(client,`SELECT 1 FROM route_recordings WHERE trip_template_id=$1 AND id<>$2
    AND status NOT IN ('pending','failed')`,[template,recording]));
  const route=await one(client,'INSERT INTO routes(school_id,route_name) SELECT school_id,trip_name FROM trip_templates WHERE id=$1 RETURNING id',[template]);
  for(const stop of stops){
    await client.query(`WITH created AS (INSERT INTO stops(school_id,stop_name,latitude,longitude) VALUES($1,$2,$3,$4) RETURNING id)
      INSERT INTO route_stops(school_id,route_id,stop_id,stop_sequence) SELECT $1,$5,id,$6 FROM created`,
      [school,stop.name,stop.latitude,stop.longitude,route.id,stop.sequence]);
  }
  // A legacy stop cannot be mapped to a new GPS fix by name or position.
  await client.query('UPDATE student_trip_assignments SET is_active=false,needs_stop=true WHERE trip_template_id=$1 AND is_active',[template]);
  await client.query('UPDATE trip_templates SET route_id=$2 WHERE id=$1',[template,route.id]);
  return route.id;
}

export function registerRecordings({route,scoped}){
  function handle(action){
    return request=>{
      must(request.actor.role==='conductor');
      const {userId,schoolId}=request.actor,body=request.body??{};
      const recording=id(action==='start'?body.id:request.params.id,'recording');
      return scoped(request,async client=>{
        await lockManagement(client,request);
        await client.query('SELECT expire_recordings()');
        await enforceFeatures(client,request,'conductor.tripStart','conductor.gpsAccess','conductor.routeViewing');
        let session=await one(client,'SELECT * FROM route_recordings WHERE school_id=$1 AND id=$2 AND conductor_id=$3 FOR UPDATE',[schoolId,recording,userId]);
        if(action!=='start'&&!session)throw fail(404,'NOT_FOUND','Recording not found');
        const template=action==='start'?id(body.trip_template_id,'trip'):session.trip_template_id;
        const bus=action==='start'?id(body.bus_id,'bus'):session.bus_id;
        const assigned=await one(client,`SELECT t.id FROM trip_templates t JOIN buses b ON b.id=t.bus_id AND b.is_active
          JOIN school_memberships m ON m.school_id=t.school_id AND m.user_id=t.conductor_user_id AND m.role='conductor' AND m.is_active
          JOIN users u ON u.id=m.user_id AND u.is_active
          JOIN bus_staff_assignments a ON a.bus_id=b.id AND a.school_id=t.school_id AND a.user_id=t.conductor_user_id
          WHERE t.school_id=$1 AND t.id=$2 AND t.bus_id=$3 AND t.conductor_user_id=$4 AND t.is_active AND ${activeAssignment} FOR UPDATE OF t,b`,
          [schoolId,template,bus,userId]);
        must(assigned);
        if(action==='read'){
          const rows=async table=>(await client.query(`SELECT * FROM ${table} WHERE school_id=$1 AND recording_id=$2 ORDER BY sequence`,[schoolId,recording])).rows;
          return {id:recording,status:session.status,route_id:session.route_id,points:await rows('recording_points'),stops:await rows('recording_stops')};
        }
        if(action==='start'){
          if(!session){
            valid(timestamp(body.point?.captured_at)&&Math.abs(Date.now()-Date.parse(body.point.captured_at))<=30000&&body.point.sequence===1);
            conflict(!await one(client,`SELECT 1 FROM trip_sessions s JOIN trip_templates t ON t.id=s.trip_template_id
              WHERE s.status='ongoing' AND (s.bus_id=$1 OR t.conductor_user_id=$2 OR s.started_by_user_id=$2)`,[bus,userId]));
            session=await one(client,`INSERT INTO route_recordings(school_id,id,trip_template_id,bus_id,conductor_id,status)
              VALUES($1,$2,$3,$4,$5,'recording') ON CONFLICT DO NOTHING RETURNING *`,[schoolId,recording,template,bus,userId]);
          }
          conflict(session&&!session.ended_at&&session.trip_template_id===template&&session.bus_id===bus&&body.point?.sequence===1);
          await append(client,session,[body.point]);
          return {id:recording,status:session.status};
        }
        const {status}=body;
        valid(['recording','interrupted','failed','completed'].includes(status));
        conflict(!session.ended_at||session.status===status||session.status==='pending');
        await append(client,session,body.points);
        await append(client,session,body.stops,true);
        const routeId=status==='completed'?await publish(client,session,body):null;
        if(session.status==='pending'&&!['completed','failed'].includes(status))return {id:recording,status:'pending'};
        if(!session.ended_at||session.status==='pending')await client.query(`UPDATE route_recordings SET status=$3,route_id=$4,
          ended_at=CASE WHEN $3 IN ('failed','completed') THEN clock_timestamp() END,
          failure_reason=CASE WHEN $3='failed' THEN 'device_interruption' END WHERE school_id=$1 AND id=$2`,[schoolId,recording,status,routeId]);
        return {id:recording,status,route_id:routeId};
      });
    };
  }
  route('post','/route-recordings',handle('start'));
  route('get','/route-recordings/:id',handle('read'));
  route('post','/route-recordings/:id/sync',handle('sync'));
}
