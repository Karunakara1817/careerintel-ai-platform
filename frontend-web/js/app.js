import { checkGatewayHealth, clearSession, getAccessToken, getStoredUser } from './api.js';
import { initAuth, performLogout, renderUserBadge } from './auth.js';
import { renderAdminView } from './admin.js';
import { renderDashboardView } from './dashboard.js';
import { cleanupInterviewVoice, renderInterviewView } from './interview.js';
import { renderJobsView } from './jobs.js';
import { renderReadinessView } from './readiness.js';
import { renderResumesView } from './resumes.js';
import { closeModal, showToast } from './ui.js';

const VIEW_META = {
  dashboard: {
    title: 'Dashboard',
    subtitle: 'Your unified job readiness and application overview'
  },
  resumes: {
    title: 'Resume Manager',
    subtitle: 'Upload PDF resumes, inspect ATS parsing, and manage versions'
  },
  jobs: {
    title: 'Jobs & Match Analyzer',
    subtitle: 'Save job descriptions and run deterministic skill matching with Gemini explanations'
  },
  interview: {
    title: 'AI Mock Interview Room',
    subtitle: 'Interactive speaking AI interviewer with voice or text answers'
  },
  readiness: {
    title: 'Readiness & Application Tracker',
    subtitle: 'Combined 40/50/10 readiness scores, AI roadmaps, and job pipeline'
  },
  admin: {
    title: 'Admin Console',
    subtitle: 'Platform metrics, user governance, and skill catalog management'
  }
};

let activeView = 'dashboard';

async function updateGatewayStatusIndicators() {
  const isOnline = await checkGatewayHealth();
  const pills = [
    document.getElementById('auth-gateway-status'),
    document.getElementById('app-gateway-status')
  ];
  pills.forEach((pill) => {
    if (!pill) {
      return;
    }
    pill.classList.toggle('online', isOnline);
    pill.classList.toggle('offline', !isOnline);
    const label = pill.querySelector('span:last-child');
    if (label) {
      label.textContent = isOnline ? 'Gateway & Backend Online' : 'Gateway Offline (:4000)';
    }
  });
}

function showAuthScreen() {
  cleanupInterviewVoice();
  document.getElementById('auth-screen').classList.remove('hidden');
  document.getElementById('app-shell').classList.add('hidden');
}

function showAppShell(user) {
  document.getElementById('auth-screen').classList.add('hidden');
  document.getElementById('app-shell').classList.remove('hidden');
  renderUserBadge(user);
  navigateTo('dashboard');
}

async function navigateTo(viewName) {
  if (activeView === 'interview' && viewName !== 'interview') {
    cleanupInterviewVoice();
  }

  activeView = viewName;
  const meta = VIEW_META[viewName] || VIEW_META.dashboard;
  document.getElementById('page-title').textContent = meta.title;
  document.getElementById('page-subtitle').textContent = meta.subtitle;

  document.querySelectorAll('.nav-item').forEach((btn) => {
    btn.classList.toggle('active', btn.dataset.view === viewName);
  });

  document.querySelectorAll('.view-section').forEach((section) => {
    section.classList.toggle('hidden', section.id !== `view-${viewName}`);
  });

  const container = document.getElementById(`view-${viewName}`);
  if (!container) {
    return;
  }

  switch (viewName) {
    case 'dashboard':
      await renderDashboardView(container);
      break;
    case 'resumes':
      await renderResumesView(container);
      break;
    case 'jobs':
      await renderJobsView(container);
      break;
    case 'interview':
      await renderInterviewView(container);
      break;
    case 'readiness':
      await renderReadinessView(container);
      break;
    case 'admin':
      await renderAdminView(container);
      break;
    default:
      await renderDashboardView(container);
      break;
  }
}

function bootstrap() {
  updateGatewayStatusIndicators();

  initAuth((user) => {
    showAppShell(user);
  });

  document.querySelectorAll('.nav-item').forEach((btn) => {
    btn.addEventListener('click', () => {
      navigateTo(btn.dataset.view);
    });
  });

  document.getElementById('logout-btn').addEventListener('click', () => {
    performLogout(() => {
      showAuthScreen();
    });
  });

  document.getElementById('refresh-view-btn').addEventListener('click', () => {
    updateGatewayStatusIndicators();
    navigateTo(activeView);
  });

  document.getElementById('modal-close-btn').addEventListener('click', closeModal);
  document.getElementById('modal-backdrop').addEventListener('click', (event) => {
    if (event.target.id === 'modal-backdrop') {
      closeModal();
    }
  });

  window.addEventListener('careerintel:unauthorized', () => {
    clearSession();
    showToast('Session expired. Please sign in again.', 'error');
    showAuthScreen();
  });

  if (getAccessToken()) {
    showAppShell(getStoredUser());
  } else {
    showAuthScreen();
  }
}

document.addEventListener('DOMContentLoaded', bootstrap);
