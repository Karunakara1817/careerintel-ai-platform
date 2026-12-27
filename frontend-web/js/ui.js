export function escapeHtml(value) {
  if (value === null || value === undefined) {
    return '';
  }
  return String(value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export function showToast(message, type = 'info') {
  const container = document.getElementById('toast-container');
  if (!container) {
    return;
  }
  const toast = document.createElement('div');
  toast.className = `toast ${type}`;
  toast.textContent = message;
  container.appendChild(toast);
  setTimeout(() => {
    toast.remove();
  }, 4000);
}

export function setButtonLoading(button, isLoading, loadingText = 'Working...') {
  if (!button) {
    return;
  }
  if (isLoading) {
    button.dataset.originalText = button.textContent;
    button.textContent = loadingText;
    button.disabled = true;
  } else {
    button.textContent = button.dataset.originalText || button.textContent;
    button.disabled = false;
  }
}

export function formatDate(value) {
  if (!value) {
    return 'N/A';
  }
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return String(value);
  }
  return parsed.toLocaleDateString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric'
  });
}

export function formatBytes(bytes) {
  if (!bytes || bytes <= 0) {
    return '0 KB';
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`;
  }
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export function scoreLevelClass(score) {
  if (score === null || score === undefined) {
    return '';
  }
  if (score >= 75) {
    return 'high';
  }
  if (score >= 50) {
    return 'mid';
  }
  return 'low';
}

export function tierBadgeClass(tier) {
  switch (tier) {
    case 'JOB_READY':
      return 'badge-success';
    case 'ALMOST_READY':
      return 'badge-info';
    case 'NEEDS_PREPARATION':
      return 'badge-warning';
    case 'NOT_READY':
      return 'badge-danger';
    default:
      return 'badge-neutral';
  }
}

export function statusBadgeClass(status) {
  switch (status) {
    case 'OFFER':
    case 'COMPLETED':
      return 'badge-success';
    case 'INTERVIEWING':
    case 'ASSESSMENT':
    case 'IN_PROGRESS':
      return 'badge-info';
    case 'APPLIED':
    case 'SAVED':
      return 'badge-warning';
    case 'REJECTED':
    case 'WITHDRAWN':
    case 'ABANDONED':
      return 'badge-danger';
    default:
      return 'badge-neutral';
  }
}

export function openModal(title, htmlContent) {
  const backdrop = document.getElementById('modal-backdrop');
  const titleEl = document.getElementById('modal-title');
  const bodyEl = document.getElementById('modal-body');
  if (!backdrop || !titleEl || !bodyEl) {
    return;
  }
  titleEl.textContent = title;
  bodyEl.innerHTML = htmlContent;
  backdrop.classList.remove('hidden');
}

export function closeModal() {
  const backdrop = document.getElementById('modal-backdrop');
  if (backdrop) {
    backdrop.classList.add('hidden');
  }
}
