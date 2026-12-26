import { spawn } from 'node:child_process';
import { mkdir, stat } from 'node:fs/promises';
import { resolve } from 'node:path';
import { ownerConnection } from '../../src/config/env.js';

const connection = ownerConnection('main');
const outputDirectory = resolve(import.meta.dirname, '../../backups');
const stamp = new Date().toISOString().replace(/[:.]/g, '-');
const output = resolve(outputDirectory, `school_bus_tracking_${stamp}.dump`);
await mkdir(outputDirectory, { recursive: true });

const args = ['--format=custom', '--no-owner', '--no-acl', '--host', connection.host,
  '--port', String(connection.port), '--username', connection.user, '--file', output, connection.database];
const executable = process.env.PG_DUMP_PATH || 'pg_dump';
const child = spawn(executable, args, {
  stdio: 'inherit',
  env: { ...process.env, PGPASSWORD: connection.password, PGSSLMODE: 'disable' },
});
try {
  const code = await new Promise((done, reject) => {
    child.once('error', reject);
    child.once('close', done);
  });
  if (code !== 0) throw new Error(`pg_dump exited with ${code}`);
  const file = await stat(output);
  if (file.size === 0) throw new Error('Backup is empty');
  console.log(`Backup saved: ${output} (${file.size} bytes)`);
} catch (error) {
  console.error(`Backup failed: ${error.message}. Check or remove incomplete file: ${output}`);
  process.exitCode = 1;
}
