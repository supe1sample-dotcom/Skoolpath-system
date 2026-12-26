import test from 'node:test';
import assert from 'node:assert/strict';
import {tsImport} from 'tsx/esm/api';
import * as XLSX from 'xlsx';
const {loadAttendanceExportRows,attendanceWorkbookRows,schoolDate} = await tsImport('../src/utils/attendanceExport.ts',import.meta.url);

test('attendance export reads all pages and workbook preserves columns, IDs and separate legs',async()=>{
  const raw=Array.from({length:251},(_,i)=>({id:String(i),started_at:'2026-12-14T20:00:00Z',
    school_bus_number:'01',class_name:'8',section:'A',full_name:'Student '+i,admission_number:'000'+i,
    trip_type_snapshot:i%2?'drop':'pickup',status:i%2?'deboarded':'boarded',
    boarded_time:i%2?null:'2026-12-14T20:01:00Z',deboarded_time:i%2?'2026-12-14T20:02:00Z':null}));
  const offsets=[];
  const rows=await loadAttendanceExportRows('Asia/Kolkata',async offset=>{
    offsets.push(offset);return raw.slice(offset,offset+200);
  },()=>true);
  assert.deepEqual(offsets,[0,200]);
  assert.equal(rows.length,251);
  assert.equal(rows[0].Date,'2026-12-15');
  assert.equal(schoolDate('2026-12-14T20:00:00Z','America/New_York'),'2026-12-14');
  const sheet=XLSX.utils.json_to_sheet(attendanceWorkbookRows(rows));
  const book=XLSX.utils.book_new();XLSX.utils.book_append_sheet(book,sheet,'Attendance');
  const restored=XLSX.read(XLSX.write(book,{type:'buffer',bookType:'xlsx'}),{type:'buffer'});
  const cells=XLSX.utils.sheet_to_json(restored.Sheets.Attendance);
  assert.equal(cells.length,251);
  assert.deepEqual(Object.keys(cells[0]),['Date','Admission Number','Student Name','Class','Section','Bus Number','Trip Type','Attendance Status','Recorded Time']);
  assert.equal(cells[0]['Admission Number'],'0000');
  assert.equal(cells[1]['Trip Type'],'Drop');
  assert.equal(cells[1]['Attendance Status'],'Deboarded');
});

test('attendance export stops on session changes and deduplicates IDs',async()=>{
  let current=true;
  await assert.rejects(loadAttendanceExportRows('UTC',async()=>{current=false;return [];},()=>current),/session changed/);
  const item={id:'one',started_at:'2026-12-14T00:00:00Z',trip_type_snapshot:'pickup',status:'pending'};
  const rows=await loadAttendanceExportRows('UTC',async()=>[item,item],()=>true);
  assert.equal(rows.length,1);
  const undone=await loadAttendanceExportRows('UTC',async()=>[{...item,recorded_at:'2026-12-14T12:34:56Z'}],()=>true);
  assert.equal(undone[0].Time,'12:34:56');
});
