import 'dotenv/config';
if (process.env.NODE_ENV === 'production') throw Error('Demo unavailable in production');
Object.assign(process.env, {
  NODE_ENV: 'development', DB_NAME: 'school_bus_tracking_test', DB_HOST: '127.0.0.1',
  HOST: '127.0.0.1', PORT: '3015'
});
await import('../src/server.js');
