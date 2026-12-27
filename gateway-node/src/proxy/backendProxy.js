import { createProxyMiddleware } from 'http-proxy-middleware';
import { env } from '../config/env.js';

export const backendProxy = createProxyMiddleware({
  target: env.backendUrl,
  changeOrigin: true,
  proxyTimeout: env.proxyTimeoutMs,
  timeout: env.proxyTimeoutMs,
  pathRewrite: (path) => `/api${path}`,
  on: {
    proxyReq: (proxyReq, req) => {
      proxyReq.removeHeader('origin');
      if (req.requestId) {
        proxyReq.setHeader('X-Request-Id', req.requestId);
      }
      proxyReq.setHeader('X-Forwarded-Gateway', 'careerintel-node-gateway');
    },
    proxyRes: (proxyRes) => {
      delete proxyRes.headers['access-control-allow-origin'];
      delete proxyRes.headers['access-control-allow-credentials'];
      delete proxyRes.headers['access-control-allow-methods'];
      delete proxyRes.headers['access-control-allow-headers'];
    },
    error: (err, req, res) => {
      if (res.headersSent) {
        return;
      }
      res.status(502).json({
        success: false,
        message: 'Backend service is temporarily unavailable',
        data: { reason: err.code || err.message },
        requestId: req.requestId || null,
        timestamp: new Date().toISOString()
      });
    }
  }
});
