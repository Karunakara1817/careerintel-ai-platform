import dotenv from 'dotenv';

dotenv.config();

const parseOrigins = (raw) => {
  if (!raw) {
    return ['http://localhost:5500', 'http://127.0.0.1:5500'];
  }
  return raw
    .split(',')
    .map((origin) => origin.trim())
    .filter((origin) => origin.length > 0);
};

export const env = {
  port: Number(process.env.PORT) || 4000,
  nodeEnv: process.env.NODE_ENV || 'development',
  backendUrl: (process.env.BACKEND_URL || 'http://localhost:8080').replace(/\/+$/, ''),
  allowedOrigins: parseOrigins(process.env.CORS_ALLOWED_ORIGINS),
  proxyTimeoutMs: Number(process.env.PROXY_TIMEOUT_MS) || 45000
};
