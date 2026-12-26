import assert from 'node:assert/strict';
import {TEST_DATABASE} from './helpers.js';

// Only for synthetic passenger tests. Recording lifecycle tests use the real endpoints.
export async function recordedFixture(client,template,route,conductor) {
  assert.equal(client.database,TEST_DATABASE);
  const {school_id:school,bus_id:bus,id}=template;
  await client.query('UPDATE trip_templates SET route_id=$2,conductor_user_id=$3 WHERE id=$1',[id,route,conductor]);
  const recording=(await client.query(`INSERT INTO route_recordings(school_id,id,trip_template_id,bus_id,conductor_id,status,route_id,ended_at)
    VALUES($1,gen_random_uuid(),$2,$3,$4,'completed',$5,now()) RETURNING id`,[school,id,bus,conductor,route])).rows[0].id;
  await client.query(`WITH points AS (
    INSERT INTO recording_points(school_id,recording_id,event_id,sequence,captured_at,elapsed_ms,latitude,longitude,accuracy)
    SELECT $1,$2,gen_random_uuid(),rs.stop_sequence,now()+rs.stop_sequence*interval '3 seconds',rs.stop_sequence*3000-3000,s.latitude,s.longitude,5
    FROM route_stops rs JOIN stops s ON s.id=rs.stop_id WHERE rs.route_id=$3 RETURNING *)
    INSERT INTO recording_stops(school_id,recording_id,event_id,sequence,captured_at,point_sequence,name)
    SELECT p.school_id,p.recording_id,gen_random_uuid(),p.sequence,p.captured_at,p.sequence,s.stop_name FROM points p
    JOIN route_stops rs ON rs.route_id=$3 AND rs.stop_sequence=p.sequence JOIN stops s ON s.id=rs.stop_id`,[school,recording,route]);
  return {...template,route_id:route,conductor_user_id:conductor};
}

export async function copyRoute(client,source) {
  assert.equal(client.database,TEST_DATABASE);
  const {id}=(await client.query('INSERT INTO routes(school_id,route_name) SELECT school_id,route_name FROM routes WHERE id=$1 RETURNING id',[source])).rows[0];
  const stops=(await client.query(`INSERT INTO route_stops(school_id,route_id,stop_id,stop_sequence,average_travel_seconds_from_previous_stop)
    SELECT school_id,$2,stop_id,stop_sequence,average_travel_seconds_from_previous_stop FROM route_stops WHERE route_id=$1 ORDER BY stop_sequence RETURNING id`,[source,id])).rows;
  return {id,stops};
}

export async function prepareDemoTrips(client,school,ids) {
  assert.equal(client.database,TEST_DATABASE);
  await client.query("SELECT set_config('app.school_id',$1,true)",[school]);
  const trips=await client.query(`SELECT t.*,a.user_id FROM recorded_templates t JOIN bus_staff_assignments a ON a.bus_id=t.bus_id
    WHERE NOT t.route_recorded AND t.route_id IS NOT NULL AND a.is_active AND t.id=ANY($1::uuid[]) ORDER BY t.trip_type DESC`,[ids]);
  for (const trip of trips.rows) {
    if (trip.trip_type==='pickup') await recordedFixture(client,trip,trip.route_id,trip.user_id);
    else {
      const route=await copyRoute(client,trip.route_id);
      const active=await client.query('UPDATE student_trip_assignments SET is_active=false WHERE trip_template_id=$1 AND is_active RETURNING id',[trip.id]);
      await recordedFixture(client,trip,route.id,trip.user_id);
      await client.query(`UPDATE student_trip_assignments a SET route_id=n.route_id,assigned_route_stop_id=n.id,is_active=true
        FROM route_stops o JOIN route_stops n ON n.stop_id=o.stop_id AND n.route_id=$2
        WHERE a.trip_template_id=$1 AND a.assigned_route_stop_id=o.id AND a.id=ANY($3::uuid[])`,[trip.id,route.id,active.rows.map(a=>a.id)]);
    }
  }
}
