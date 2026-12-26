import assert from 'node:assert/strict';
import {test} from 'node:test';
import {createServer} from 'node:http';
import {roadPreview,attachGeometry} from '../src/modules/snapshot/geometry.js';
import {visibleMapRoutes,filterOperational} from '../src/features.js';

test('disabled sibling does not grant a route or receive telemetry',()=>{
  const actor={role:'parent'};
  const policy={overrides:{student:{b:{liveTracking:false}}}};
  const templates=['a','b'].map(id=>({id,route_id:id,is_active:true}));
  const assignments=templates.map(({id})=>({student_id:id,trip_template_id:id,is_active:true}));
  assert.deepEqual([...visibleMapRoutes(actor,policy,templates,templates,assignments)],['a']);
  const events=filterOperational({actor},'/events',[{student_id:'b',latitude:1,heading:2,speed_kmh:3,accuracy_meters:4}],policy);
  for(const field of ['latitude','heading','speed_kmh','accuracy_meters'])assert.equal(events[0][field],null);
});

test('local road preview respects ordered stops, caches and invalidates on change',async t=>{
  process.env.OSRM_TIMEOUT_MS='5000';
  process.env.OSRM_CACHE_VERSION=String(Date.now());
  let requests=0;
  const server=createServer((req,res)=>{
    requests++;
    const coordinates=req.url.split('?')[0].split('/').pop().split(';').map(pair=>pair.split(',').map(Number));
    assert.equal(new URL(req.url,'http://127.0.0.1').searchParams.get('radiuses'),coordinates.map(()=>100).join(';'));
    if(coordinates[0][0]===0){res.writeHead(400);res.end('{"code":"NoSegment"}');return;}
    res.end(JSON.stringify({code:'Ok',routes:[{geometry:{type:'LineString',coordinates},distance:123}]}));
  });
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  t.after(()=>server.close());
  const url='http://127.0.0.1:'+server.address().port;
  const points=[[100,10],[102,12],[101,11]];
  const preview=()=>roadPreview('school:route',points,url);
  assert.deepEqual((await preview()).geometry.coordinates,points);
  assert.equal((await preview()).distance_m,123);
  assert.equal(requests,1);
  points.reverse();
  assert.deepEqual((await preview()).geometry.coordinates,points);
  assert.equal(requests,2);
  process.env.OSRM_URL=url;
  const routes=[{id:'recorded'},{id:'preview'}];
  const client={query:async()=>({rows:[{route_id:'recorded',latitude:'10',longitude:'20'},{route_id:'recorded',latitude:'11',longitude:'20'}]})};
  const stops=[{id:'a',latitude:'15',longitude:'20'},{id:'b',latitude:'10',longitude:'30'}];
  const links=stops.map((s,i)=>({route_id:'preview',stop_id:s.id,stop_sequence:2-i}));
  await attachGeometry(client,'test',routes,stops,links);
  assert.deepEqual(routes[0].geometry.coordinates,[[20,10],[20,11]]);
  assert.equal(routes[0].distance_m,111195);
  assert.deepEqual(routes[1].geometry.coordinates,[[30,10],[20,15]]);
  assert.equal(requests,3);
  process.env.OSRM_CACHE_VERSION='updated';
  await attachGeometry(client,'test',routes,stops,links);
  assert.equal(requests,4);
  assert.equal(await roadPreview('other',[[181,1],[0,0]],url),null);
  assert.equal(await roadPreview('other',points,'https://example.invalid'),null);
  assert.equal(requests,4);
  assert.equal(await roadPreview('other',[[0,0],[1,1]],url),null);
  assert.equal(requests,5);
});
