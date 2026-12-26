import test from 'node:test';
import assert from 'node:assert/strict';
import { tsImport } from 'tsx/esm/api';

const { mapSpreadsheet, previewImport, importModules } = await tsImport('../src/utils/importPreview.ts', import.meta.url);
const { parseSpreadsheetFile } = await tsImport('../src/utils/excel.ts', import.meta.url);
const { submitSpreadsheet } = await tsImport('../src/store/spreadsheetImport.ts', import.meta.url);

const source = {
  students: [{admission_number:'0007'}, {admission_number:null}],
  buses: [{id:'b1', school_bus_number:'Bus 01', registration_number:'A', is_active:true},
          {id:'b2', school_bus_number:'02', registration_number:'B', is_active:true}],
  users: [{id:'c1', display_code:'con-01', full_name:'Ravi', role:'conductor',is_active:true},
          {id:'c2', display_code:'con-02', full_name:'Ravi', role:'conductor',is_active:true}],
  routes: [{id:'r1',route_name:'First', is_active:true},{id:'r2',route_name:'Second',is_active:true}],
  bus_staff_assignments: [{bus_id:'b1', user_id:'c1', is_active:true}],
  trip_templates: [{bus_id:'b1', trip_name:'Bus 01 · Pickup', trip_type:'pickup', conductor_user_id:'c1', route_id:'r1',is_active:true}],
  trip_sessions: [],
};
const preview = (kind, rows, data = source, routes) =>
  previewImport(kind, mapSpreadsheet(kind, rows), data, routes);

test('CSV keeps leading zeroes and phone prefixes with optional assignments', async () => {
  const file = new File(['Admission No.,Student Name,Class,Section,Assigned Trips,Assigned Stops,Phone\n0008,  Mira  , , A,,,+15551231234\n, , , , , , \n, Amir, , , , ,\n'], 'students.csv');
  const rows = preview('students', await parseSpreadsheetFile(file));
  assert.equal(rows.length,2);
  assert.deepEqual(rows[0].payload,{
    admission_number:'0008',full_name:'Mira',class_name:null,section:'A',trip_assignments:[],
    guardian:{guardian_name:null,phone_number:'+15551231234',relationship:'Guardian'}
  });
  assert.equal(rows[1].payload.admission_number,null);
  assert.equal(rows[0].incomplete,true);
  assert.equal(rows[1].incomplete,true);
  assert.ok(importModules.students.columns.includes('Assigned Stops'));
  assert.throws(()=>mapSpreadsheet('students',[{Stop:'Discarded'}]),/matching columns/);
});

test('duplicate checks include historical admissions and in-file duplicates but allow multiple missing admissions', () => {
  const rows = preview('students',['0007','0008','0008','',''].map(adm=>({adm,name:'Lin'})));
  assert.deepEqual(rows.map(row=>!!row.problem), [true,false,true,false,false]);
});

test('trip export headers preserve names and times, applying schedule conflicts only where appropriate',()=>{
  const row={'Trip Name':'Early',Bus:'01',Conductor:'con-01',Type:'Pickup',Time:'07:15'};
  const rows=preview('trips',[row,{...row,'Trip Name':'Late',Time:'08:00'},{...row,Time:''},
    {...row,Time:'24:00'},{...row,Bus:'02'},{...row,Conductor:'con-02'}]);
  assert.equal(rows[0].payload.trip_name,'Early');
  assert.equal(rows[0].payload.scheduled_departure_time,'07:15');
  assert.equal(rows[1].payload.scheduled_departure_time,'08:00');
  assert.equal(rows[2].payload.trip_name,'Early');
  assert.match(rows[3].problem,/HH:mm/);
  for(const r of rows.slice(4))assert.match(r.problem,/departure/);
});

test('trip imports require unambiguous conductors without route selection, reject duplicate templates', () => {
  const row = {'Bus Number':'01','Conductor ID or Name':'con-01',Type:'Drop'};
  const trips = preview('trips', [row,row,{...row,Type:'Pickup'},{...row,Type:'other'},
    {...row,'Conductor ID or Name':'Ravi'}, {...row,'Conductor ID or Name':'con-02'}]);
  assert.deepEqual(trips[0].payload,{bus_id:'b1',trip_type:'drop',conductor_user_id:'c1',trip_name:'Bus 01 · Drop'});
  assert.match(trips[1].problem,/Duplicate/);
  assert.match(trips[2].problem,/Duplicate/);
  assert.match(trips[3].problem,/Pickup/);
  assert.match(trips[4].problem,/Ambiguous/);
  assert.equal(trips[5].payload.conductor_user_id,'c2');
  assert.ok(preview('trips',[row],{...source,trip_templates:[]})[0].payload);
  const single = {...source,users:[source.users[0]]};
  assert.equal(preview('trips',[{...row,'Conductor ID or Name':'ravi'}],single)[0].payload.conductor_user_id,'c1');
});

test('40 unassigned conductors use one request per account including its assignment', async t => {
  const buses = Array.from({length:30}, (_,i)=>({id:'b'+(i+1), school_bus_number:String(i+1), is_active:true}));
  const rows = preview('conductors',Array.from({length:40}, (_,i)=>({
    Name:'Test '+i, Password:'x'.repeat(8), 'Assigned Trips':''
  })), {...source,buses});
  const original = Object.getOwnPropertyDescriptor(globalThis,'sessionStorage');
  Object.defineProperty(globalThis,'sessionStorage',{configurable:true,value:{getItem:()=>JSON.stringify({token:'synthetic'})}});
  t.after(()=>{if(original) Object.defineProperty(globalThis,'sessionStorage',original); else delete globalThis.sessionStorage;});
  const requests = [];
  t.mock.method(globalThis,'fetch',async (url,options)=>{
    requests.push([url,options.method,JSON.parse(options.body).trip_template_ids]);
    return Response.json({});
  });
  let count = 0;
  await submitSpreadsheet('conductors',rows,n=>count=n,new AbortController().signal);
  assert.equal(count,40);
  assert.deepEqual(requests,rows.map((_,i)=>['/api/v1/users','POST',[]]));
});

test('bus and staff imports enforce capacity and assignment checks without email or supplied IDs', () => {
  const bus = {'Bus Number':'03',Registration:'C',Capacity:'30'};
  const buses = preview('buses',[bus,bus,{...bus,Capacity:'0'}]);
  assert.equal(buses[0].payload.capacity,30);
  assert.match(buses[1].problem,/Duplicate/);
  assert.match(buses[2].problem,/capacity/);
  const staff = {Name:'Pat',Password:'x'.repeat(12),Phone:'+15555555667',Email:'unused@example.invalid'};
  const conductor = preview('conductors',[{...staff,Bus:'01'},{...staff,Phone:'+15555555668',Bus:'01'}]);
  assert.deepEqual(conductor[0].payload.trip_template_ids,[]);
  assert.deepEqual(conductor[1].payload.trip_template_ids,[]);
  assert.equal(conductor[1].payload.role,'conductor');
  const fleet = preview('fleetManagers',[staff])[0];
  assert.equal(fleet.payload.role,'fleet_manager');
  assert.equal('email' in fleet.payload,false);
  assert.equal('id' in fleet.payload,false);
});

test('writes use server contracts, batch up to 100 students and stop after a session change',async t=>{
  const original=Object.getOwnPropertyDescriptor(globalThis,'sessionStorage');
  let token='test-only';
  Object.defineProperty(globalThis,'sessionStorage',{configurable:true,value:{getItem:()=>JSON.stringify({token})}});
  t.after(()=>original ? Object.defineProperty(globalThis,'sessionStorage',original) : delete globalThis.sessionStorage);
  const calls=[];
  t.mock.method(globalThis,'fetch',async(path,options)=>{
    const body=JSON.parse(options.body);
    calls.push([path,body]);
    return Response.json({valid:true,imported:body.rows?.length});
  });
  const data=preview('students',Array.from({length:201},(_,n)=>({Name:'Row '+n})));
  const signal=new AbortController().signal;
  await submitSpreadsheet('students',data,()=>{},signal);
  assert.deepEqual(calls.map(([path,body])=>[path,body.rows.length]),[
    ['/api/v1/student-import',100],['/api/v1/student-import',100],['/api/v1/student-import',1]
  ]);
  const trip=preview('trips',[{Bus:'01',Conductor:'con-01',Type:'drop'}]);
  await submitSpreadsheet('trips',trip,()=>{},signal);
  assert.equal(calls.at(-1)[0],'/api/v1/trip-templates');
  await assert.rejects(submitSpreadsheet('students',data,()=>{token='different';},signal),/session changed/);
  assert.equal(calls.length,5);
});

test('staff password and mobile rules', () => {
  for (const n of [0,1,3,4,8,12,13,20]) {
    const Password = 'x'.repeat(n);
    const [row] = preview('conductors',[{Name:'Test', Password}]);
    assert.equal(Boolean(row.problem), n < 4 || n > 12);
  }
  const staff = {Name:'Test',Password:'00!#',Phone:' 9876543210 '};
  const [first,duplicate] = preview('conductors',[staff,{...staff,Phone:'+91 9876543210'}]);
  assert.equal(first.payload.phone_number,'+919876543210');
  assert.equal(first.payload.password,staff.Password);
  assert.match(duplicate.problem,/Duplicate/);
  for (const Phone of ['1234567890','9876','98765432100','+91+919876543210','+919123abc123'])
    assert.match(preview('conductors',[{...staff,Phone}])[0].problem,/mobile/i);
  assert.ok(preview('conductors',[{...staff,Password:' 1234'}])[0].problem);
  assert.equal(preview('fleetManagers',[staff])[0].payload.password,staff.Password);
});

test('XLSX passwords require literal text and skip 1000 formatted blank cells', async () => {
  const xlsx = await import('xlsx');
  const sheet = xlsx.utils.aoa_to_sheet([['Name','Initial Password'],['Num',1234],['Date',new Date(2020,0,1)],['Formula'],['Text','001!']]);
  sheet.B4 = {t:'s',v:'test',f:'"test"'};
  for (let r=6;r<=1005;r++) sheet['B'+r] = {t:'s',v:'',z:'@'};
  sheet['!ref']='A1:B1005';
  const book = xlsx.utils.book_new();
  xlsx.utils.book_append_sheet(book, sheet, 'Import');
  const file = new File([xlsx.write(book,{type:'array',bookType:'xlsx'})], 'import.xlsx');
  const rows = preview('conductors',await parseSpreadsheetFile(file));
  assert.equal(rows.length,4);
  for (const row of rows.slice(0,3)) {
    assert.match(row.problem,/text/i);
    assert.equal(row.payload,undefined);
  }
  assert.equal(rows[3].payload.password,'001!');
});

test('student and staff preserve text credentials', () => {
  for (const key of ['students','conductors','fleetManagers']) {
    assert.equal(importModules[key].columns.filter(c=>c==='Password').length,1);
    assert.equal(importModules[key].columns.at(-1),'Password');
  }
  const profile={'Admission Number':'0009',Class:'5','Student Name':'Test',Parent:'Test Parent',Phone:'9876543210'};
  assert.equal(preview('students',[{...profile,Password:'00#A'}])[0].payload.password,'00#A');
  assert.ok(preview('students',[{...profile,Password:' 00#A'}])[0].problem);
  assert.ok(preview('students',[{...profile,Class:'',Password:'00#A'}])[0].problem);
  assert.equal(preview('students',[profile])[0].payload.password,undefined);
  assert.match(preview('students',[{...profile,'Student Name':'Lin',Password:''}])[0].problem,/at least four/);
});
test('phone-less conductor imports cannot repeat names within a file or existing accounts', () => {
  const row={Name:'Test W1',Password:'00!#'};
  assert.match(preview('conductors',[row,row])[1].problem,/Duplicate/);
  assert.match(preview('conductors',[{...row,Name:'rAvI'}])[0].problem,/Duplicate/);
});

test('two trip stops stay paired and unpublished trips cannot be assigned',()=>{
  const ids=['A','B','C'];
  const data={...source,trip_templates:ids.map(id=>({id,display_code:'T'+id,is_active:true,route_recorded:id!=='C',route_id:id})),
    routes:ids.map(id=>({id,is_active:true})),route_stops:ids.map(id=>({id,route_id:id,stop_id:id,is_active:true})),
    stops:ids.map(id=>({id,stop_name:'Gate '+id}))};
  const row={'Assigned Trips':'TB, TA','Assigned Stops':'Gate B, Gate A'};
  const results=preview('students',[row,{...row,'Assigned Stops':'Gate A, Gate B'},{...row,'Assigned Trips':'TC, TA'}],data);
  assert.deepEqual(results[0].payload.trip_assignments,['B','A'].map(id=>({trip_template_id:id,assigned_route_stop_id:id})));
  assert.match(results[1].problem,/stop/);
  assert.match(results[2].problem,/recording/);
});
