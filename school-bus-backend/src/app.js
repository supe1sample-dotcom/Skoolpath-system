import express from 'express';
import { pool, databaseConfigured } from './config/database.js';
import { api, apiError } from './api.js';

export const app = express();
app.disable('x-powered-by');
app.use((_request,response,next)=>{
  response.set('Cache-Control','no-store');
  response.set('X-Content-Type-Options','nosniff');
  response.set('Referrer-Policy','no-referrer');
  response.set('X-Frame-Options','DENY');
  next();
});
app.use(express.json({ limit: '1mb' }));
app.get('/health', (_request, response) => response.json({ status: 'ok', server: 'running' }));
app.get('/health/database', async (_request, response) => {
  if (!databaseConfigured) return response.status(503).json({ status: 'error', database: 'not_configured' });
  try {
    await pool.query('SELECT 1');
    response.json({ status: 'ok', database: 'connected' });
  } catch {
    response.status(503).json({ status: 'error', database: 'unavailable' });
  }
});
app.use('/api/v1', (_request, response, next) => databaseConfigured ? next() : response.status(503).json({ error: { code: 'SERVICE_UNAVAILABLE', message: 'Database is not configured' } }));
app.use('/api/v1', api);
app.use((_request, response) => response.status(404).json({ error: { code: 'NOT_FOUND', message: 'Route not found' } }));
app.use((error, _request, response, _next) => {
  if (error?.type === 'entity.too.large') return response.status(413).json({ error: { code: 'PAYLOAD_TOO_LARGE', message: 'Request body is too large' } });
  if (error instanceof SyntaxError && 'body' in error) return response.status(400).json({ error: { code: 'INVALID_JSON', message: 'Request body must be valid JSON' } });
  apiError(error, _request, response, _next);
});
