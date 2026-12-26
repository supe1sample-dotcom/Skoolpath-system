import { spawnSync } from 'node:child_process';
import { readdirSync } from 'node:fs';
import { resolve } from 'node:path';

const files = readdirSync(resolve('tests'))
  .filter((name) => name.endsWith('.test.js'))
  .sort()
  .map((name) => resolve('tests', name));
const result = spawnSync(process.execPath, ['--test', '--test-concurrency=1', ...files], {
  stdio: 'inherit',
  env: { ...process.env, DB_NAME: 'school_bus_tracking_test' },
});
process.exitCode = result.status ?? 1;
