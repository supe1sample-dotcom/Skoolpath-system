import { config } from 'dotenv';
import { resolve } from 'node:path';

const root = resolve(import.meta.dirname, '../..');
config({ path: resolve(root, '.env'), quiet: true });

export function ownerConnection(target) {
  if (!['main', 'test'].includes(target)) throw new Error('Target must be main or test');
  config({ path: resolve(root, '.env.owner'), override: true, quiet: true });
  const host = process.env.DB_OWNER_HOST || process.env.DB_HOST || '127.0.0.1';
  const port = Number(process.env.DB_OWNER_PORT || process.env.DB_PORT || 5432);
  const user = process.env.DB_OWNER_USER || process.env.DB_USER;
  const password = process.env.DB_OWNER_PASSWORD || process.env.DB_PASSWORD;
  const database = target === 'test' ? 'school_bus_tracking_test' : 'school_bus_tracking';
  if (!user || !password || !Number.isInteger(port) || port < 1 || port > 65535) throw new Error('Valid owner credentials and port are required in .env.owner');
  if (user === 'school_bus_app') throw new Error('Owner role cannot be the application role');
  if (!['127.0.0.1', 'localhost', '::1'].includes(host)) throw new Error('Database tools require a local host');
  return { host, port, user, password, database, connectionTimeoutMillis: 5000 };
}
