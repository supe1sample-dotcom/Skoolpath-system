import test from 'node:test';
import assert from 'node:assert/strict';
import { tsImport } from 'tsx/esm/api';

const { api, loadSnapshot, schoolEtaLabel } = await tsImport('../src/store/backend.ts', import.meta.url);

test('API masks server errors and distinguishes validation, permissions and network failures', async t => {
  const fetch = t.mock.method(globalThis, 'fetch');
  for (const [status, message] of [[500,/could not complete/], [403,/permission/], [422,/Invalid phone/]]) {
    fetch.mock.mockImplementation(async () => Response.json({error:{message:status === 422 ? 'Invalid phone' : 'sensitive detail'}}, {status}));
    await assert.rejects(api('/users'), {status, message});
  }
  fetch.mock.mockImplementation(async () => { throw new TypeError('Failed to fetch'); });
  await assert.rejects(api('/users'), /connect to the server/);
});

test('dashboard uses school codes for display, preserves relation IDs and separates contact from GPS visibility', async t => {
  const originalSession = Object.getOwnPropertyDescriptor(globalThis, 'sessionStorage');
  const admin = { school_id: 'school', user_id: 'admin', token: 'synthetic' };
  Object.defineProperty(globalThis, 'sessionStorage', {
    configurable: true, value: { getItem: () => JSON.stringify(admin) }
  });
  t.after(() => {
    if (originalSession) Object.defineProperty(globalThis, 'sessionStorage', originalSession);
    else delete globalThis.sessionStorage;
  });

  const snapshot = {
    actor: { userId: admin.user_id, role: 'school_admin' },
    school: { id: admin.school_id, display_code: 'sch-0001', timezone: 'Asia/Kolkata' },
    buses: ['a', 'b', 'c'].map(id => ({ id, school_bus_number: id, is_active: true })),
    bus_live_state: [
      { bus_id: 'a', tracking_active: true, connection_status: 'online', latitude: 10, longitude: 20 },
      { bus_id: 'b', tracking_active: true, connection_status: 'offline' }
    ],
    users: [
      { id: 'admin', full_name: 'Admin' },
      { id: 'conductor', role: 'conductor', display_code: 'con-01' },
      { id: 'parent', role: 'parent', full_name: 'Guardian' }
    ],
    students: [{ id: 'student', is_active: true }],
    parent_student_links: [{ student_id: 'student', parent_user_id: 'parent' }],
    student_trip_assignments: [
      { student_id: 'student', is_active: false },
      { student_id: 'student', is_active: true, trip_template_id: 'template', assigned_route_stop_id: 'link' }
    ],
    trip_templates: [{ id: 'template', is_active: true, bus_id: 'a', display_code: 'trp-001' }],
    stops: [{ id: 'stop', stop_name: 'Main Gate' }],
    route_stops: [{ id: 'link', stop_id: 'stop' }],
    routes: [], notifications: [], bus_staff_assignments: [], attendance: [], trip_sessions: []
  };
  const resources = {
    '/api/v1/me/snapshot': snapshot,
    '/api/v1/school/dashboard-config': { overrides: {} },
    '/api/v1/school/features': {},
    '/api/v1/me/features': {}
  };
  t.mock.method(globalThis, 'fetch', async url => {
    assert.ok(url in resources, 'Unexpected request ' + url);
    return Response.json(resources[url]);
  });
  const data = await loadSnapshot();
  assert.deepEqual(data.buses.map(b => b.status), ['Online', 'Inactive', 'Offline']);
  assert.ok(Number.isNaN(data.buses[0].x));
  assert.equal(data.schoolProfile.school_id, 'school');
  assert.equal(data.schoolProfile.displayCode, 'sch-0001');
  assert.equal(data.conductors[0].displayCode, 'con-01');
  assert.equal(data.trips[0].displayCode, 'trp-001');
  const student = data.students[0];
  assert.equal(student.parent, 'Guardian');
  assert.equal(student.bus, 'a');
  assert.equal(student.stop, 'Main Gate');
  assert.equal(student.assignments[0].assigned_route_stop_id, 'link');
  assert.equal(student.assignments[0].trip_template_id, 'template');
  Object.assign(snapshot.student_trip_assignments[1],{is_active:false,needs_stop:true});
  const pending=(await loadSnapshot()).students[0];
  assert.deepEqual(pending.assignments,[{trip_template_id:'template',assigned_route_stop_id:''}]);
  assert.deepEqual(pending.stopNames,['']);
  resources['/api/v1/me/features']={'liveGps.schoolDashboardLiveMap':true,'schoolDashboard.liveTracking':true};
  const live={...snapshot.bus_live_state[0],id:'a',tracking_available:true,last_location_at:'2026-12-20T10:15:00Z'};
  resources['/api/v1/fleet/live']=[live];
  for (const [availability,label] of [['fresh','3 min'],['stale','GPS stale'],['offline','GPS offline'],['unavailable','—']]) {
    live.school_eta={eta_availability:availability,remaining_seconds:126};
    const bus=(await loadSnapshot()).buses[0];
    assert.equal(schoolEtaLabel(bus,false),label);
    assert.equal(schoolEtaLabel(bus,true),'Offline');
    assert.equal(bus.lastPing,live.last_location_at);
  }
  snapshot.school.id='different-school';
  await assert.rejects(loadSnapshot, /School administrator access required/);
});
