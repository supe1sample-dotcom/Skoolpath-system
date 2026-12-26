import assert from 'node:assert/strict';
import { test, after } from 'node:test';
import { createHash, randomUUID } from 'node:crypto';
import pg from 'pg';
import { appConfig, ownerConfig, TEST_DATABASE } from './helpers.js';

Object.assign(process.env, { DB_HOST: appConfig.host, DB_PORT: String(appConfig.port), DB_NAME: TEST_DATABASE, DB_USER: appConfig.user, DB_PASSWORD: appConfig.password });
const { app } = await import('../src/app.js');
const { pool } = await import('../src/config/database.js');
const { passwordHash } = await import('../src/api.js');
after(async () => pool.end());

test('authenticated trip, attendance, GPS and cross-school isolation', async () => {
  const password = `Test-${randomUUID()}`;
  const email = 'demo.person1@example.invalid';
  await pool.query('UPDATE users SET password_hash=$1 WHERE email=$2', [passwordHash(password), email]);
  await pool.query('UPDATE users SET password_hash=$1 WHERE email=$2', [passwordHash(password), 'demo.person2@example.invalid']);
  const server = app.listen(0, '127.0.0.1');
  await new Promise(resolve => server.once('listening', resolve));
  const base = `http://127.0.0.1:${server.address().port}/api/v1`;
  const call = async (path, method = 'GET', body, token) => {
    const response = await fetch(base + path, { method, headers: { ...(token ? { authorization: `Bearer ${token}` } : {}), 'content-type': 'application/json' }, body: body ? JSON.stringify(body) : undefined });
    return [response.status, await response.json()];
  };
  try {
    const [loginStatus, login] = await call('/auth/login', 'POST', { email, password, school_code: 'DEMO-NORTH', device_id: 'test' });
    assert.equal(loginStatus, 200, JSON.stringify(login));
    const token = login.token;
    const [templatesStatus, allTemplates] = await call('/me/trip-templates', 'GET', null, token);
    const templates=allTemplates.filter(t=>t.route_recorded&&t.trip_name.startsWith('Demo '));
    assert.equal(templatesStatus, 200);
    assert.ok(templates.length);
    app.locals.stopping=true;
    try {
      const [blocked]=await call('/trips','POST',{trip_template_id:templates[0].id},token);
      assert.equal(blocked,503);
    } finally { delete app.locals.stopping; }
    const [startStatus, trip] = await call('/trips', 'POST', { trip_template_id: templates[0].id }, token);
    assert.equal(startStatus, 200, JSON.stringify(trip));
    const [duplicateStatus] = await call('/trips', 'POST', { trip_template_id: templates[0].id }, token);
    assert.equal(duplicateStatus, 409);
    const [rosterStatus, roster] = await call(`/trips/${trip.id}/roster`, 'GET', null, token);
    assert.equal(rosterStatus, 200);
    assert.ok(roster.length);
    const [southStatus, south] = await call('/auth/login', 'POST', { email: 'demo.person2@example.invalid', password, school_code: 'DEMO-SOUTH', device_id: 'test' });
    assert.equal(southStatus, 200, JSON.stringify(south));
    const [isolatedStatus, isolatedRoster] = await call(`/trips/${trip.id}/roster`, 'GET', null, south.token);
    assert.equal(isolatedStatus, 200);
    assert.equal(isolatedRoster.length, 0);
    assert.equal((await call(`/trips/${trip.id}/end`, 'POST', {}, south.token))[0], 404);
    const event = { student_id: roster[0].student_id, client_event_id: randomUUID(), expected_version: 0, device_recorded_at: new Date().toISOString(), action: trip.trip_type_snapshot === 'pickup' ? 'mark_boarded' : 'mark_deboarded' };
    const [markStatus, marked] = await call(`/trips/${trip.id}/attendance-events`, 'POST', event, token);
    assert.equal(markStatus, 200, JSON.stringify(marked));
    const [retryStatus, retry] = await call(`/trips/${trip.id}/attendance-events`, 'POST', event, token);
    assert.equal(retryStatus, 200);
    assert.equal(retry.duplicate, true);
    const location = { client_location_id: randomUUID(), latitude: 12.91, longitude: 77.51, device_recorded_at: new Date().toISOString() };
    const [locationStatus, located] = await call(`/trips/${trip.id}/locations`, 'POST', location, token);
    assert.equal(locationStatus, 200, JSON.stringify(located));
    const [endStatus] = await call(`/trips/${trip.id}/end`, 'POST', {}, token);
    assert.equal(endStatus, 200);
  } finally { await new Promise(resolve => server.close(resolve)); }
});

test('disabled identity and membership invalidate sessions and login is throttled', async () => {
  const owner = new pg.Client(ownerConfig);
  await owner.connect();
  const email = 'demo.person1@example.invalid';
  const password = `Test-${randomUUID()}`;
  const { rows: [user] } = await owner.query('SELECT id,password_hash FROM users WHERE email=$1', [email]);
  const server = app.listen(0, '127.0.0.1');
  await new Promise(resolve => server.once('listening', resolve));
  const base = `http://127.0.0.1:${server.address().port}/api/v1`;
  const login = (credentials = {}) => fetch(base + '/auth/login', {
    method: 'POST', headers: { 'content-type': 'application/json' },
    body: JSON.stringify({ email, password, school_code: 'DEMO-NORTH', device_id: 'security-test', ...credentials }),
  });
  const me = token => fetch(base + '/me', { headers: token ? { authorization: `Bearer ${token}` } : {} });
  let membership;
  try {
    await owner.query('UPDATE users SET password_hash=$2 WHERE id=$1', [user.id,passwordHash(password)]);
    assert.equal((await me()).status,401);
    assert.equal((await me('invalid')).status,401);
    const response = await login();
    assert.equal(response.status,200);
    const session = await response.json();
    const identity = await (await me(session.token)).json();
    const { rows: [stored] } = await owner.query('SELECT refresh_token_hash FROM auth_sessions WHERE id=$1',[identity.sessionId]);
    assert.equal(Buffer.from(session.token,'base64url').length,32);
    assert.equal(stored.refresh_token_hash,createHash('sha256').update(session.token).digest('hex'));
    await owner.query('UPDATE schools SET is_active=false WHERE id=$1',[session.school_id]);
    try {
      assert.equal((await me(session.token)).status,401);
      assert.equal((await login()).status,401);
    } finally {
      await owner.query('UPDATE schools SET is_active=true WHERE id=$1',[session.school_id]);
    }
    await owner.query('UPDATE users SET is_active=false WHERE id=$1', [user.id]);
    assert.equal((await me(session.token)).status,401);
    const disabled = await login();
    assert.equal(disabled.status,401);
    await owner.query('UPDATE users SET is_active=true WHERE id=$1', [user.id]);
    membership = await owner.query('UPDATE school_memberships SET is_active=false WHERE user_id=$1 AND school_id=$2 AND is_active RETURNING role', [user.id,session.school_id]);
    assert.ok(membership.rowCount);
    assert.equal((await me(session.token)).status,401);
    const inactive = await login();
    assert.equal(inactive.status,401);
    const unknown = await login({email:'absent@example.invalid'});
    assert.equal(unknown.status,401);
    assert.deepEqual(await disabled.json(),await inactive.json());
    assert.deepEqual(await login({email:''}).then(async r => [r.status,(await r.json()).error.code]),[400,'INVALID_INPUT']);
    let status;
    for (let attempt = 0; attempt < 11 && status !== 429; attempt++) {
      const result = await login({email:'absent@example.invalid'});
      status = result.status;
      await result.json();
    }
    assert.equal(status,429);
  } finally {
    await owner.query('UPDATE users SET is_active=true,password_hash=$2 WHERE id=$1',[user.id,user.password_hash]);
    if (membership) {
      const roles = membership.rows.map(row=>row.role);
      await owner.query('UPDATE school_memberships SET is_active=true WHERE user_id=$1 AND role=ANY($2::text[]) AND school_id=(SELECT id FROM schools WHERE school_code=$3)',[user.id,roles,'DEMO-NORTH']);
    }
    await owner.end();
    await new Promise(resolve=>server.close(resolve));
  }
});
