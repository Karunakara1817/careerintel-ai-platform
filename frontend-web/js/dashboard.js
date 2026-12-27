import { apiRequest } from './api.js';
import { escapeHtml, formatDate, scoreLevelClass, statusBadgeClass, tierBadgeClass } from './ui.js';

function renderScoreBar(label, value) {
  const numeric = value === null || value === undefined ? 0 : value;
  const display = value === null || value === undefined ? 'N/A' : `${value}/100`;
  const level = value === null || value === undefined ? '' : scoreLevelClass(numeric);

  return `
    <div class="progress-row">
      <div class="progress-header">
        <span>${escapeHtml(label)}</span>
        <strong>${escapeHtml(display)}</strong>
      </div>
      <div class="progress-track">
        <div class="progress-fill ${level}" style="width: ${numeric}%"></div>
      </div>
    </div>
  `;
}

export async function renderDashboardView(container) {
  container.innerHTML = `<div class="card"><p class="muted">Loading dashboard metrics...</p></div>`;

  try {
    const response = await apiRequest('/dashboard/summary');
    const summary = response.data;
    const statusMap = summary.applicationsByStatus || {};

    const pipelineHtml = Object.entries(statusMap)
      .map(
        ([status, count]) => `
          <div class="pipeline-box">
            <div class="pipeline-count">${count}</div>
            <div class="pipeline-label">${escapeHtml(status)}</div>
          </div>
        `
      )
      .join('');

    const recentReadinessHtml =
      summary.recentReadinessAssessments && summary.recentReadinessAssessments.length > 0
        ? summary.recentReadinessAssessments
            .map(
              (item) => `
                <div class="list-row">
                  <div>
                    <strong>${escapeHtml(item.roleTitle)}</strong>
                    <div class="muted small-text">${escapeHtml(item.companyName)} &bull; Resume v${item.resumeVersion} &bull; ${formatDate(item.createdAt)}</div>
                  </div>
                  <div class="row-actions">
                    <span class="badge ${tierBadgeClass(item.readinessTier)}">${escapeHtml(item.readinessTier)}</span>
                    <strong>${item.overallReadinessScore}/100</strong>
                  </div>
                </div>
              `
            )
            .join('')
        : `<div class="empty-state">No readiness assessments yet. Run an analysis and mock interview to generate your first score.</div>`;

    const followUpsHtml =
      summary.upcomingFollowUps && summary.upcomingFollowUps.length > 0
        ? summary.upcomingFollowUps
            .map(
              (app) => `
                <div class="list-row">
                  <div>
                    <strong>${escapeHtml(app.companyName)} — ${escapeHtml(app.roleTitle)}</strong>
                    <div class="muted small-text">Follow-up: ${formatDate(app.nextFollowUpDate)}</div>
                  </div>
                  <span class="badge ${statusBadgeClass(app.status)}">${escapeHtml(app.status)}</span>
                </div>
              `
            )
            .join('')
        : `<div class="empty-state">No upcoming application follow-ups scheduled.</div>`;

    container.innerHTML = `
      <div class="kpi-grid">
        <div class="kpi-card">
          <div class="kpi-label">Resumes Uploaded</div>
          <div class="kpi-value">${summary.totalResumes}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Saved Job Descriptions</div>
          <div class="kpi-value">${summary.totalJobDescriptions}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Resume Analyses</div>
          <div class="kpi-value">${summary.totalAnalyses}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Completed Interviews</div>
          <div class="kpi-value">${summary.completedInterviews}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Highest Readiness</div>
          <div class="kpi-value">${summary.highestReadinessScore ?? 'N/A'}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Tracked Applications</div>
          <div class="kpi-value">${summary.totalApplications}</div>
        </div>
      </div>

      <div class="two-col">
        <div class="card">
          <div class="card-header">
            <h3>Performance Averages</h3>
          </div>
          ${renderScoreBar('Average Overall Readiness (40/50/10)', summary.averageReadinessScore)}
          ${renderScoreBar('Average Resume-to-JD Match', summary.averageMatchScore)}
          ${renderScoreBar('Average Mock Interview Score', summary.averageInterviewScore)}
          ${renderScoreBar('Average Resume ATS Quality', summary.averageResumeQualityScore)}
        </div>

        <div class="card">
          <div class="card-header">
            <h3>Application Pipeline</h3>
          </div>
          <div class="pipeline-grid">${pipelineHtml}</div>
        </div>
      </div>

      <div class="two-col">
        <div class="card">
          <div class="card-header">
            <h3>Recent Readiness Assessments</h3>
          </div>
          <div class="item-list">${recentReadinessHtml}</div>
        </div>

        <div class="card">
          <div class="card-header">
            <h3>Upcoming Follow-Ups</h3>
          </div>
          <div class="item-list">${followUpsHtml}</div>
        </div>
      </div>
    `;
  } catch (error) {
    container.innerHTML = `<div class="card"><p class="muted">Failed to load dashboard: ${escapeHtml(error.message)}</p></div>`;
  }
}
