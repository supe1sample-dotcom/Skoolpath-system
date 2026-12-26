import test from 'node:test';
import assert from 'node:assert/strict';
import {dailyAttendance} from '../src/store/dailyAttendance.ts';

const sessions = ['pickup', 'drop'].map((type, index) => ({
  id: type, trip_type_snapshot: type, status: 'completed',
  started_at: index ? '2026-12-14T05:40:00Z' : '2026-12-14T04:42:00Z', bus_id: 'b'
}));
const entries = Array.from({length: 10}, (_, index) => ({
  id: String(index), student_id: String(index % 5),
  trip_session_id: index < 5 ? 'pickup' : 'drop',
  ...([1, 2].includes(index % 5) ? {status: 'absent', absent_time: '2026-12-14T05:05:00Z'}
    : index < 5 ? {status: 'boarded', boarded_time: '2026-12-14T05:16:35Z'}
    : {status: 'deboarded', deboarded_time: '2026-12-14T05:47:57Z'})
}));
const project = (rows = entries, trips = sessions) => dailyAttendance(rows, trips, 'Asia/Kolkata');

test('completed legs share a read-only daily row', () => {
  const rows = project();
  assert.equal(rows.length, 5);
  assert.ok(rows.every(row => !row.editableLeg));
  assert.equal(rows.filter(row => row.drop === 'deboarded').length, 3);
  assert.equal(rows[0].pickupTime, '10:46 AM');
  assert.equal(rows[0].dropTime, '11:17 AM');
});
test('morning absence hides the drop even when the recorded statuses conflict', () => {
  const copy = structuredClone(entries);
  copy[6] = {...entries[5], student_id: '1'};
  const row = project(copy)[1];
  assert.equal(row.status, 'Absent');
  assert.equal(row.drop, undefined);
  assert.equal(row.dropTime, '');
  assert.equal(copy[6].status, 'deboarded');
});
test('only the pending active leg is editable and duplicate active sessions block edits', () => {
  const copy = structuredClone(entries);
  copy[5] = {...copy[5], status: 'pending', deboarded_time: undefined};
  const trips = structuredClone(sessions);
  trips[1].status = 'ongoing';
  assert.equal(project(copy, trips)[0].editableLeg, 'drop');
  trips[0].status = 'ongoing';
  assert.equal(project(copy, trips)[0].editableLeg, undefined);
});
test('split days at school midnight', () => {
  const trips = structuredClone(sessions);
  trips[1].started_at = '2026-12-14T19:00:00Z';
  assert.equal(project(entries, trips).length, 10);
});
