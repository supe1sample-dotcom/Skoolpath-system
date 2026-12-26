import test from 'node:test';
import assert from 'node:assert/strict';
import { tsImport } from 'tsx/esm/api';
const {point, routeCoordinates} = await tsImport('../src/components/mapData.ts', import.meta.url);
test('geographical markers preserve zero, use longitude first and reject missing/out-of-range data', () => {
  assert.deepEqual(point({latitude:0,longitude:'123.5'}),[123.5,0]);
  for(const latitude of [null, '', ' ', undefined, 91, false, NaN]) assert.equal(point({latitude,longitude:12}),null);
  assert.equal(point({latitude:12,longitude:-181}),null);
});
test('never draw an invented segment across a bad fix', () => {
  const coordinates=[[80,23],[81,24]];
  assert.deepEqual(routeCoordinates({type:'LineString',coordinates}),coordinates);
  assert.deepEqual(routeCoordinates({type:'LineString',coordinates:[...coordinates,[0,999]]}),[]);
  assert.deepEqual(routeCoordinates(null),[]);
});
