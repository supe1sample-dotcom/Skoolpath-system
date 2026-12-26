import { test } from 'node:test';
import assert from 'node:assert/strict';

// Reference consumer for the connection-local ordering contract.
test('SSE duplicates, late responses and old connections cannot regress state',()=>{
  let generation=0;
  const applied=[];
  function connect() {
    const current=++generation;
    const seen=new Map();
    return (id,value)=>{
      const [sequence,type]=id.split(':');
      if(current!==generation || Number(sequence)<=(seen.get(type)||0)) return;
      seen.set(type,Number(sequence));
      applied.push(value);
    };
  }
  const first=connect();
  first('1:state','initial');
  first('3:state','undo');
  first('3:refresh','roster');
  first('3:state','duplicate');
  first('2:state','late');
  const recovered=connect();
  recovered('1:state','authoritative');
  first('4:state','obsolete');
  assert.deepEqual(applied,['initial','undo','roster','authoritative']);
});
