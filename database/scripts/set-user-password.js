import { pool } from '../../src/config/database.js';
import { passwordHash } from '../../src/api.js';

const email = process.env.SET_PASSWORD_EMAIL?.trim().toLowerCase();
const password = process.env.SET_PASSWORD_VALUE;
if (!email || !password || password.length < 12 || !pool) {
  console.error('Set SET_PASSWORD_EMAIL and SET_PASSWORD_VALUE (12+ characters) and configure the database.');
  process.exitCode = 1;
} else {
  try {
    const result = await pool.query('UPDATE users SET password_hash=$1 WHERE lower(email)=$2 RETURNING id', [passwordHash(password), email]);
    if (result.rowCount !== 1) throw new Error('Exactly one existing user must match the email');
    console.log('Password set for existing user');
  } catch (error) {
    console.error(error.message);
    process.exitCode = 1;
  } finally { await pool.end(); }
}
