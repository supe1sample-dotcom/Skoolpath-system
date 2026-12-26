import { test } from 'node:test';
import assert from 'node:assert/strict';
import { tsImport } from 'tsx/esm/api';

const { tripWrite } = await tsImport('../src/store/management.ts', import.meta.url);
test('create and edit without writing route IDs', async t => {
  const data = { trip_templates: [], buses: [{id:'bus', school_bus_number:'B', is_active:true}],
    routes: [{id:'route', route_name:'North', is_active:true}] };
  const trip = {bus:'B', name:'Morning', type:'Pickup', route:''};
  const calls = [];
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    calls.push([url, options.method, JSON.parse(options.body)]);
    return Response.json({id:'draft'});
  });
  await tripWrite(data, trip);
  const body = {trip_name:'Morning', trip_type:'pickup', bus_id:'bus', conductor_user_id:null};
  assert.deepEqual(calls[0], ['/api/v1/trip-templates','POST',body]);
  await tripWrite(data, {...trip, id:'draft', route:'North'});
  assert.deepEqual(calls[1], ['/api/v1/trip-templates/draft','PATCH',body]);
  data.trip_templates = [{id:'draft', scheduled_departure_time:'08:15:45'}];
  await tripWrite(data, {...trip, id:'draft', route:'North', scheduledTime:'08:15'});
  assert.equal('scheduled_departure_time' in calls[2][2], false);
  await tripWrite(data, {...trip, id:'draft', route:'North', scheduledTime:'08:30'});
  assert.equal(calls[3][2].scheduled_departure_time, '08:30');

});
