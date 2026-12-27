import { apiRequest, clearSession, decodeJwtPayload, getStoredUser, saveSession } from './api.js';
import { setButtonLoading, showToast } from './ui.js';

function extractUserInfo(authData, fallbackEmail = '', fallbackName = '') {
  const nested = authData.user || {};
  const claims = decodeJwtPayload(authData.accessToken) || {};
  const rawRole = nested.role || authData.role || claims.role || 'CANDIDATE';
  const normalizedRole = String(rawRole).replace(/^ROLE_/, '').toUpperCase();

  return {
    fullName: nested.fullName || authData.fullName || fallbackName || claims.sub || 'Candidate',
    email: nested.email || authData.email || claims.sub || fallbackEmail,
    role: normalizedRole
  };
}

export function initAuth(onAuthSuccess) {
  const tabButtons = document.querySelectorAll('[data-auth-tab]');
  const loginForm = document.getElementById('login-form');
  const registerForm = document.getElementById('register-form');

  tabButtons.forEach((btn) => {
    btn.addEventListener('click', () => {
      tabButtons.forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
      const mode = btn.dataset.authTab;
      loginForm.classList.toggle('hidden', mode !== 'login');
      registerForm.classList.toggle('hidden', mode !== 'register');
    });
  });

  loginForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const submitBtn = document.getElementById('login-submit-btn');
    const email = document.getElementById('login-email').value.trim();
    const password = document.getElementById('login-password').value;

    setButtonLoading(submitBtn, true, 'Signing in...');
    try {
      const response = await apiRequest('/auth/login', {
        method: 'POST',
        skipAuth: true,
        body: JSON.stringify({ email, password })
      });
      const authData = response.data || {};
      const user = extractUserInfo(authData, email);
      saveSession(authData.accessToken, authData.refreshToken, user);
      showToast(`Welcome back, ${user.fullName}`, 'success');
      loginForm.reset();
      onAuthSuccess(user);
    } catch (error) {
      showToast(error.message, 'error');
    } finally {
      setButtonLoading(submitBtn, false);
    }
  });

  registerForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const submitBtn = document.getElementById('register-submit-btn');
    const fullName = document.getElementById('reg-name').value.trim();
    const email = document.getElementById('reg-email').value.trim();
    const password = document.getElementById('reg-password').value;
    const aiConsentGranted = document.getElementById('reg-consent').checked;

    setButtonLoading(submitBtn, true, 'Creating account...');
    try {
      const response = await apiRequest('/auth/register', {
        method: 'POST',
        skipAuth: true,
        body: JSON.stringify({ fullName, email, password, aiConsentGranted })
      });
      const authData = response.data || {};
      const user = extractUserInfo(authData, email, fullName);
      saveSession(authData.accessToken, authData.refreshToken, user);
      showToast('Account created successfully', 'success');
      registerForm.reset();
      onAuthSuccess(user);
    } catch (error) {
      showToast(error.message, 'error');
    } finally {
      setButtonLoading(submitBtn, false);
    }
  });
}

export function renderUserBadge(user) {
  const activeUser = user || getStoredUser();
  if (!activeUser) {
    return;
  }
  const nameEl = document.getElementById('user-display-name');
  const roleEl = document.getElementById('user-display-role');
  const avatarEl = document.getElementById('user-avatar');
  const adminNav = document.getElementById('nav-admin-btn');

  nameEl.textContent = activeUser.fullName || activeUser.email || 'Candidate';
  roleEl.textContent = activeUser.role || 'CANDIDATE';
  avatarEl.textContent = (activeUser.fullName || activeUser.email || 'U').charAt(0).toUpperCase();

  if (adminNav) {
    adminNav.classList.toggle('hidden', activeUser.role !== 'ADMIN');
  }
}

export async function performLogout(onLoggedOut) {
  try {
    await apiRequest('/auth/logout', { method: 'POST' }, false);
  } catch {
  }
  clearSession();
  showToast('Signed out', 'info');
  onLoggedOut();
}
