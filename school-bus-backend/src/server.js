import { drainStreams } from './modules/realtime/realtime.routes.js';
import { app } from './app.js';
import { pool } from './config/database.js';

import { startRefresh } from './modules/eta/refresh.js';
const stopRefresh=pool && startRefresh();
const server = app.listen(Number(process.env.PORT || 3000), process.env.HOST || '127.0.0.1', () => {
  console.log(`School bus API listening on ${server.address().address}:${server.address().port}`);
  console.log(pool ? 'Database mode: PostgreSQL' : 'Database mode: not configured');
});

let shuttingDown = false;
async function shutdown() {
  if (shuttingDown) return;
  shuttingDown = true;
  stopRefresh?.();
  drainStreams();
  server.close(async () => {
    if (pool) await pool.end();
    process.exitCode = 0;
  });
}
process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
