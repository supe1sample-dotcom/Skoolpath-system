import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { parse } from 'dotenv';
import pg from 'pg';

const projectRoot = resolve(import.meta.dirname, '..');
const appSettings = parse(readFileSync(resolve(projectRoot, '.env')));
const ownerSettings = parse(readFileSync(resolve(projectRoot, '.env.owner')));

export const TEST_DATABASE = 'school_bus_tracking_test';

export function testConfig(settings) {
  const database = process.env.DB_NAME;
  if (database !== TEST_DATABASE) {
    throw new Error(`Refusing integration tests: DB_NAME must explicitly equal ${TEST_DATABASE}`);
  }
  const host = process.env.DB_HOST ?? settings.DB_HOST;
  if (!['127.0.0.1', 'localhost', '::1'].includes(host)) {
    throw new Error('Integration tests require a local PostgreSQL host');
  }
  return {
    host,
    port: Number(process.env.DB_PORT ?? settings.DB_PORT),
    database: TEST_DATABASE,
    user: settings.DB_USER,
    password: settings.DB_PASSWORD,
    connectionTimeoutMillis: 5000,
  };
}

export const appConfig = testConfig(appSettings);
export const ownerConfig = testConfig(ownerSettings);

export async function inRollback(config, work) {
  const client = new pg.Client(config);
  await client.connect();
  try {
    await client.query('BEGIN');
    return await work(client);
  } finally {
    await client.query('ROLLBACK').catch(() => {});
    await client.end();
  }
}

export function randomCode() {
  return `integration_${crypto.randomUUID()}`;
}

export async function requireTables(t, config, names) {
  const client = new pg.Client(config);
  await client.connect();
  try {
    const result = await client.query('SELECT name, to_regclass(name) AS relation FROM unnest($1::text[]) AS name', [names]);
    const missing = result.rows.filter(row => row.relation === null).map(row => row.name);
    if (missing.length) t.skip(`Test database needs migrations for: ${missing.join(', ')}`);
    return missing.length === 0;
  } finally {
    await client.end();
  }
}
