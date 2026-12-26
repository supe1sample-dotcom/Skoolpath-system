import {test} from 'node:test';
import assert from 'node:assert/strict';
import {estimate} from '../src/modules/eta/engine.js';

const stop=(i,duration=240)=>({route_stop_id:i,status:i?'upcoming':'arrived',
  latitude:0,longitude:i/100,average_travel_seconds_from_previous_stop:duration});
const input={latitude:0,longitude:0.005,accuracy_meters:3,stops:[stop(0),stop(1),stop(2),stop(3,180)]};
test('ordered averages, half segment, stationary fallback and missing inputs',()=>{
  const base=Date.parse('2026-12-12T07:30:00Z');
  for(const trip_type_snapshot of ['pickup','drop']){
    const result=estimate({...input,trip_type_snapshot});
    assert.deepEqual(result.map(s=>new Date(base+s.seconds*1000).toISOString().slice(11,16)),['07:32','07:36','07:39']);
    assert.deepEqual(result.map(s=>s.id),[1,2,3]);
  }
  const stationary={...input,latitude:1,speed_kmh:0,stops:[stop(0),stop(1),stop(2),stop(3)]};
  assert.deepEqual(estimate(stationary).map(s=>s.seconds),[240,480,720]);
  assert.deepEqual(estimate({...input,stops:null}),[]);
  for(const d of [null,0]) assert.deepEqual(estimate({...input,stops:[stop(1),stop(2,d),stop(3)]}).map(s=>s.seconds),[240,null,null]);
});
test('only the next unambiguous stop can advance, including after jitter',()=>{
  const fix={...input,longitude:0.01};
  assert.equal(estimate(fix)[0].quality,'reached');
  assert.equal(estimate({...fix,accuracy_meters:80})[0].quality,'fallback');
  const near={...stop(2),longitude:0.0101};
  assert.equal(estimate({...fix,stops:[stop(1),near]})[0].quality,'ambiguous');
  assert.equal(estimate({...fix,stops:[{...stop(1),status:'arrived'},near]})[0].quality,'ambiguous');
  assert.ok(estimate({...fix,longitude:0.02}).every(s=>s.quality==='possible_skip' && s.seconds===null));
});
import {observations,matchPoint} from '../src/modules/eta/learning.js';

test('learning uses continuous passenger fixes, rejects gaps, jumps and ambiguous crossings',()=>{
  const points=[0,1,2].map(sequence=>({sequence:sequence+1,latitude:0,longitude:sequence*.001}));
  const fixes=points.map((p,i)=>({...p,device_recorded_at:new Date(i*20000),accuracy_meters:4}));
  assert.deepEqual(observations(fixes,points,60000),[[0,40],[1,40],[2,20]]);
  assert.deepEqual(observations(fixes,points,15000),[]);
  assert.deepEqual(observations([fixes[0],{...fixes[1],latitude:1},fixes[2]],points,60000),[]);
  assert.deepEqual(observations([fixes[0],{...fixes[1],latitude:.002},fixes[2]],points,60000),[]);
  assert.deepEqual(observations(fixes,[],60000),[[0,40]]);
  assert.deepEqual(observations(fixes,points,90000,new Date(-60000)),[[1,40],[2,20]]);
  assert.deepEqual(observations(fixes,points,90000,new Date(-4000)),[[0,44],[1,40],[2,20]]);
  assert.deepEqual(observations([fixes[0],fixes[0],fixes[2]],points,60000),[]);
  assert.equal(matchPoint(fixes[0],[...points,{...points[0],sequence:100}]),null);
  assert.equal(matchPoint({...fixes[0],accuracy_meters:80},points),null);
  assert.deepEqual(estimate({...input,checkpointSeconds:17}).map(s=>s.seconds),[17,257,437]);
});
