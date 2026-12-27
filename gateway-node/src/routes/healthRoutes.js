import { Router } from 'express';
import { env } from '../config/env.js';

const router = Router();

router.get('/health', async (req, res) => {
  const startedAt = Date.now();
  let backendStatus = 'DOWN';
  let backendDetails = null;

  try {
    const response = await fetch(`${env.backendUrl}/api/v1/health`, {
      method: 'GET',
      signal: AbortSignal.timeout(5000)
    });
    const text = await response.text();
    try {
      backendDetails = JSON.parse(text);
    } catch {
      backendDetails = { raw: text };
    }
    backendStatus = response.ok ? 'UP' : 'DEGRADED';
  } catch (error) {
    backendDetails = { error: error.message };
  }

  const httpStatus = backendStatus === 'UP' ? 200 : 503;

  res.status(httpStatus).json({
    success: backendStatus === 'UP',
    message: backendStatus === 'UP'
      ? 'CareerIntel AI Gateway and Spring Boot Backend are operational'
      : 'Gateway is running but Spring Boot Backend is unreachable',
    data: {
      gateway: 'UP',
      backend: backendStatus,
      backendUrl: env.backendUrl,
      latencyMs: Date.now() - startedAt,
      backendDetails
    },
    requestId: req.requestId || null,
    timestamp: new Date().toISOString()
  });
});

export default router;
