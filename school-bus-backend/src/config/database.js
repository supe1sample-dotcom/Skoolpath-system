import 'dotenv/config';
import pg from 'pg';
import { config } from 'dotenv';
import { resolve } from 'node:path';

config({ path: resolve(import.meta.dirname, '../../.env'), quiet: true });

const { Pool } = pg;
const required = ['DB_HOST', 'DB_PORT', 'DB_NAME', 'DB_USER', 'DB_PASSWORD'];
export const databaseConfigured = required.every((key) => Boolean(process.env[key]));

if (!databaseConfigured && process.env.NODE_ENV === 'production') {
  throw new Error('Database settings are required in production');
}

export const pool = databaseConfigured ? new Pool({
  host: process.env.DB_HOST,
  port: Number(process.env.DB_PORT),
  database: process.env.DB_NAME,
  user: process.env.DB_USER,
  password: process.env.DB_PASSWORD,
  max: Number(process.env.DB_POOL_MAX || 10),
  connectionTimeoutMillis: 5000,
  idleTimeoutMillis: 30000,
}) : null;

pool?.on('error', error => console.error('Database connection closed',error.code ?? error.name));

export async function transaction(work, consistentRead=false) {
  if (!pool) throw new Error('Database is not configured');
  const client = await pool.connect();
  try {
    await client.query(consistentRead?'BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY':'BEGIN');
    const result = await work(client);
    await client.query('COMMIT');
    return result;
  } catch (error) {
    await client.query('ROLLBACK');
    throw error;
  } finally {
    client.release();
  }
}

export async function schoolTransaction(schoolId, userId, work, consistentRead=false) {
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(schoolId)) {
    throw new Error('Invalid school identifier');
  }
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(userId)) {
    throw new Error('Invalid user identifier');
  }
  return transaction(async (client) => {
    await client.query('SELECT pg_advisory_xact_lock_shared(hashtextextended($1,0))', [schoolId]);
    await client.query("SELECT set_config('app.school_id', $1, true), set_config('app.user_id', $2, true)", [schoolId, userId]);
    return work(client);
  },consistentRead);
}
