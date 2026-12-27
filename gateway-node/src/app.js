import express from 'express';
import cors from 'cors';
import helmet from 'helmet';
import morgan from 'morgan';
import { env } from './config/env.js';
import { requestIdMiddleware } from './middleware/requestId.js';
import { aiLimiter, authLimiter, generalApiLimiter } from './middleware/rateLimiters.js';
import { errorHandler, notFoundHandler } from './middleware/errorHandler.js';
import healthRoutes from './routes/healthRoutes.js';
import { backendProxy } from './proxy/backendProxy.js';

const app = express();

app.set('trust proxy', 1);

app.use(requestIdMiddleware);

app.use(
  helmet({
    crossOriginResourcePolicy: { policy: 'cross-origin' }
  })
);

app.use(
  cors({
    origin: (origin, callback) => {
      if (!origin || env.allowedOrigins.includes(origin)) {
        return callback(null, true);
      }
      const corsError = new Error('Origin not allowed by CORS policy');
      corsError.statusCode = 403;
      return callback(corsError);
    },
    credentials: true,
    methods: ['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'OPTIONS'],
    allowedHeaders: ['Authorization', 'Content-Type', 'X-Requested-With', 'X-Request-Id'],
    exposedHeaders: ['Content-Disposition', 'X-Request-Id']
  })
);

morgan.token('req-id', (req) => req.requestId || '-');
app.use(morgan(':method :url :status :res[content-length] - :response-time ms [reqId=:req-id]'));

app.use('/gateway', healthRoutes);

app.use('/api/v1/auth', authLimiter);
app.use('/api/v1/analyses/run', aiLimiter);
app.use('/api/v1/interviews', aiLimiter);
app.use('/api/v1/readiness/assess', aiLimiter);

app.use('/api', generalApiLimiter, backendProxy);

app.use(notFoundHandler);
app.use(errorHandler);

export default app;
