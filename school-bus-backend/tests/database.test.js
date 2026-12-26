import assert from 'node:assert/strict';
import { test, after } from 'node:test';
import pg from 'pg';
import { appConfig, TEST_DATABASE } from './helpers.js';

// The backend reads environment variables on import, so set them before importing it.
Object.assign(process.env, {
  DB_HOST: appConfig.host,
  DB_PORT: String(appConfig.port),
  DB_NAME: TEST_DATABASE,
  DB_USER: appConfig.user,
  DB_PASSWORD: appConfig.password,
});
const { app } = await import('../src/app.js');
const { pool } = await import('../src/config/database.js');
after(async () => pool.end());

test('application pool connects to the isolated test database', async () => {
  const result = await pool.query('SELECT current_database() AS name, current_user AS role');
  assert.equal(result.rows[0].name, TEST_DATABASE);
  assert.equal(result.rows[0].role, appConfig.user);
  const [first, second] = await Promise.all([pool.query('SELECT 1 AS ok'), pool.query('SELECT 2 AS ok')]);
  assert.equal(first.rows[0].ok, 1);
  assert.equal(second.rows[0].ok, 2);
});

test('invalid credentials are rejected', async () => {
  const client = new pg.Client({ ...appConfig, password: `invalid_${crypto.randomUUID()}` });
  await assert.rejects(client.connect());
  await client.end().catch(() => {});
});

test('health endpoints report server and database without secrets', async () => {
  const server = app.listen(0, '127.0.0.1');
  try {
    await new Promise(resolve => server.once('listening', resolve));
    const address = server.address();
    for (const route of ['/health', '/health/database']) {
      const response = await fetch(`http://127.0.0.1:${address.port}${route}`);
      assert.equal(response.status, 200);
      const body = await response.json();
      assert.equal(body.status, 'ok');
      assert.ok(!JSON.stringify(body).includes(appConfig.password));
    }
  } finally {
    await new Promise(resolve => server.close(resolve));
  }
});

test('application role cannot create schema or roles', async () => {
  const role = await pool.query('SELECT rolsuper, rolcreatedb, rolcreaterole, rolbypassrls FROM pg_roles WHERE rolname = current_user');
  assert.deepEqual(Object.values(role.rows[0]), [false, false, false, false]);
  await assert.rejects(pool.query('CREATE TABLE integration_forbidden(id int)'), error => error.code === '42501');
});
