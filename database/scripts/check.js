import { pool } from '../../src/config/database.js';

if (!pool) {
  console.error('Database settings are required for db:check. Configure .env first.');
  process.exitCode = 1;
} else {
try {
  const result = await pool.query('SELECT current_database() AS database, current_user AS role');
  console.log(result.rows[0]);
} finally {
  await pool.end();
}
}
