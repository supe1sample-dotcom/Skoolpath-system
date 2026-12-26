import assert from 'node:assert/strict';
import { test } from 'node:test';
import pg from 'pg';
import { appConfig, ownerConfig, inRollback, requireTables } from './helpers.js';

test('membership isolation is enabled, forced, and scoped to the application role', async t => {
  if (!await requireTables(t, ownerConfig, ['school_memberships'])) return;
  await inRollback(ownerConfig, async client => {
    const result = await client.query("SELECT c.relrowsecurity, c.relforcerowsecurity, p.polname, pg_get_expr(p.polqual,p.polrelid) AS polqual, pg_get_expr(p.polwithcheck,p.polrelid) AS polwithcheck FROM pg_class c JOIN pg_policy p ON p.polrelid=c.oid WHERE c.oid='school_memberships'::regclass AND p.polname='school_membership_isolation'");
    assert.equal(result.rows.length, 1);
    assert.equal(result.rows[0].relrowsecurity, true);
    assert.equal(result.rows[0].relforcerowsecurity, true);
    assert.match(result.rows[0].polqual, /app\.school_id/);
    assert.match(result.rows[0].polwithcheck, /app\.school_id/);
  });
});

test('missing school context exposes no memberships and mismatched inserts fail', async t => {
  if (!await requireTables(t, appConfig, ['school_memberships'])) return;
  await inRollback(appConfig, async client => {
    const schoolA = crypto.randomUUID();
    const schoolB = crypto.randomUUID();
    assert.equal((await client.query('SELECT count(*)::int AS total FROM school_memberships')).rows[0].total, 0);
    await client.query("SELECT set_config('app.school_id', $1, true)", [schoolA]);
    await client.query('SAVEPOINT wrong_school');
    await assert.rejects(client.query('INSERT INTO school_memberships(school_id,user_id,role) VALUES ($1,$2,$3)', [schoolB, crypto.randomUUID(), 'parent']), error => error.code === '42501');
    await client.query('ROLLBACK TO SAVEPOINT wrong_school');
  });
});

test('school context does not leak after a transaction on a reused connection', async () => {
  const client = new pg.Client(appConfig);
  await client.connect();
  try {
    await client.query('BEGIN');
    await client.query("SELECT set_config('app.school_id', $1, true)", [crypto.randomUUID()]);
    await client.query('COMMIT');
    const result = await client.query("SELECT current_setting('app.school_id', true) AS school_id");
    assert.ok(!result.rows[0].school_id);
  } finally {
    await client.end();
  }
});
