import { apiDownloadBlob, apiRequest } from './api.js';
import { escapeHtml, formatBytes, formatDate, openModal, scoreLevelClass, setButtonLoading, showToast } from './ui.js';

export async function renderResumesView(container) {
  container.innerHTML = `
    <div class="card">
      <div class="card-header">
        <h3>Upload PDF Resume</h3>
        <span class="muted small-text">PDF up to 5MB &bull; Auto-versioned &amp; parsed via Apache PDFBox</span>
      </div>
      <form id="resume-upload-form" class="form-stack">
        <div class="form-grid">
          <div class="field">
            <label for="resume-file">PDF File</label>
            <input type="file" id="resume-file" accept=".pdf,application/pdf" required>
          </div>
          <div class="field">
            <label for="resume-title">Resume Title</label>
            <input type="text" id="resume-title" placeholder="Java Backend Resume">
          </div>
          <div class="field">
            <label for="resume-role">Target Role</label>
            <input type="text" id="resume-role" placeholder="Java Backend Developer">
          </div>
        </div>
        <label class="checkbox-row">
          <input type="checkbox" id="resume-make-primary" checked>
          <span>Set as my primary active resume</span>
        </label>
        <div>
          <button type="submit" class="btn btn-primary" id="resume-upload-btn">Upload &amp; Parse Resume</button>
        </div>
      </form>
    </div>

    <div class="card">
      <div class="card-header">
        <h3>Resume Versions</h3>
      </div>
      <div id="resume-list-container" class="item-list">
        <p class="muted">Loading resumes...</p>
      </div>
    </div>
  `;

  const uploadForm = document.getElementById('resume-upload-form');
  uploadForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const fileInput = document.getElementById('resume-file');
    const file = fileInput.files[0];
    if (!file) {
      showToast('Select a PDF resume file first', 'error');
      return;
    }

    const submitBtn = document.getElementById('resume-upload-btn');
    const formData = new FormData();
    formData.append('file', file);

    const title = document.getElementById('resume-title').value.trim();
    const targetRole = document.getElementById('resume-role').value.trim();
    const makePrimary = document.getElementById('resume-make-primary').checked;

    if (title) {
      formData.append('title', title);
    }
    if (targetRole) {
      formData.append('targetRole', targetRole);
    }
    formData.append('makePrimary', String(makePrimary));

    setButtonLoading(submitBtn, true, 'Uploading & Parsing...');
    try {
      await apiRequest('/resumes/upload', {
        method: 'POST',
        body: formData
      });
      showToast('Resume uploaded and parsed successfully', 'success');
      uploadForm.reset();
      await loadResumeList();
    } catch (error) {
      showToast(error.message, 'error');
    } finally {
      setButtonLoading(submitBtn, false);
    }
  });

  await loadResumeList();
}

async function loadResumeList() {
  const listEl = document.getElementById('resume-list-container');
  if (!listEl) {
    return;
  }

  try {
    const response = await apiRequest('/resumes');
    const resumes = response.data || [];

    if (resumes.length === 0) {
      listEl.innerHTML = `<div class="empty-state">No resumes uploaded yet. Upload your first PDF above.</div>`;
      return;
    }

    listEl.innerHTML = resumes
      .map((r) => {
        const skillsHtml = (r.extractedSkills || [])
          .slice(0, 10)
          .map((skill) => `<span class="tag">${escapeHtml(skill)}</span>`)
          .join('');
        const primaryBadge = r.primaryResume
          ? `<span class="badge badge-success">PRIMARY</span>`
          : `<span class="badge badge-neutral">v${r.versionNumber}</span>`;
        const qualityClass = scoreLevelClass(r.qualityScore);

        return `
          <div class="list-row">
            <div style="flex: 1; min-width: 240px;">
              <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap;">
                <strong>${escapeHtml(r.title)}</strong>
                ${primaryBadge}
                <span class="badge ${qualityClass === 'high' ? 'badge-success' : qualityClass === 'mid' ? 'badge-warning' : 'badge-danger'}">
                  ATS Quality: ${r.qualityScore}/100
                </span>
              </div>
              <div class="muted small-text" style="margin: 4px 0 8px;">
                ${escapeHtml(r.originalFileName)} &bull; ${formatBytes(r.fileSizeBytes)} &bull; ${r.pageCount} page(s) &bull; ${r.wordCount} words &bull; Uploaded ${formatDate(r.createdAt)}
              </div>
              <div class="tag-list">${skillsHtml || '<span class="muted small-text">No skills matched</span>'}</div>
            </div>
            <div class="row-actions">
              <button type="button" class="btn btn-secondary btn-sm" data-action="inspect" data-id="${r.id}">Inspect</button>
              ${
                !r.primaryResume
                  ? `<button type="button" class="btn btn-secondary btn-sm" data-action="primary" data-id="${r.id}">Set Primary</button>`
                  : ''
              }
              <button type="button" class="btn btn-secondary btn-sm" data-action="download" data-id="${r.id}" data-name="${escapeHtml(r.originalFileName)}">Download</button>
              <button type="button" class="btn btn-danger btn-sm" data-action="delete" data-id="${r.id}">Delete</button>
            </div>
          </div>
        `;
      })
      .join('');

    listEl.querySelectorAll('button[data-action]').forEach((btn) => {
      btn.addEventListener('click', () => handleResumeAction(btn));
    });
  } catch (error) {
    listEl.innerHTML = `<div class="empty-state">Error loading resumes: ${escapeHtml(error.message)}</div>`;
  }
}

async function handleResumeAction(button) {
  const action = button.dataset.action;
  const id = button.dataset.id;

  if (action === 'inspect') {
    try {
      const response = await apiRequest(`/resumes/${id}`);
      const r = response.data;
      const feedbackList = (r.qualityFeedback || [])
        .map((item) => `<li>${escapeHtml(item)}</li>`)
        .join('');
      const skills = (r.extractedSkills || [])
        .map((s) => `<span class="tag">${escapeHtml(s)}</span>`)
        .join('');

      openModal(
        `${r.title} (v${r.versionNumber})`,
        `
          <div class="muted small-text">
            Email: ${escapeHtml(r.detectedEmail || 'Not detected')} &bull;
            Phone: ${escapeHtml(r.detectedPhone || 'Not detected')} &bull;
            GitHub: ${escapeHtml(r.detectedGithubUrl || 'Not detected')} &bull;
            LinkedIn: ${escapeHtml(r.detectedLinkedinUrl || 'Not detected')}
          </div>
          <div>
            <strong>Detected Sections:</strong> ${escapeHtml((r.detectedSections || []).join(', ') || 'None')}
          </div>
          <div>
            <strong>Extracted Skills (${(r.extractedSkills || []).length}):</strong>
            <div class="tag-list" style="margin-top: 6px;">${skills || '<span class="muted">None</span>'}</div>
          </div>
          <div>
            <strong>ATS Quality Feedback (${r.qualityScore}/100):</strong>
            ${feedbackList ? `<ul style="margin: 6px 0 0 18px;">${feedbackList}</ul>` : '<p class="muted small-text">No improvement issues flagged.</p>'}
          </div>
          <div>
            <strong>Extracted Raw Text:</strong>
            <div class="pre-box" style="margin-top: 6px;">${escapeHtml(r.rawText)}</div>
          </div>
        `
      );
    } catch (error) {
      showToast(error.message, 'error');
    }
    return;
  }

  if (action === 'primary') {
    try {
      await apiRequest(`/resumes/${id}/primary`, { method: 'PATCH' });
      showToast('Primary resume updated', 'success');
      await loadResumeList();
    } catch (error) {
      showToast(error.message, 'error');
    }
    return;
  }

  if (action === 'download') {
    try {
      await apiDownloadBlob(`/resumes/${id}/download`, button.dataset.name || 'resume.pdf');
    } catch (error) {
      showToast(error.message, 'error');
    }
    return;
  }

  if (action === 'delete') {
    if (!window.confirm('Delete this resume version permanently?')) {
      return;
    }
    try {
      await apiRequest(`/resumes/${id}`, { method: 'DELETE' });
      showToast('Resume deleted', 'success');
      await loadResumeList();
    } catch (error) {
      showToast(error.message, 'error');
    }
  }
}
