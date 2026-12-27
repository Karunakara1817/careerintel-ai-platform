import app from './app.js';
import { env } from './config/env.js';

const server = app.listen(env.port, () => {
  console.log(`CareerIntel AI Gateway listening on http://localhost:${env.port}`);
  console.log(`Proxying /api requests to ${env.backendUrl}`); });  const shutdown = (signal) => { console.log(`Received ${signal}. Closing gateway server...`);
  server.close(() => {
    process.exit(0);
  });
};

process.on('SIGINT', () => shutdown('SIGINT'));
process.on('SIGTERM', () => shutdown('SIGTERM'));
