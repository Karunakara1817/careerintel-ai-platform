import { apiRequest } from './api.js';
import { escapeHtml, formatDate, setButtonLoading, showToast } from './ui.js';

const DEFAULT_SKILL_CATEGORIES = [
  'LANGUAGE',
  'FRAMEWORK',
  'DATABASE',
  'TOOL',
  'CLOUD',
  'DEVOPS',
  'CONCEPT',
  'SOFT_SKILL',
  'OTHER'
];

export async function renderAdminView(container) {
  container.innerHTML = `<div class="card"><p class="muted">Loading admin governance dashboard...</p></div>`;

  try {
    const [metricsRes, usersRes, skillsRes] = await Promise.all([
      apiRequest('/admin/metrics'),
      apiRequest('/admin/users'),
      apiRequest('/admin/skills')
    ]);

    const m = metricsRes.data;
    const users = usersRes.data || [];
    const skills = skillsRes.data || [];

    const categorySet = new Set(skills.map((s) => s.category).filter(Boolean));
    DEFAULT_SKILL_CATEGORIES.forEach((c) => categorySet.add(c));
    const categoryOptions = Array.from(categorySet)
      .map((cat) => `<option value="${escapeHtml(cat)}">${escapeHtml(cat)}</option>`)
      .join('');

    const usersHtml = users
      .map(
        (u) => `
          <div class="list-row">
            <div>
              <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap;">
                <strong>${escapeHtml(u.fullName)}</strong>
                <span class="badge ${u.role === 'ADMIN' ? 'badge-info' : 'badge-neutral'}">${escapeHtml(u.role)}</span>
                <span class="badge ${u.active ? 'badge-success' : 'badge-danger'}">${u.active ? 'ACTIVE' : 'DISABLED'}</span>
              </div>
              <div class="muted small-text" style="margin-top: 4px;">
                ${escapeHtml(u.email)} &bull; Joined ${formatDate(u.createdAt)} &bull; Last Login: ${formatDate(u.lastLoginAt)}
              </div>
            </div>
            <div class="row-actions">
              <button type="button" class="btn btn-secondary btn-sm" data-toggle-status="${u.id}" data-next-active="${!u.active}">
                ${u.active ? 'Deactivate' : 'Activate'}
              </button>
              <button type="button" class="btn btn-secondary btn-sm" data-toggle-role="${u.id}" data-next-role="${u.role === 'ADMIN' ? 'CANDIDATE' : 'ADMIN'}">
                Make ${u.role === 'ADMIN' ? 'CANDIDATE' : 'ADMIN'}
              </button>
            </div>
          </div>
        `
      )
      .join('');

    const skillsHtml =
      skills.length === 0
        ? `<div class="empty-state">No skills in catalog yet.</div>`
        : skills
            .map(
              (s) => `
                <div class="list-row">
                  <div>
                    <strong>${escapeHtml(s.name)}</strong>
                    <span class="badge badge-neutral" style="margin-left: 8px;">${escapeHtml(s.category)}</span>
                    <div class="muted small-text">Used by ${s.candidateUsageCount} candidate(s)</div>
                  </div>
                  <div class="row-actions">
                    <button type="button" class="btn btn-danger btn-sm" data-delete-skill="${s.id}">Delete</button>
                  </div>
                </div>
              `
            )
            .join('');

    container.innerHTML = `
      <div class="kpi-grid">
        <div class="kpi-card"><div class="kpi-label">Total Users</div><div class="kpi-value">${m.totalUsers}</div></div>
        <div class="kpi-card"><div class="kpi-label">Active Users</div><div class="kpi-value">${m.activeUsers}</div></div>
        <div class="kpi-card"><div class="kpi-label">Resumes</div><div class="kpi-value">${m.totalResumes}</div></div>
        <div class="kpi-card"><div class="kpi-label">Job Descriptions</div><div class="kpi-value">${m.totalJobDescriptions}</div></div>
        <div class="kpi-card"><div class="kpi-label">Completed Interviews</div><div class="kpi-value">${m.completedInterviewSessions}</div></div>
        <div class="kpi-card"><div class="kpi-label">Catalog Skills</div><div class="kpi-value">${m.totalCatalogSkills}</div></div>
      </div>

      <div class="card">
        <div class="card-header"><h3>User Governance</h3></div>
        <div class="item-list">${usersHtml}</div>
      </div>

      <div class="card">
        <div class="card-header"><h3>Global Skill Catalog</h3></div>
        <form id="admin-skill-form" class="form-grid" style="margin-bottom: 16px; align-items: end;">
          <div class="field">
            <label for="admin-skill-name">Skill Name</label>
            <input type="text" id="admin-skill-name" placeholder="Apache Kafka" required>
          </div>
          <div class="field">
            <label for="admin-skill-category">Category</label>
            <select id="admin-skill-category">${categoryOptions}</select>
          </div>
          <div>
            <button type="submit" class="btn btn-primary full-width" id="admin-skill-btn">Add Skill</button>
          </div>
        </form>
        <div class="item-list">${skillsHtml}</div>
      </div>
    `;

    container.querySelectorAll('[data-toggle-status]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        try {
          await apiRequest(`/admin/users/${btn.dataset.toggleStatus}/status`, {
            method: 'PATCH',
            body: JSON.stringify({ active: btn.dataset.nextActive === 'true' })
          });
          showToast('User status updated', 'success');
          await renderAdminView(container);
        } catch (error) {
          showToast(error.message, 'error');
        }
      });
    });

    container.querySelectorAll('[data-toggle-role]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        try {
          await apiRequest(`/admin/users/${btn.dataset.toggleRole}/role`, {
            method: 'PATCH',
            body: JSON.stringify({ role: btn.dataset.nextRole })
          });
          showToast('User role updated', 'success');
          await renderAdminView(container);
        } catch (error) {
          showToast(error.message, 'error');
        }
      });
    });

    document.getElementById('admin-skill-form').addEventListener('submit', async (event) => {
      event.preventDefault();
      const btn = document.getElementById('admin-skill-btn');
      setButtonLoading(btn, true, 'Adding...');
      try {
        await apiRequest('/admin/skills', {
          method: 'POST',
          body: JSON.stringify({
            name: document.getElementById('admin-skill-name').value.trim(),
            category: document.getElementById('admin-skill-category').value
          })
        });
        showToast('Catalog skill created', 'success');
        await renderAdminView(container);
      } catch (error) {
        showToast(error.message, 'error');
        setButtonLoading(btn, false);
      }
    });

    container.querySelectorAll('[data-delete-skill]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        if (!window.confirm('Delete this skill from the global catalog?')) return;
        try {
          await apiRequest(`/admin/skills/${btn.dataset.deleteSkill}`, { method: 'DELETE' });
          showToast('Skill deleted', 'success');
          await renderAdminView(container);
        } catch (error) {
          showToast(error.message, 'error');
        }
      });
    });
  } catch (error) {
    container.innerHTML = `<div class="card"><p class="muted">Admin access required or failed to load: ${escapeHtml(error.message)}</p></div>`;
  }
}
