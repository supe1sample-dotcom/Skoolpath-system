import assert from 'node:assert/strict';
import { test } from 'node:test';
import { apiError, publicError } from '../src/api.js';

test('network errors conceal database details in regular and sync responses', () => {
  for (const code of ['23505', '23503', '23514', '22P02', 'XX000', 'ECONNREFUSED']) {
    const error = Object.assign(new Error('secret database row and connection details'), { code });
    let body;
    const response = { status(value) { this.statusCode = value; return this; }, json(value) { body = value; } };
    apiError(error, {}, response, () => assert.fail('unexpected next'));
    assert.ok(response.statusCode >= 400);
    assert.equal(JSON.stringify(body).includes('secret'), false);
    assert.equal(JSON.stringify(publicError(error)).includes('secret'), false);
  }
  assert.deepEqual(publicError(Object.assign(new Error('Forbidden'), { status: 403, code: 'FORBIDDEN' })), { status: 403, code: 'FORBIDDEN', message: 'Forbidden' });
});
