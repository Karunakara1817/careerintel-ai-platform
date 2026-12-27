import { API_BASE_URL, GATEWAY_HEALTH_URL, STORAGE_KEYS } from './config.js';

export function getAccessToken() {
  return localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN);
}

export function getRefreshToken() {
  return localStorage.getItem(STORAGE_KEYS.REFRESH_TOKEN);
}

export function saveSession(accessToken, refreshToken, userObj) {
  if (accessToken) {
    localStorage.setItem(STORAGE_KEYS.ACCESS_TOKEN, accessToken);
  }
  if (refreshToken) {
    localStorage.setItem(STORAGE_KEYS.REFRESH_TOKEN, refreshToken);
  }
  if (userObj) {
    localStorage.setItem(STORAGE_KEYS.USER, JSON.stringify(userObj));
  }
}

export function getStoredUser() {
  const raw = localStorage.getItem(STORAGE_KEYS.USER);
  if (!raw) {
    return null;
  }
  try {
    return JSON.parse(raw);
  } catch {
    return null;
  }
}

export function clearSession() {
  localStorage.removeItem(STORAGE_KEYS.ACCESS_TOKEN);
  localStorage.removeItem(STORAGE_KEYS.REFRESH_TOKEN);
  localStorage.removeItem(STORAGE_KEYS.USER);
}

export function decodeJwtPayload(token) {
  if (!token || typeof token !== 'string') {
    return null;
  }
  try {
    const parts = token.split('.');
    if (parts.length < 2) {
      return null;
    }
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const jsonStr = decodeURIComponent(
      atob(base64)
        .split('')
        .map((c) => `%${(`00${c.charCodeAt(0).toString(16)}`).slice(-2)}`)
        .join('')
    );
    return JSON.parse(jsonStr);
  } catch {
    return null;
  }
}

let refreshPromise = null;

async function attemptTokenRefresh() {
  const refreshToken = getRefreshToken();
  if (!refreshToken) {
    return false;
  }
  if (refreshPromise) {
    return refreshPromise;
  }
  refreshPromise = (async () => {
    try {
      const response = await fetch(`${API_BASE_URL}/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken })
      });
      if (!response.ok) {
        clearSession();
        return false;
      }
      const payload = await response.json();
      const data = payload.data || payload;
      if (!data.accessToken) {
        clearSession();
        return false;
      }
      saveSession(data.accessToken, data.refreshToken || refreshToken, null);
      return true;
    } catch {
      clearSession();
      return false;
    } finally {
      refreshPromise = null;
    }
  })();
  return refreshPromise;
}

export async function apiRequest(path, options = {}, allowRetry = true) {
  const headers = new Headers(options.headers || {});
  const isFormData = options.body instanceof FormData;

  if (!isFormData && options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const token = getAccessToken();
  if (token && !options.skipAuth) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    headers
  });

  if (response.status === 401 && allowRetry && !options.skipAuth) {
    const refreshed = await attemptTokenRefresh();
    if (refreshed) {
      return apiRequest(path, options, false);
    }
    window.dispatchEvent(new CustomEvent('careerintel:unauthorized'));
  }

  const text = await response.text();
  let parsed = null;
  try {
    parsed = text ? JSON.parse(text) : null;
  } catch {
    parsed = { success: false, message: text || 'Invalid server response' };
  }

  if (!response.ok || (parsed && parsed.success === false)) {
    const msg = parsed?.message || `Request failed with HTTP ${response.status}`;
    throw new Error(msg);
  }

  return parsed;
}

export async function apiDownloadBlob(path, defaultFileName = 'resume.pdf') {
  const token = getAccessToken();
  const headers = token ? { Authorization: `Bearer ${token}` } : {};
  let response = await fetch(`${API_BASE_URL}${path}`, { headers });

  if (response.status === 401) {
    const refreshed = await attemptTokenRefresh();
    if (refreshed) {
      response = await fetch(`${API_BASE_URL}${path}`, {
        headers: { Authorization: `Bearer ${getAccessToken()}` }
      });
    }
  }

  if (!response.ok) {
    throw new Error(`Download failed with HTTP ${response.status}`);
  }

  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = defaultFileName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

export async function checkGatewayHealth() {
  try {
    const response = await fetch(GATEWAY_HEALTH_URL, { method: 'GET' });
    const data = await response.json();
    return Boolean(response.ok && data.success);
  } catch {
    return false;
  }
}
