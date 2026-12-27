export const notFoundHandler = (req, res) => {
  res.status(404).json({
    success: false,
    message: `Route not found: ${req.method} ${req.originalUrl}`,
    data: null,
    requestId: req.requestId || null,
    timestamp: new Date().toISOString()
  });
};

export const errorHandler = (err, req, res, next) => {
  if (res.headersSent) {
    return next(err);
  }
  const status = err.statusCode || err.status || 500;
  const message = status >= 500
    ? 'Gateway encountered an unexpected internal error'
    : err.message;

  res.status(status).json({
    success: false,
    message,
    data: null,
    requestId: req.requestId || null,
    timestamp: new Date().toISOString()
  });
};
