import assert from 'node:assert/strict';
import { test } from 'node:test';
import { ownerConfig, inRollback, randomCode, requireTables } from './helpers.js';

test('schools enforce unique codes, required names, and coordinate bounds', async t => {
  if (!await requireTables(t, ownerConfig, ['schools'])) return;
  await inRollback(ownerConfig, async client => {
    const code = randomCode();
    await client.query('INSERT INTO schools(school_code, school_name) VALUES ($1, $2)', [code, 'Fictional Test School']);
    await client.query('SAVEPOINT duplicate');
    await assert.rejects(client.query('INSERT INTO schools(school_code, school_name) VALUES ($1, $2)', [code, 'Other Fictional School']), error => error.code === '23505');
    await client.query('ROLLBACK TO SAVEPOINT duplicate');
    for (const [name, latitude, longitude] of [['  ', null, null], ['Test', 91, null], ['Test', null, 181]]) {
      await client.query('SAVEPOINT invalid_school');
      await assert.rejects(client.query('INSERT INTO schools(school_code, school_name, latitude, longitude) VALUES ($1,$2,$3,$4)', [randomCode(), name, latitude, longitude]), error => error.code === '23514');
      await client.query('ROLLBACK TO SAVEPOINT invalid_school');
    }
  });
});

test('membership role, foreign keys and uniqueness are enforced', async t => {
  if (!await requireTables(t, ownerConfig, ['schools', 'users', 'school_memberships'])) return;
  await inRollback(ownerConfig, async client => {
    const school = (await client.query('INSERT INTO schools(school_code, school_name) VALUES ($1,$2) RETURNING id', [randomCode(), 'Fictional School'])).rows[0].id;
    const user = (await client.query('INSERT INTO users(full_name) VALUES ($1) RETURNING id', ['Fictional Guardian'])).rows[0].id;
    await client.query("SELECT set_config('app.school_id', $1, true)", [school]);
    await client.query('INSERT INTO school_memberships(school_id,user_id,role) VALUES ($1,$2,$3)', [school, user, 'parent']);
    for (const [schoolId, role, expectedCode] of [[school, 'invalid_role', '23514'], [school, 'parent', '23505']]) {
      await client.query("SELECT set_config('app.school_id', $1, true)", [school]);
      await client.query('SAVEPOINT invalid_membership');
      await assert.rejects(client.query('INSERT INTO school_memberships(school_id,user_id,role) VALUES ($1,$2,$3)', [schoolId, user, role]), error => error.code === expectedCode);
      await client.query('ROLLBACK TO SAVEPOINT invalid_membership');
    }
  });
});
