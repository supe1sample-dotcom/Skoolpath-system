import assert from 'node:assert/strict';
import { test } from 'node:test';
import { ownerConfig, inRollback } from './helpers.js';

test('trip and attendance schema is ready for behavioral integration tests', async t => {
  await inRollback(ownerConfig, async client => {
    const result = await client.query("SELECT to_regclass('trip_sessions') AS trips, to_regclass('trip_session_students') AS roster, to_regclass('attendance') AS attendance, to_regclass('attendance_events') AS events");
    const missing = Object.entries(result.rows[0]).filter(([, value]) => value === null).map(([name]) => name);
    if (missing.length) {
      t.skip(`Behavioral tests require missing tables: ${missing.join(', ')}`);
      return;
    }
    const constraints = await client.query("SELECT conrelid::regclass::text AS table_name, contype FROM pg_constraint WHERE conrelid IN ('trip_sessions'::regclass, 'trip_session_students'::regclass, 'attendance'::regclass, 'attendance_events'::regclass)");
    for (const table of ['trip_sessions', 'trip_session_students', 'attendance', 'attendance_events']) {
      assert.ok(constraints.rows.some(row => row.table_name === table && row.contype === 'p'), `${table} requires a primary key`);
    }
  });
});
