import assert from 'node:assert/strict';
import { test } from 'node:test';
import pg from 'pg';
import { appConfig, inRollback } from './helpers.js';

async function context(client, school) {
  await client.query("SELECT set_config('app.school_id', $1, true)", [school]);
}

async function fixture(client) {
  const schools = (await client.query("SELECT id,school_code FROM schools WHERE school_code IN ('DEMO-NORTH','DEMO-SOUTH') ORDER BY school_code")).rows;
  assert.equal(schools.length, 2, 'Synthetic schools must exist');
  await context(client, schools[0].id);
  const templates = (await client.query(`SELECT DISTINCT ON (t.bus_id) t.*
    FROM recorded_templates t
    WHERE t.route_recorded AND t.is_active AND NOT EXISTS (
      SELECT 1 FROM trip_sessions s
      WHERE s.school_id=t.school_id AND s.bus_id=t.bus_id AND s.status='ongoing'
    )
    ORDER BY t.bus_id,t.id`)).rows;
  assert.ok(templates.length >= 2);
  const actor = (await client.query("SELECT user_id FROM school_memberships WHERE role='school_admin' AND is_active LIMIT 1")).rows[0].user_id;
  return { schools, templates, actor };
}

async function startTrip(client, template, actor) {
  return (await client.query(`INSERT INTO trip_sessions
    (school_id,trip_template_id,bus_id,route_id,started_by_user_id,trip_name_snapshot,trip_type_snapshot)
    VALUES ($1,$2,$3,$4,$5,$6,$7) RETURNING id`,
  [template.school_id, template.id, template.bus_id, template.route_id, actor, template.trip_name, template.trip_type])).rows[0].id;
}

test('runtime role isolates two populated schools and rejects cross-school foreign keys', async () => {
  await inRollback(appConfig, async client => {
    const { schools } = await fixture(client);
    const north = (await client.query('SELECT id,school_id FROM students')).rows;
    assert.ok(north.length > 0);
    assert.ok(north.every(row => row.school_id === schools[0].id));
    await context(client, schools[1].id);
    const south = (await client.query('SELECT id,school_id FROM students')).rows;
    assert.ok(south.length > 0);
    assert.ok(south.every(row => row.school_id === schools[1].id));
    assert.equal((await client.query('SELECT id FROM students WHERE id=$1', [north[0].id])).rowCount, 0);
    await assert.rejects(client.query(`INSERT INTO student_guardian_contacts
      (school_id,student_id,guardian_name,phone_number,relationship) VALUES ($1,$2,'Synthetic Guardian','+15555550101','guardian')`,
    [schools[1].id, north[0].id]), error => error.code === '23503');
  });
});

test('school context fails closed after commit and rollback through a one-connection pool', async () => {
  const pool = new pg.Pool({ ...appConfig, max: 1 });
  try {
    for (const ending of ['COMMIT', 'ROLLBACK']) {
      const client = await pool.connect();
      let pid;
      try {
        pid = (await client.query('SELECT pg_backend_pid() AS pid')).rows[0].pid;
        await client.query('BEGIN');
        const { schools } = await fixture(client);
        assert.ok((await client.query('SELECT id FROM students WHERE school_id=$1', [schools[0].id])).rowCount > 0);
        await client.query(ending);
      } finally {
        client.release();
      }
      assert.equal((await pool.query('SELECT pg_backend_pid() AS pid')).rows[0].pid, pid);
      assert.equal((await pool.query('SELECT id FROM students')).rowCount, 0);
    }
  } finally { await pool.end(); }
});

test('active-trip uniqueness allows another bus and reuse after completion', async () => {
  await inRollback(appConfig, async client => {
    const { templates, actor } = await fixture(client);
    const first = await startTrip(client, templates[0], actor);
    await client.query('SAVEPOINT duplicate_trip');
    await assert.rejects(startTrip(client, templates[0], actor), error => error.code === '23505' && error.constraint === 'unique_ongoing_trip_per_bus');
    await client.query('ROLLBACK TO SAVEPOINT duplicate_trip');
    await startTrip(client, templates[1], actor);
    await client.query("UPDATE trip_sessions SET status='completed',ended_at=clock_timestamp(),ended_by_user_id=$2 WHERE id=$1", [first, actor]);
    await startTrip(client, templates[0], actor);
  });
});

test('concurrent active-trip inserts serialize and reject the second committed trip', async () => {
  const first = new pg.Client(appConfig);
  const second = new pg.Client(appConfig);
  let tripId;
  let schoolId;
  let actor;
  await first.connect();
  await second.connect();
  try {
    await first.query('BEGIN');
    const data = await fixture(first);
    schoolId = data.schools[0].id;
    actor = data.actor;
    tripId = await startTrip(first, data.templates[0], actor);
    await second.query('BEGIN');
    await context(second, schoolId);
    await second.query("SET LOCAL lock_timeout='5s'");
    const collision = assert.rejects(startTrip(second, data.templates[0], actor), error => error.code === '23505' && error.constraint === 'unique_ongoing_trip_per_bus');
    await first.query('COMMIT');
    await collision;
  } finally {
    await second.query('ROLLBACK').catch(() => {});
    await first.query('ROLLBACK').catch(() => {});
    if (tripId) {
      await first.query('BEGIN');
      await context(first, schoolId);
      await first.query("UPDATE trip_sessions SET status='completed',ended_at=clock_timestamp(),ended_by_user_id=$2 WHERE id=$1", [tripId, actor]);
      await first.query('COMMIT');
    }
    await first.end();
    await second.end();
  }
});

test('attendance events are unique and append-only; invalid status and roster links fail', async () => {
  await inRollback(appConfig, async client => {
    await fixture(client);
    const event = (await client.query('SELECT * FROM attendance_events ORDER BY created_at DESC LIMIT 1')).rows[0];
    assert.ok(event, 'Run the existing API flow suite first');
    for (const statement of ['UPDATE attendance_events SET action_type=action_type WHERE id=$1', 'DELETE FROM attendance_events WHERE id=$1']) {
      await client.query('SAVEPOINT denied');
      await assert.rejects(client.query(statement, [event.id]), error => error.code === '42501');
      await client.query('ROLLBACK TO SAVEPOINT denied');
    }
    await client.query('SAVEPOINT duplicate');
    await assert.rejects(client.query(`INSERT INTO attendance_events
      (school_id,attendance_id,trip_session_id,student_id,performed_by_user_id,client_event_id,action_type,
       previous_status,new_status,previous_version,resulting_version,device_recorded_at)
      VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,now())`,
    [event.school_id,event.attendance_id,event.trip_session_id,event.student_id,event.performed_by_user_id,event.client_event_id,
      event.action_type,event.previous_status,event.new_status,event.previous_version,event.resulting_version]), error => error.code === '23505');
    await client.query('ROLLBACK TO SAVEPOINT duplicate');
    await client.query('SAVEPOINT bad_status');
    await assert.rejects(client.query("UPDATE attendance SET status='invalid',version=version+1 WHERE id=$1", [event.attendance_id]), error => error.code === '23514');
    await client.query('ROLLBACK TO SAVEPOINT bad_status');
    await client.query('SAVEPOINT bad_roster');
    await assert.rejects(client.query(`INSERT INTO attendance(school_id,trip_session_id,student_id,trip_type_snapshot)
      VALUES ($1,$2,gen_random_uuid(),'pickup')`, [event.school_id,event.trip_session_id]), error => error.code === '23503');
    await client.query('ROLLBACK TO SAVEPOINT bad_roster');
    await assert.rejects(client.query("UPDATE attendance SET version=version+1 WHERE id=$1", [event.attendance_id]).then(() => client.query('SET CONSTRAINTS ALL IMMEDIATE')), /matching event/);
  });
});

test('authentication sessions fail closed and lookup reveals only authorized identity columns', async () => {
  await inRollback(appConfig, async client => {
    assert.equal((await client.query('SELECT * FROM auth_sessions')).rowCount, 0);
    assert.equal((await client.query('SELECT * FROM device_tokens')).rowCount, 0);
    assert.equal((await client.query('SELECT * FROM otp_challenges')).rowCount, 0);
    const result = await client.query('SELECT * FROM lookup_api_session($1)', ['nonexistent-synthetic-digest']);
    assert.equal(result.rowCount, 0);
    assert.deepEqual(result.fields.map(field => field.name), ['session_id', 'session_user_id', 'session_school_id']);
    const permissions = (await client.query(`SELECT
      has_function_privilege('public','lookup_api_session(text)','EXECUTE') AS public_execute,
      has_schema_privilege(current_user,'public','CREATE') AS schema_create`)).rows[0];
    assert.deepEqual(permissions, { public_execute: false, schema_create: false });
  });
});
