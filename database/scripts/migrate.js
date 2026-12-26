import { Client } from 'pg';
import { createHash } from 'node:crypto';
import { readdir, readFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { ownerConnection } from '../../src/config/env.js';

const target = process.argv[2];
const client = new Client(ownerConnection(target));
const directory = resolve(import.meta.dirname, '../migrations');
let locked = false;

try {
  await client.connect();
  const identity = await client.query('SELECT current_database() AS database, current_user AS role');
  if (identity.rows[0].database !== client.database || identity.rows[0].role !== client.user) {
    throw new Error('Connected database or role differs from selected owner target');
  }
  await client.query('SELECT pg_advisory_lock(745310, 1)');
  locked = true;
  await client.query(`CREATE TABLE IF NOT EXISTS schema_migrations (
    filename text PRIMARY KEY,
    checksum text NOT NULL,
    applied_at timestamptz NOT NULL DEFAULT now()
  )`);
  const files = (await readdir(directory)).filter((name) => /^\d+_[\w-]+\.sql$/.test(name)).sort();
  const applied = await client.query('SELECT filename, checksum FROM schema_migrations');
  const history = new Map(applied.rows.map((row) => [row.filename, row.checksum]));
  for (const name of files) {
    const sql = await readFile(resolve(directory, name), 'utf8');
    const checksum = createHash('sha256').update(sql).digest('hex');
    if (history.has(name)) {
      if (history.get(name) !== checksum) throw new Error(`Applied migration changed: ${name}`);
      console.log(`Already applied ${name}`);
      continue;
    }
    await client.query('BEGIN');
    try {
      await client.query(sql);
      await client.query('INSERT INTO schema_migrations (filename, checksum) VALUES ($1, $2)', [name, checksum]);
      await client.query('COMMIT');
      console.log(`Applied ${name} to ${client.database}`);
    } catch (error) {
      await client.query('ROLLBACK');
      throw new Error(`Migration ${name} failed: ${error.message}`, { cause: error });
    }
  }
  for (const name of history.keys()) if (!files.includes(name)) throw new Error(`Applied migration file missing: ${name}`);
} catch (error) {
  console.error(error.message);
  process.exitCode = 1;
} finally {
  if (locked) await client.query('SELECT pg_advisory_unlock(745310, 1)');
  await client.end();
}
