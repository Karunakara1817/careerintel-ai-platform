import rateLimit from 'express-rate-limit';

const buildLimiter = (windowMs, max, message) =>
  rateLimit({
    windowMs,
    max,
    standardHeaders: true,
    legacyHeaders: false,
    skip: (req) => req.method === 'OPTIONS',
    handler: (req, res) => {
      res.status(429).json({
        success: false,
        message,
        data: null,
        requestId: req.requestId || null,
        timestamp: new Date().toISOString()
      });
    }
  });

export const generalApiLimiter = buildLimiter(
  15 * 60 * 1000,
  300,
  'Too many API requests from this client. Please try again shortly.'
);

export const authLimiter = buildLimiter(
  15 * 60 * 1000,
  30,
  'Too many authentication attempts. Please wait 15 minutes and try again.'
);

export const aiLimiter = buildLimiter(
  15 * 60 * 1000,
  50,
  'AI request rate limit reached. Please pause briefly before running more AI evaluations.'
);
