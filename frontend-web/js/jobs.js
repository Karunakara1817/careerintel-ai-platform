import { apiRequest } from './api.js';
import { escapeHtml, formatDate, openModal, scoreLevelClass, setButtonLoading, showToast } from './ui.js';

function parseCommaList(raw) {
  if (!raw || !raw.trim()) return [];
  return raw.split(',').map((item) => item.trim()).filter((item) => item.length > 0);
}

export async function renderJobsView(container) {
  container.innerHTML = `
    <div class="two-col">
      <div class="card">
        <div class="card-header">
          <h3>Save Target Job Description</h3>
          <span class="muted small-text">Leave skills blank to auto-extract from JD text</span>
        </div>
        <form id="jd-create-form" class="form-stack">
          <div class="form-grid">
            <div class="field">
              <label for="jd-company">Company Name</label>
              <input type="text" id="jd-company" placeholder="Acme FinTech" required>
            </div>
            <div class="field">
              <label for="jd-role">Role Title</label>
              <input type="text" id="jd-role" placeholder="Java Backend Developer" required>
            </div>
            <div class="field">
              <label for="jd-location">Location</label>
              <input type="text" id="jd-location" placeholder="Bengaluru / Remote">
            </div>
            <div class="field">
              <label for="jd-employment">Employment Type</label>
              <select id="jd-employment">
                <option value="FULL_TIME">Full Time</option>
                <option value="INTERNSHIP">Internship</option>
                <option value="CONTRACT">Contract</option>
                <option value="PART_TIME">Part Time</option>
              </select>
            </div>
            <div class="field">
              <label for="jd-level">Experience Level</label>
              <select id="jd-level">
                <option value="FRESHER">Fresher</option>
                <option value="JUNIOR">Junior</option>
                <option value="MID_LEVEL">Mid Level</option>
                <option value="SENIOR">Senior</option>
              </select>
            </div>
            <div class="field">
              <label for="jd-years">Min Experience (Years)</label>
              <input type="number" id="jd-years" min="0" max="50" step="0.5" value="0">
            </div>
          </div>
          <div class="field">
            <label for="jd-required-skills">Required Skills (comma-separated, optional)</label>
            <input type="text" id="jd-required-skills" placeholder="Java, Spring Boot, Spring Security, JWT, MySQL">
          </div>
          <div class="field">
            <label for="jd-preferred-skills">Preferred Skills (comma-separated, optional)</label>
            <input type="text" id="jd-preferred-skills" placeholder="Docker, Redis, JUnit, Git">
          </div>
          <div class="field">
            <label for="jd-raw">Job Description Text</label>
            <textarea id="jd-raw" minlength="30" placeholder="Paste the full job description here (minimum 30 characters)..." required></textarea>
          </div>
          <div>
            <button type="submit" class="btn btn-primary" id="jd-save-btn">Save Job Description</button>
          </div>
        </form>
      </div>

      <div class="card">
        <div class="card-header">
          <h3>Run Resume-to-JD Match Analysis</h3>
          <span class="muted small-text">Deterministic scoring + Gemini AI explanation</span>
        </div>
        <form id="run-analysis-form" class="form-stack">
          <div class="field">
            <label for="analysis-resume-select">Resume Version</label>
            <select id="analysis-resume-select">
              <option value="">Use Primary Resume</option>
            </select>
          </div>
          <div class="field">
            <label for="analysis-jd-select">Target Job Description</label>
            <select id="analysis-jd-select" required>
              <option value="">Loading job descriptions...</option>
            </select>
          </div>
          <div>
            <button type="submit" class="btn btn-primary full-width" id="run-analysis-btn">Run Match Analysis</button>
          </div>
        </form>
        <div id="latest-analysis-preview" style="margin-top: 18px;"></div>
      </div>
    </div>

    <div class="card">
      <div class="card-header"><h3>Saved Job Descriptions</h3></div>
      <div id="jd-list-container" class="item-list"><p class="muted">Loading job descriptions...</p></div>
    </div>

    <div class="card">
      <div class="card-header"><h3>Analysis History</h3></div>
      <div id="analysis-history-container" class="item-list"><p class="muted">Loading analyses...</p></div>
    </div>
  `;

  document.getElementById('jd-create-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    const btn = document.getElementById('jd-save-btn');
    const yearsRaw = document.getElementById('jd-years').value;
    const payload = {
      companyName: document.getElementById('jd-company').value.trim(),
      roleTitle: document.getElementById('jd-role').value.trim(),
      location: document.getElementById('jd-location').value.trim() || null,
      employmentType: document.getElementById('jd-employment').value,
      experienceLevel: document.getElementById('jd-level').value,
      minExperienceYears: yearsRaw !== '' ? Number(yearsRaw) : null,
      rawDescription: document.getElementById('jd-raw').value.trim(),
      requiredSkills: parseCommaList(document.getElementById('jd-required-skills').value),
      preferredSkills: parseCommaList(document.getElementById('jd-preferred-skills').value)
    };

    setButtonLoading(btn, true, 'Saving...');
    try {
      await apiRequest('/jobs', { method: 'POST', body: JSON.stringify(payload) });
      showToast('Job description saved', 'success');
      event.target.reset();
      await loadJobsAndAnalyses();
    } catch (error) {
      showToast(error.message, 'error');
    } finally {
      setButtonLoading(btn, false);
    }
  });

  document.getElementById('run-analysis-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    const jdId = document.getElementById('analysis-jd-select').value;
    if (!jdId) {
      showToast('Save and select a job description first', 'error');
      return;
    }

    const resumeId = document.getElementById('analysis-resume-select').value;
    const btn = document.getElementById('run-analysis-btn');
    setButtonLoading(btn, true, 'Analyzing with Gemini...');
    try {
      const response = await apiRequest('/analyses/run', {
        method: 'POST',
        body: JSON.stringify({
          resumeId: resumeId ? Number(resumeId) : null,
          jobDescriptionId: Number(jdId)
        })
      });
      showToast('Resume match analysis complete', 'success');
      renderAnalysisDetailCard(document.getElementById('latest-analysis-preview'), response.data);
      await loadJobsAndAnalyses();
    } catch (error) {
      showToast(error.message, 'error');
    } finally {
      setButtonLoading(btn, false);
    }
  });

  await loadJobsAndAnalyses();
}

async function loadJobsAndAnalyses() {
  try {
    const [resumesRes, jobsRes, analysesRes] = await Promise.all([
      apiRequest('/resumes'),
      apiRequest('/jobs'),
      apiRequest('/analyses')
    ]);
    const resumes = resumesRes.data || [];
    const jobs = jobsRes.data || [];
    const analyses = analysesRes.data || [];

    const resumeSelect = document.getElementById('analysis-resume-select');
    if (resumeSelect) {
      resumeSelect.innerHTML =
        `<option value="">Use Primary Resume</option>` +
        resumes.map((r) => `<option value="${r.id}">${escapeHtml(r.title)} (v${r.versionNumber}${r.primaryResume ? ' - Primary' : ''})</option>`).join('');
    }

    const jdSelect = document.getElementById('analysis-jd-select');
    if (jdSelect) {
      jdSelect.innerHTML =
        jobs.length === 0
          ? `<option value="">No job descriptions saved yet</option>`
          : jobs.map((jd) => `<option value="${jd.id}">${escapeHtml(jd.companyName)} —${escapeHtml(jd.roleTitle)}</option>`).join('');
    }

    renderJobList(jobs);
    renderAnalysisHistory(analyses);
  } catch (error) {
    showToast(`Failed to load jobs data: ${error.message}`, 'error');
  }
}

function renderJobList(jobs) {
  const listEl = document.getElementById('jd-list-container');
  if (!listEl) return;

  if (jobs.length === 0) {
    listEl.innerHTML = `<div class="empty-state">No saved job descriptions yet. Add one above to run match scoring.</div>`;
    return;
  }

  listEl.innerHTML = jobs
    .map((jd) => {
      const reqTags = (jd.requiredSkills || []).map((skill) => `<span class="tag">${escapeHtml(skill)}</span>`).join('');
      return `
        <div class="list-row">
          <div style="flex: 1; min-width: 240px;">
            <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap;">
              <strong>${escapeHtml(jd.roleTitle)}</strong>
              <span class="badge badge-info">${escapeHtml(jd.companyName)}</span>
              <span class="badge badge-neutral">${escapeHtml(jd.experienceLevel)}</span>
            </div>
            <div class="muted small-text" style="margin: 4px 0 8px;">
              ${escapeHtml(jd.location || 'Location not specified')} &bull; ${escapeHtml(jd.employmentType)} &bull; Saved${formatDate(jd.createdAt)}
            </div>
            <div class="tag-list">${reqTags || '<span class="muted small-text">No skills parsed</span>'}</div>
          </div>
          <div class="row-actions">
            <button type="button" class="btn btn-danger btn-sm" data-delete-jd="${jd.id}">Delete</button>
          </div>
        </div>
      `;
    })
    .join('');

  listEl.querySelectorAll('[data-delete-jd]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      if (!window.confirm('Delete this job description and its associated match analyses?')) return;
      try {
        await apiRequest(`/jobs/${btn.dataset.deleteJd}`, { method: 'DELETE' });
        showToast('Job description deleted', 'success');
        await loadJobsAndAnalyses();
      } catch (error) {
        showToast(error.message, 'error');
      }
    });
  });
}

function renderAnalysisDetailCard(targetEl, a) {
  if (!targetEl || !a) return;
  const level = scoreLevelClass(a.matchScore);
  const badgeClass = level === 'high' ? 'badge-success' : level === 'mid' ? 'badge-warning' : 'badge-danger';
  const matchedReq = (a.matchedRequiredSkills || []).map((s) => `<span class="badge badge-success">${escapeHtml(s)}</span>`).join(' ');
  const missingReq = (a.missingRequiredSkills || []).map((s) => `<span class="badge badge-danger">${escapeHtml(s)}</span>`).join(' ');

  targetEl.innerHTML = `
    <div class="list-row" style="flex-direction: column; align-items: stretch;">
      <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px;">
        <strong>${escapeHtml(a.companyName)} —${escapeHtml(a.roleTitle)}</strong>
        <span class="badge ${badgeClass}">Match Score: ${a.matchScore}/100</span>
      </div>
      <div class="muted small-text">
        Required: ${a.requiredSkillScore}\% &bull; Preferred:${a.preferredSkillScore}% &bull; Keyword Overlap: ${a.keywordOverlapScore}\% &bull; Quality:${a.resumeQualityScore}%
      </div>
      <p class="small-text">${escapeHtml(a.aiSummary || '')}</p>
      <div class="small-text">
        <strong>Matched Required:</strong>
        <div class="tag-list" style="margin-top: 6px;">${matchedReq || '<span class="muted">None</span>'}</div>
      </div>
      <div class="small-text">
        <strong>Missing Required:</strong>
        <div class="tag-list" style="margin-top: 6px;">${missingReq || '<span class="muted">None</span>'}</div>
      </div>
      <div>
        <button type="button" class="btn btn-secondary btn-sm" id="open-latest-analysis-modal">View Full Gemini Report</button>
      </div>
    </div>
  `;

  const openBtn = document.getElementById('open-latest-analysis-modal');
  if (openBtn) openBtn.addEventListener('click', () => openAnalysisModal(a));
}

function renderAnalysisHistory(analyses) {
  const listEl = document.getElementById('analysis-history-container');
  if (!listEl) return;

  if (analyses.length === 0) {
    listEl.innerHTML = `<div class="empty-state">No match analyses run yet.</div>`;
    return;
  }

  listEl.innerHTML = analyses
    .map((a) => {
      const level = scoreLevelClass(a.matchScore);
      const badgeClass = level === 'high' ? 'badge-success' : level === 'mid' ? 'badge-warning' : 'badge-danger';
      return `
        <div class="list-row">
          <div>
            <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap;">
              <strong>${escapeHtml(a.companyName)} —${escapeHtml(a.roleTitle)}</strong>
              <span class="badge ${badgeClass}">${a.matchScore}/100</span>
              <span class="badge badge-neutral">${a.aiGenerated ? 'Gemini AI' : 'Deterministic'}</span>
            </div>
            <div class="muted small-text" style="margin-top: 4px;">
              Resume: ${escapeHtml(a.resumeTitle)} (v${a.resumeVersion}) &bull; Required${a.requiredSkillScore}% &bull; Keywords ${a.keywordOverlapScore}\% &bull; ${formatDate(a.createdAt)}
            </div>
          </div>
          <div class="row-actions">
            <button type="button" class="btn btn-secondary btn-sm" data-view-analysis="${a.id}">View Report</button>
            <button type="button" class="btn btn-danger btn-sm" data-delete-analysis="${a.id}">Delete</button>
          </div>
        </div>
      `;
    })
    .join('');

  listEl.querySelectorAll('[data-view-analysis]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const target = analyses.find((item) => String(item.id) === btn.dataset.viewAnalysis);
      if (target) openAnalysisModal(target);
    });
  });

  listEl.querySelectorAll('[data-delete-analysis]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      if (!window.confirm('Delete this analysis record?')) return;
      try {
        await apiRequest(`/analyses/${btn.dataset.deleteAnalysis}`, { method: 'DELETE' });
        showToast('Analysis deleted', 'success');
        await loadJobsAndAnalyses();
      } catch (error) {
        showToast(error.message, 'error');
      }
    });
  });
}

function openAnalysisModal(a) {
  const listHtml = (items) =>
    items && items.length > 0
      ? `<ul style="margin: 6px 0 0 18px;">${items.map((i) => `<li>${escapeHtml(i)}</li>`).join('')}</ul>`
      : `<p class="muted small-text">None listed.</p>`;
  const pillsHtml = (items, cls) =>
    items && items.length > 0
      ? items.map((s) => `<span class="badge ${cls}">${escapeHtml(s)}</span>`).join(' ')
      : `<span class="muted small-text">None</span>`;

  openModal(
    `Match Report: ${a.companyName} —${a.roleTitle}`,
    `
      <div class="kpi-grid">
        <div class="kpi-card"><div class="kpi-label">Overall Match</div><div class="kpi-value">${a.matchScore}%</div></div>
        <div class="kpi-card"><div class="kpi-label">Required Skills</div><div class="kpi-value">${a.requiredSkillScore}%</div></div>
        <div class="kpi-card"><div class="kpi-label">Preferred Skills</div><div class="kpi-value">${a.preferredSkillScore}%</div></div>
        <div class="kpi-card"><div class="kpi-label">Keyword Overlap</div><div class="kpi-value">${a.keywordOverlapScore}%</div></div>
      </div>
      <div><strong>Matched Required Skills:</strong><div class="tag-list" style="margin-top: 6px;">${pillsHtml(a.matchedRequiredSkills, 'badge-success')}</div></div>
      <div><strong>Missing Required Skills:</strong><div class="tag-list" style="margin-top: 6px;">${pillsHtml(a.missingRequiredSkills, 'badge-danger')}</div></div>
      <div><strong>Missing Preferred Skills:</strong><div class="tag-list" style="margin-top: 6px;">${pillsHtml(a.missingPreferredSkills, 'badge-warning')}</div></div>
      <div><strong>Summary (${a.aiGenerated ? 'Gemini AI' : 'Deterministic Fallback'}):</strong><p style="margin-top: 6px;">${escapeHtml(a.aiSummary || '')}</p></div>
      <div><strong>Strengths:</strong>${listHtml(a.aiStrengths)}</div>
      <div><strong>Gaps:</strong>${listHtml(a.aiGaps)}</div>
      <div><strong>Actionable Recommendations:</strong>${listHtml(a.aiRecommendations)}</div>
    `
  );
}
