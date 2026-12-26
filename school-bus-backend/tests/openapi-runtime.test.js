import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { app } from '../src/app.js';
import { api } from '../src/api.js';
import {pool} from '../src/config/database.js';

test('OpenAPI and runtime methods and paths match exactly',async()=>{
  try {
    const {paths}=JSON.parse(readFileSync('docs/contracts/openapi.yaml'));
    const declared=Object.entries(paths).flatMap(([path,methods])=>Object.keys(methods).map(m=>m+' '+path)).sort();
    const actual=api.stack.filter(layer=>layer.route).flatMap(({route})=>Object.keys(route.methods).map(m=>
      m+' /api/v1'+route.path.replace(/:(\w+)/g,'{$1}'))).sort();
    const root=(app.router??app._router).stack.filter(layer=>layer.route).flatMap(({route})=>
      Object.keys(route.methods).map(m=>m+" "+route.path));
    assert.deepEqual([...actual,...root].sort(),declared);
  }finally{await pool?.end()}
});

