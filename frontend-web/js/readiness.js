import { apiRequest } from './api.js';
import {
  escapeHtml,
  formatDate,
  openModal,
  setButtonLoading,
  showToast,
  statusBadgeClass,
  tierBadgeClass
} from './ui.js';

const APP_STATUSES = ['SAVED', 'APPLIED', 'ASSESSMENT', 'INTERVIEWING', 'OFFER', 'REJECTED', 'WITHDRAWN'];

export async function renderReadinessView(container) {
  container.innerHTML = `
    <div class="two-col">
      <div class="card">
        <div class="card-header">
          <h3>Generate Combined Readiness Score</h3>
          <span class="muted small-text">40% Resume Match + 50% Mock Interview + 10% ATS Quality</span>
        </div>
        <form id="readiness-form" class="form-stack">
          <div class="field">
            <label for="readiness-jd-select">Target Job Description</label>
            <select id="readiness-jd-select" required><option value="">Loading job descriptions...</option></select>
          </div>
          <p class="muted small-text">
            Automatically links your latest resume match analysis for this JD and your latest completed mock interview.
          </p>
          <div>
            <button type="submit" class="btn btn-primary full-width" id="readiness-submit-btn">Calculate Readiness &amp; AI Roadmap</button>
          </div>
        </form>
      </div>

      <div class="card">
        <div class="card-header">
          <h3>Log Job Application</h3>
          <span class="muted small-text">Links primary resume &amp; readiness score automatically</span>
        </div>
        <form id="application-create-form" class="form-stack">
          <div class="form-grid">
            <div class="field">
              <label for="app-jd-select">Linked Job Description (Optional)</label>
              <select id="app-jd-select"><option value="">Manual Entry</option></select>
            </div>
            <div class="field">
              <label for="app-status">Pipeline Status</label>
              <select id="app-status">
                ${APP_STATUSES.map((s) => `<option value="${s}" ${s === 'APPLIED' ? 'selected' : ''}>${s}</option>`).join('')}
              </select>
            </div>
            <div class="field">
              <label for="app-company">Company (If Manual)</label>
              <input type="text" id="app-company" placeholder="Auto-filled when JD linked">
            </div>
            <div class="field">
              <label for="app-role">Role Title (If Manual)</label>
              <input type="text" id="app-role" placeholder="Auto-filled when JD linked">
            </div>
            <div class="field">
              <label for="app-followup">Next Follow-Up Date</label>
              <input type="date" id="app-followup">
            </div>
            <div class="field">
              <label for="app-salary">Salary Expectation</label>
              <input type="text" id="app-salary" placeholder="6 LPA">
            </div>
          </div>
          <div class="field">
            <label for="app-notes">Notes</label>
            <input type="text" id="app-notes" placeholder="Applied via careers page, referral sent, etc.">
          </div>
          <div>
            <button type="submit" class="btn btn-primary" id="app-create-btn">Save Application</button>
          </div>
        </form>
      </div>
    </div>

    <div class="card">
      <div class="card-header"><h3>Readiness Assessments &amp; Roadmaps</h3></div>
      <div id="readiness-list-container" class="item-list"><p class="muted">Loading readiness assessments...</p></div>
    </div>

    <div class="card">
      <div class="card-header">
        <h3>Job Application Pipeline</h3>
        <select id="app-filter-status" style="width: auto;">
          <option value="">All Statuses</option>
          ${APP_STATUSES.map((s) => `<option value="${s}">${s}</option>`).join('')}
        </select>
      </div>
      <div id="application-list-container" class="item-list"><p class="muted">Loading job applications...</p></div>
    </div>
  `;

  document.getElementById('readiness-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    const jdId = document.getElementById('readiness-jd-select').value;
    if (!jdId) {
      showToast('Select a job description first', 'error');
      return;
    }

    const btn = document.getElementById('readiness-submit-btn');
    setButtonLoading(btn, true, 'Generating Readiness Assessment...');
    try {
      const response = await apiRequest('/readiness/assess', {
        method: 'POST',
        body: JSON.stringify({ jobDescriptionId: Number(jdId) })
      });
      showToast(`Readiness generated: ${response.data.overallReadinessScore}/100`, 'success');
      openReadinessModal(response.data);
      await loadReadinessAndApplications();
    } catch (error) {
      showToast(error.message, 'error');
    } finally {
      setButtonLoading(btn, false);
    }
  });

  document.getElementById('application-create-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    const btn = document.getElementById('app-create-btn');
    const jdId = document.getElementById('app-jd-select').value;

    const payload = {
      jobDescriptionId: jdId ? Number(jdId) : null,
      companyName: document.getElementById('app-company').value.trim() || null,
      roleTitle: document.getElementById('app-role').value.trim() || null,
      status: document.getElementById('app-status').value,
      nextFollowUpDate: document.getElementById('app-followup').value || null,
      salaryExpectation: document.getElementById('app-salary').value.trim() || null,
      notes: document.getElementById('app-notes').value.trim() || null
    };

    setButtonLoading(btn, true, 'Saving...');
    try {
      await apiRequest('/applications', { method: 'POST', body: JSON.stringify(payload) });
      showToast('Job application added to pipeline', 'success');
      event.target.reset();
      await loadReadinessAndApplications();
    } catch (error) {
      showToast(error.message, 'error');
    } finally {
      setButtonLoading(btn, false);
    }
  });

  document.getElementById('app-filter-status').addEventListener('change', () => loadApplicationsOnly());
  await loadReadinessAndApplications();
}

async function loadReadinessAndApplications() {
  try {
    const [jobsRes, readinessRes] = await Promise.all([apiRequest('/jobs'), apiRequest('/readiness')]);
    const jobs = jobsRes.data || [];
    const assessments = readinessRes.data || [];
    const jdOptions = jobs
      .map((j) => `<option value="${j.id}">${escapeHtml(j.companyName)} — ${escapeHtml(j.roleTitle)}</option>`)
      .join('');

    const readinessJdSelect = document.getElementById('readiness-jd-select');
    if (readinessJdSelect) {
      readinessJdSelect.innerHTML = jobs.length === 0 ? `<option value="">No job descriptions saved</option>` : jdOptions;
    }

    const appJdSelect = document.getElementById('app-jd-select');
    if (appJdSelect) appJdSelect.innerHTML = `<option value="">Manual Entry</option>${jdOptions}`;

    renderReadinessList(assessments);
    await loadApplicationsOnly();
  } catch (error) {
    showToast(`Failed to load readiness data: ${error.message}`, 'error');
  }
}

function renderReadinessList(assessments) {
  const listEl = document.getElementById('readiness-list-container');
  if (!listEl) return;

  if (assessments.length === 0) {
    listEl.innerHTML = `<div class="empty-state">No readiness assessments yet. Generate one above after running an analysis and completing a mock interview.</div>`;
    return;
  }

  listEl.innerHTML = assessments
    .map(
      (item) => `
        <div class="list-row">
          <div>
            <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap;">
              <strong>${escapeHtml(item.companyName)} — ${escapeHtml(item.roleTitle)}</strong>
              <span class="badge ${tierBadgeClass(item.readinessTier)}">${escapeHtml(item.readinessTier)}</span>
              <span class="badge badge-info">${item.overallReadinessScore}/100</span>
            </div>
            <div class="muted small-text" style="margin-top: 4px;">
              Match: ${item.resumeMatchScore}% &bull; Interview: ${item.interviewScore}% &bull; Quality: ${item.resumeQualityScore}% &bull; Resume v${item.resumeVersion} &bull; ${formatDate(item.createdAt)}
            </div>
          </div>
          <div class="row-actions">
            <button type="button" class="btn btn-secondary btn-sm" data-view-readiness="${item.id}">View Roadmap</button>
            <button type="button" class="btn btn-danger btn-sm" data-delete-readiness="${item.id}">Delete</button>
          </div>
        </div>
      `
    )
    .join('');

  listEl.querySelectorAll('[data-view-readiness]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const record = assessments.find((a) => String(a.id) === btn.dataset.viewReadiness);
      if (record) openReadinessModal(record);
    });
  });

  listEl.querySelectorAll('[data-delete-readiness]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      if (!window.confirm('Delete this readiness assessment?')) return;
      try {
        await apiRequest(`/readiness/${btn.dataset.deleteReadiness}`, { method: 'DELETE' });
        showToast('Readiness assessment deleted', 'success');
        await loadReadinessAndApplications();
      } catch (error) {
        showToast(error.message, 'error');
      }
    });
  });
}

function openReadinessModal(item) {
  const actionsHtml = (item.priorityActions || []).map((a) => `<li>${escapeHtml(a)}</li>`).join('');
  const risksHtml = (item.keyRisks || []).map((r) => `<li>${escapeHtml(r)}</li>`).join('');

  openModal(
    `Readiness Report: ${item.companyName} — ${item.roleTitle}`,
    `
      <div class="kpi-grid">
        <div class="kpi-card"><div class="kpi-label">Overall Readiness</div><div class="kpi-value">${item.overallReadinessScore}/100</div></div>
        <div class="kpi-card"><div class="kpi-label">Resume Match (40%)</div><div class="kpi-value">${item.resumeMatchScore}%</div></div>
        <div class="kpi-card"><div class="kpi-label">Mock Interview (50%)</div><div class="kpi-value">${item.interviewScore}%</div></div>
        <div class="kpi-card"><div class="kpi-label">ATS Quality (10%)</div><div class="kpi-value">${item.resumeQualityScore}%</div></div>
      </div>
      <div>
        <span class="badge ${tierBadgeClass(item.readinessTier)}">${escapeHtml(item.readinessTier)}</span>
        <span class="badge badge-neutral">${item.aiGenerated ? 'Gemini Roadmap' : 'Deterministic Roadmap'}</span>
      </div>
      <div><strong>Strategic Summary:</strong><p style="margin-top: 6px;">${escapeHtml(item.aiRoadmapSummary || '')}</p></div>
      <div><strong>Priority Actions:</strong><ul style="margin: 6px 0 0 18px;">${actionsHtml}</ul></div>
      <div><strong>Key Risks:</strong><ul style="margin: 6px 0 0 18px;">${risksHtml}</ul></div>
    `
  );
}

async function loadApplicationsOnly() {
  const listEl = document.getElementById('application-list-container');
  const filterSelect = document.getElementById('app-filter-status');
  if (!listEl) return;

  const statusFilter = filterSelect ? filterSelect.value : '';
  const query = statusFilter ? `?status=${encodeURIComponent(statusFilter)}` : '';

  try {
    const response = await apiRequest(`/applications${query}`);
    const applications = response.data || [];
    if (applications.length === 0) {
      listEl.innerHTML = `<div class="empty-state">No tracked applications match this filter.</div>`;
      return;
    }

    listEl.innerHTML = applications
      .map(
        (app) => `
          <div class="list-row">
            <div style="flex: 1; min-width: 240px;">
              <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap;">
                <strong>${escapeHtml(app.companyName)} — ${escapeHtml(app.roleTitle)}</strong>
                <span class="badge ${statusBadgeClass(app.status)}">${escapeHtml(app.status)}</span>
                ${app.readinessScore !== null && app.readinessScore !== undefined ? `<span class="badge ${tierBadgeClass(app.readinessTier)}">Readiness: ${app.readinessScore}%</span>` : ''}
              </div>
              <div class="muted small-text" style="margin-top: 4px;">
                Applied: ${formatDate(app.appliedDate)} &bull; Follow-up: ${formatDate(app.nextFollowUpDate)}
                ${app.salaryExpectation ? ` &bull; ${escapeHtml(app.salaryExpectation)}` : ''}
                ${app.resumeVersion ? ` &bull; Resume v${app.resumeVersion}` : ''}
              </div>
              ${app.notes ? `<div class="small-text" style="margin-top: 6px;">${escapeHtml(app.notes)}</div>` : ''}
            </div>
            <div class="row-actions">
              <select data-status-select="${app.id}" style="padding: 6px 10px; font-size: 0.82rem;">
                ${APP_STATUSES.map((s) => `<option value="${s}" ${app.status === s ? 'selected' : ''}>${s}</option>`).join('')}
              </select>
              <button type="button" class="btn btn-danger btn-sm" data-delete-app="${app.id}">Delete</button>
            </div>
          </div>
        `
      )
      .join('');

    listEl.querySelectorAll('[data-status-select]').forEach((selectEl) => {
      selectEl.addEventListener('change', async () => {
        try {
          await apiRequest(`/applications/${selectEl.dataset.statusSelect}/status`, {
            method: 'PATCH',
            body: JSON.stringify({ status: selectEl.value })
          });
          showToast(`Status updated to ${selectEl.value}`, 'success');
          await loadApplicationsOnly();
        } catch (error) {
          showToast(error.message, 'error');
        }
      });
    });

    listEl.querySelectorAll('[data-delete-app]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        if (!window.confirm('Delete this job application?')) return;
        try {
          await apiRequest(`/applications/${btn.dataset.deleteApp}`, { method: 'DELETE' });
          showToast('Application deleted', 'success');
          await loadApplicationsOnly();
        } catch (error) {
          showToast(error.message, 'error');
        }
      });
    });
  } catch (error) {
    listEl.innerHTML = `<div class="empty-state">Error loading applications: ${escapeHtml(error.message)}</div>`;
  }
}
