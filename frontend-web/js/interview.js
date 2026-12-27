import { apiRequest } from './api.js';
import {
  escapeHtml,
  formatDate,
  openModal,
  scoreLevelClass,
  setButtonLoading,
  showToast,
  statusBadgeClass
} from './ui.js';

let activeSession = null;
let activeQuestionIndex = 0;
let autoSpeakEnabled = true;
let speechRate = 1.0;
let recognitionInstance = null;
let isRecording = false;
let questionTimerInterval = null;
let secondsElapsed = 0;

export function cleanupInterviewVoice() {
  stopSpeaking();
  stopVoiceInput();
  stopQuestionTimer();
}

function stopSpeaking() {
  if ('speechSynthesis' in window) window.speechSynthesis.cancel();
  const orb = document.getElementById('ai-speaker-orb');
  const statusEl = document.getElementById('ai-voice-status');
  if (orb) orb.classList.remove('speaking');
  if (statusEl) statusEl.textContent = autoSpeakEnabled ? 'AI Interviewer Ready' : 'Voice Muted';
}

function speakText(text) {
  if (!autoSpeakEnabled || !('speechSynthesis' in window) || !text) return;
  window.speechSynthesis.cancel();
  const utterance = new SpeechSynthesisUtterance(text);
  utterance.rate = speechRate;
  utterance.pitch = 1.0;

  const voices = window.speechSynthesis.getVoices();
  const preferredVoice =
    voices.find((v) => /en/i.test(v.lang) && /natural|google|samantha|aria|guy/i.test(v.name)) ||
    voices.find((v) => /en/i.test(v.lang));
  if (preferredVoice) utterance.voice = preferredVoice;

  utterance.onstart = () => {
    const orb = document.getElementById('ai-speaker-orb');
    const statusEl = document.getElementById('ai-voice-status');
    if (orb) orb.classList.add('speaking');
    if (statusEl) statusEl.textContent = 'AI Interviewer is speaking...';
  };

  utterance.onend = () => {
    const orb = document.getElementById('ai-speaker-orb');
    const statusEl = document.getElementById('ai-voice-status');
    if (orb) orb.classList.remove('speaking');
    if (statusEl) statusEl.textContent = 'Your turn — speak with Mic or type your answer';
  };

  utterance.onerror = () => {
    const orb = document.getElementById('ai-speaker-orb');
    if (orb) orb.classList.remove('speaking');
  };

  window.speechSynthesis.speak(utterance);
}

function stopVoiceInput() {
  isRecording = false;
  if (recognitionInstance) {
    try {
      recognitionInstance.stop();
    } catch {
    }
    recognitionInstance = null;
  }
  const micBtn = document.getElementById('interview-mic-btn');
  if (micBtn) {
    micBtn.textContent = 'Start Mic';
    micBtn.classList.remove('btn-danger');
    micBtn.classList.add('btn-secondary');
  }
}

function toggleVoiceInput() {
  if (isRecording) {
    stopVoiceInput();
    return;
  }

  const SpeechRecognitionApi = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!SpeechRecognitionApi) {
    showToast('Speech-to-text is not supported in this browser. Use Chrome/Edge or type your answer.', 'error');
    return;
  }

  stopSpeaking();
  const textarea = document.getElementById('interview-answer-input');
  const micBtn = document.getElementById('interview-mic-btn');
  const baseText = textarea ? textarea.value.trim() : '';

  const recognition = new SpeechRecognitionApi();
  recognition.lang = 'en-US';
  recognition.continuous = true;
  recognition.interimResults = true;
  let finalTranscript = baseText ? `${baseText} ` : '';

  recognition.onstart = () => {
    isRecording = true;
    if (micBtn) {
      micBtn.textContent = 'Stop Mic (Listening...)';
      micBtn.classList.remove('btn-secondary');
      micBtn.classList.add('btn-danger');
    }
  };

  recognition.onresult = (event) => {
    let interim = '';
    for (let i = event.resultIndex; i < event.results.length; i++) {
      const piece = event.results[i][0].transcript;
      if (event.results[i].isFinal) {
        finalTranscript += `${piece} `;
      } else {
        interim += piece;
      }
    }
    if (textarea) textarea.value = `${finalTranscript}${interim}`.trim();
  };

  recognition.onerror = (event) => {
    if (event.error !== 'no-speech') showToast(`Microphone error: ${event.error}`, 'error');
    stopVoiceInput();
  };

  recognition.onend = () => stopVoiceInput();
  recognitionInstance = recognition;
  recognition.start();
}

function stopQuestionTimer() {
  if (questionTimerInterval) {
    clearInterval(questionTimerInterval);
    questionTimerInterval = null;
  }
}

function startQuestionTimer() {
  stopQuestionTimer();
  secondsElapsed = 0;
  updateTimerLabel();
  questionTimerInterval = setInterval(() => {
    secondsElapsed += 1;
    updateTimerLabel();
  }, 1000);
}

function updateTimerLabel() {
  const timerEl = document.getElementById('question-timer');
  if (!timerEl) return;
  const mins = String(Math.floor(secondsElapsed / 60)).padStart(2, '0');
  const secs = String(secondsElapsed % 60).padStart(2, '0');
  timerEl.textContent = `${mins}:${secs}`;
}

export async function renderInterviewView(container) {
  cleanupInterviewVoice();

  container.innerHTML = `
    <div class="card" id="interview-setup-card">
      <div class="card-header">
        <h3>Start Speaking AI Mock Interview</h3>
        <span class="muted small-text">AI reads each question aloud &bull; Answer by voice or typing</span>
      </div>
      <form id="start-interview-form" class="form-stack">
        <div class="form-grid">
          <div class="field">
            <label for="int-jd-select">Target Job Description (Optional)</label>
            <select id="int-jd-select"><option value="">General Role Interview</option></select>
          </div>
          <div class="field">
            <label for="int-resume-select">Resume Version (Optional)</label>
            <select id="int-resume-select"><option value="">Use Primary Resume</option></select>
          </div>
          <div class="field">
            <label for="int-role">Target Role</label>
            <input type="text" id="int-role" placeholder="Java Backend Developer">
          </div>
          <div class="field">
            <label for="int-type">Interview Type</label>
            <select id="int-type">
              <option value="MIXED">Mixed (Technical + Project + Design)</option>
              <option value="TECHNICAL">Technical Deep Dive</option>
              <option value="BEHAVIORAL">Behavioral</option>
              <option value="SYSTEM_DESIGN">System Design</option>
            </select>
          </div>
          <div class="field">
            <label for="int-difficulty">Difficulty</label>
            <select id="int-difficulty">
              <option value="EASY">Easy (Fresher)</option>
              <option value="MEDIUM" selected>Medium</option>
              <option value="HARD">Hard</option>
            </select>
          </div>
          <div class="field">
            <label for="int-count">Number of Questions</label>
            <select id="int-count">
              <option value="3" selected>3 Questions</option>
              <option value="5">5 Questions</option>
              <option value="7">7 Questions</option>
            </select>
          </div>
        </div>
        <label class="checkbox-row">
          <input type="checkbox" id="int-auto-speak" checked>
          <span>Auto-speak AI interview questions and feedback aloud</span>
        </label>
        <div>
          <button type="submit" class="btn btn-primary" id="start-interview-btn">Start Live Mock Interview</button>
        </div>
      </form>
    </div>

    <div id="interview-room-container"></div>

    <div class="card">
      <div class="card-header"><h3>Past Interview Sessions</h3></div>
      <div id="interview-history-container" class="item-list"><p class="muted">Loading interview history...</p></div>
    </div>
  `;

  document.getElementById('start-interview-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    autoSpeakEnabled = document.getElementById('int-auto-speak').checked;
    const btn = document.getElementById('start-interview-btn');
    const jdId = document.getElementById('int-jd-select').value;
    const resumeId = document.getElementById('int-resume-select').value;
    const targetRole = document.getElementById('int-role').value.trim();

    const payload = {
      jobDescriptionId: jdId ? Number(jdId) : null,
      resumeId: resumeId ? Number(resumeId) : null,
      targetRole: targetRole || null,
      interviewType: document.getElementById('int-type').value,
      difficulty: document.getElementById('int-difficulty').value,
      questionCount: Number(document.getElementById('int-count').value)
    };

    setButtonLoading(btn, true, 'Generating Interview Questions...');
    try {
      const response = await apiRequest('/interviews/start', { method: 'POST', body: JSON.stringify(payload) });
      activeSession = response.data;
      activeQuestionIndex = 0;
      showToast('Mock interview started', 'success');
      renderActiveInterviewRoom(true);
      await loadInterviewSessions();
    } catch (error) {
      showToast(error.message, 'error');
    } finally {
      setButtonLoading(btn, false);
    }
  });

  await populateInterviewSelectors();
  await loadInterviewSessions();
  if (activeSession && activeSession.status === 'IN_PROGRESS') {
    renderActiveInterviewRoom(false);
  }
}

async function populateInterviewSelectors() {
  try {
    const [jobsRes, resumesRes] = await Promise.all([apiRequest('/jobs'), apiRequest('/resumes')]);
    const jobs = jobsRes.data || [];
    const resumes = resumesRes.data || [];

    const jdSelect = document.getElementById('int-jd-select');
    if (jdSelect) {
      jdSelect.innerHTML =
        `<option value="">General Role Interview</option>` +
        jobs.map((j) => `<option value="${j.id}">${escapeHtml(j.companyName)} — ${escapeHtml(j.roleTitle)}</option>`).join('');
    }

    const resumeSelect = document.getElementById('int-resume-select');
    if (resumeSelect) {
      resumeSelect.innerHTML =
        `<option value="">Use Primary Resume</option>` +
        resumes.map((r) => `<option value="${r.id}">${escapeHtml(r.title)} (v${r.versionNumber}${r.primaryResume ? ' - Primary' : ''})</option>`).join('');
    }
  } catch {
  }
}

function renderActiveInterviewRoom(shouldSpeakQuestion) {
  const roomEl = document.getElementById('interview-room-container');
  if (!roomEl || !activeSession) return;

  const questions = activeSession.questions || [];
  if (questions.length === 0) {
    roomEl.innerHTML = '';
    return;
  }

  if (activeSession.status === 'COMPLETED') {
    cleanupInterviewVoice();
    renderCompletedSessionCard(roomEl, activeSession);
    return;
  }

  const q = questions[activeQuestionIndex] || questions[0];
  const answeredCount = questions.filter((item) => item.answeredAt !== null).length;

  const navDotsHtml = questions
    .map((item, idx) => {
      const isCurrent = idx === activeQuestionIndex;
      const isAnswered = item.answeredAt !== null;
      const cls = isCurrent ? 'btn-primary' : isAnswered ? 'btn-success' : 'btn-secondary';
      return `<button type="button" class="btn ${cls} btn-sm" data-q-index="${idx}">Q${item.questionOrder}${isAnswered ? ` (${item.score})` : ''}</button>`;
    })
    .join('');

  const evalBlockHtml = q.answeredAt
    ? `
      <div class="list-row" style="flex-direction: column; align-items: stretch; margin-top: 14px;">
        <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px;">
          <strong>Question ${q.questionOrder} Evaluation</strong>
          <span class="badge ${scoreLevelClass(q.score) === 'high' ? 'badge-success' : scoreLevelClass(q.score) === 'mid' ? 'badge-warning' : 'badge-danger'}">
            Score: ${q.score}/100
          </span>
        </div>
        <div class="muted small-text">
          Technical Accuracy: ${q.technicalAccuracyScore}/100 &bull; Completeness: ${q.completenessScore}/100 &bull; Clarity: ${q.clarityScore}/100
        </div>
        <div>
          <strong>AI Feedback:</strong>
          <p class="small-text" style="margin-top: 4px;">${escapeHtml(q.aiFeedback || '')}</p>
        </div>
        <div>
          <strong>Sample Strong Answer:</strong>
          <p class="small-text muted" style="margin-top: 4px;">${escapeHtml(q.sampleStrongAnswer || '')}</p>
        </div>
      </div>
    `
    : '';

  roomEl.innerHTML = `
    <div class="card">
      <div class="card-header">
        <div style="display: flex; align-items: center; gap: 14px;">
          <div class="ai-orb" id="ai-speaker-orb">AI</div>
          <div>
            <h3>${escapeHtml(activeSession.targetRole)} — Question ${q.questionOrder} of ${questions.length}</h3>
            <div class="muted small-text" id="ai-voice-status">${autoSpeakEnabled ? 'AI Interviewer Ready' : 'Voice Muted'}</div>
          </div>
        </div>
        <div class="row-actions">
          <span class="badge badge-info" id="question-timer">00:00</span>
          <span class="badge badge-neutral">${escapeHtml(q.category)}</span>
          <span class="badge badge-neutral">${escapeHtml(q.focusSkill || 'General')}</span>
        </div>
      </div>

      <div class="row-actions" style="margin-bottom: 16px;">${navDotsHtml}</div>

      <div class="list-row" style="flex-direction: column; align-items: stretch; margin-bottom: 16px;">
        <p style="font-size: 1.08rem; font-weight: 600;">${escapeHtml(q.questionText)}</p>
        <div class="row-actions" style="margin-top: 10px;">
          <button type="button" class="btn btn-secondary btn-sm" id="replay-question-btn">Replay Question Voice</button>
          <button type="button" class="btn btn-secondary btn-sm" id="stop-voice-btn">Stop Speaking</button>
          <button type="button" class="btn btn-secondary btn-sm" id="toggle-mute-btn">${autoSpeakEnabled ? 'Mute AI Voice' : 'Unmute AI Voice'}</button>
          <select id="voice-speed-select" style="padding: 6px 10px; font-size: 0.82rem;">
            <option value="0.9" ${speechRate === 0.9 ? 'selected' : ''}>0.9x Speed</option>
            <option value="1" ${speechRate === 1.0 ? 'selected' : ''}>1.0x Speed</option>
            <option value="1.15" ${speechRate === 1.15 ? 'selected' : ''}>1.15x Speed</option>
          </select>
        </div>
      </div>

      <form id="submit-answer-form" class="form-stack">
        <div class="field">
          <label for="interview-answer-input">Your Answer (Speak via Mic or Type)</label>
          <textarea id="interview-answer-input" minlength="10" placeholder="Click 'Start Mic' to answer out loud, or type your response here (minimum 10 characters)..." required>${escapeHtml(q.candidateAnswer || '')}</textarea>
        </div>
        <div class="row-actions" style="justify-content: space-between;">
          <div class="row-actions">
            <button type="button" class="btn btn-secondary" id="interview-mic-btn">Start Mic</button>
            <button type="submit" class="btn btn-primary" id="submit-answer-btn">Submit &amp; Evaluate Answer</button>
          </div>
          <div class="row-actions">
            ${activeQuestionIndex < questions.length - 1 ? `<button type="button" class="btn btn-secondary" id="next-question-btn">Next Question</button>` : ''}
            <button type="button" class="btn btn-success" id="complete-session-btn" ${answeredCount === 0 ? 'disabled' : ''}>
              Finish Interview (${answeredCount}/${questions.length})
            </button>
          </div>
        </div>
      </form>

      ${evalBlockHtml}
    </div>
  `;

  startQuestionTimer();
  if (shouldSpeakQuestion && autoSpeakEnabled) {
    speakText(`Question ${q.questionOrder}. ${q.questionText}`);
  }

  roomEl.querySelectorAll('[data-q-index]').forEach((btn) => {
    btn.addEventListener('click', () => {
      stopVoiceInput();
      stopSpeaking();
      activeQuestionIndex = Number(btn.dataset.qIndex);
      renderActiveInterviewRoom(true);
    });
  });

  document.getElementById('replay-question-btn').addEventListener('click', () => {
    autoSpeakEnabled = true;
    speakText(`Question ${q.questionOrder}. ${q.questionText}`);
  });

  document.getElementById('stop-voice-btn').addEventListener('click', stopSpeaking);

  document.getElementById('toggle-mute-btn').addEventListener('click', () => {
    autoSpeakEnabled = !autoSpeakEnabled;
    if (!autoSpeakEnabled) stopSpeaking();
    document.getElementById('toggle-mute-btn').textContent = autoSpeakEnabled ? 'Mute AI Voice' : 'Unmute AI Voice';
  });

  document.getElementById('voice-speed-select').addEventListener('change', (e) => {
    speechRate = Number(e.target.value) || 1.0;
  });

  document.getElementById('interview-mic-btn').addEventListener('click', toggleVoiceInput);

  const nextBtn = document.getElementById('next-question-btn');
  if (nextBtn) {
    nextBtn.addEventListener('click', () => {
      stopVoiceInput();
      stopSpeaking();
      activeQuestionIndex = Math.min(questions.length - 1, activeQuestionIndex + 1);
      renderActiveInterviewRoom(true);
    });
  }

  document.getElementById('submit-answer-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    stopVoiceInput();
    stopSpeaking();

    const answerText = document.getElementById('interview-answer-input').value.trim();
    if (answerText.length < 10) {
      showToast('Please provide at least 10 characters for your answer', 'error');
      return;
    }

    const submitBtn = document.getElementById('submit-answer-btn');
    setButtonLoading(submitBtn, true, 'Evaluating Answer...');
    try {
      const response = await apiRequest(`/interviews/${activeSession.id}/answer`, {
        method: 'POST',
        body: JSON.stringify({ questionId: q.id, answer: answerText })
      });
      const updatedQuestion = response.data;
      activeSession.questions[activeQuestionIndex] = updatedQuestion;
      showToast(`Answer scored ${updatedQuestion.score}/100`, 'success');
      renderActiveInterviewRoom(false);
      if (autoSpeakEnabled && updatedQuestion.aiFeedback) {
        speakText(`You scored ${updatedQuestion.score} out of 100. ${updatedQuestion.aiFeedback}`);
      }
      await loadInterviewSessions();
    } catch (error) {
      showToast(error.message, 'error');
    } finally {
      setButtonLoading(submitBtn, false);
    }
  });

  document.getElementById('complete-session-btn').addEventListener('click', async () => {
    stopVoiceInput();
    stopSpeaking();
    const completeBtn = document.getElementById('complete-session-btn');
    setButtonLoading(completeBtn, true, 'Finalizing Report...');
    try {
      const response = await apiRequest(`/interviews/${activeSession.id}/complete`, { method: 'POST' });
      activeSession = response.data;
      showToast(`Interview completed! Overall Score: ${activeSession.overallScore}/100`, 'success');
      renderCompletedSessionCard(roomEl, activeSession);
      if (autoSpeakEnabled && activeSession.overallFeedback) {
        speakText(`Interview complete. Your overall score is ${activeSession.overallScore} out of 100. ${activeSession.overallFeedback}`);
      }
      await loadInterviewSessions();
    } catch (error) {
      showToast(error.message, 'error');
      setButtonLoading(completeBtn, false);
    }
  });
}

function renderCompletedSessionCard(roomEl, session) {
  const strengthsHtml = (session.strengths || []).map((item) => `<li>${escapeHtml(item)}</li>`).join('');
  const improvementsHtml = (session.improvementAreas || []).map((item) => `<li>${escapeHtml(item)}</li>`).join('');

  roomEl.innerHTML = `
    <div class="card">
      <div class="card-header">
        <div>
          <h3>Completed Interview Report — ${escapeHtml(session.targetRole)}</h3>
          <span class="muted small-text">${escapeHtml(session.interviewType)} &bull; ${escapeHtml(session.difficulty)}</span>
        </div>
        <span class="badge badge-success">Overall Score: ${session.overallScore}/100</span>
      </div>
      <div class="kpi-grid" style="margin-bottom: 16px;">
        <div class="kpi-card"><div class="kpi-label">Technical Score</div><div class="kpi-value">${session.technicalScore ?? 0}%</div></div>
        <div class="kpi-card"><div class="kpi-label">Completeness</div><div class="kpi-value">${session.completenessScore ?? 0}%</div></div>
        <div class="kpi-card"><div class="kpi-label">Clarity</div><div class="kpi-value">${session.clarityScore ?? 0}%</div></div>
        <div class="kpi-card"><div class="kpi-label">Answered</div><div class="kpi-value">${session.answeredQuestions}/${session.totalQuestions}</div></div>
      </div>
      <p style="margin-bottom: 14px;">${escapeHtml(session.overallFeedback || '')}</p>
      <div class="two-col">
        <div><strong>Strengths</strong><ul style="margin: 6px 0 0 18px;">${strengthsHtml}</ul></div>
        <div><strong>Improvement Areas</strong><ul style="margin: 6px 0 0 18px;">${improvementsHtml}</ul></div>
      </div>
    </div>
  `;
}

async function loadInterviewSessions() {
  const listEl = document.getElementById('interview-history-container');
  if (!listEl) return;

  try {
    const response = await apiRequest('/interviews');
    const sessions = response.data || [];
    if (sessions.length === 0) {
      listEl.innerHTML = `<div class="empty-state">No mock interviews yet. Start your first session above.</div>`;
      return;
    }

    listEl.innerHTML = sessions
      .map(
        (s) => `
          <div class="list-row">
            <div>
              <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap;">
                <strong>${escapeHtml(s.targetRole)}</strong>
                <span class="badge ${statusBadgeClass(s.status)}">${escapeHtml(s.status)}</span>
                ${s.overallScore !== null && s.overallScore !== undefined ? `<span class="badge badge-info">Score: ${s.overallScore}/100</span>` : ''}
              </div>
              <div class="muted small-text" style="margin-top: 4px;">
                ${escapeHtml(s.companyName || 'General Role')} &bull; ${escapeHtml(s.interviewType)} &bull; ${escapeHtml(s.difficulty)} &bull; ${s.answeredQuestions}/${s.totalQuestions} answered &bull; ${formatDate(s.startedAt)}
              </div>
            </div>
            <div class="row-actions">
              <button type="button" class="btn btn-secondary btn-sm" data-open-session="${s.id}">
                ${s.status === 'IN_PROGRESS' ? 'Resume' : 'Review'}
              </button>
              <button type="button" class="btn btn-danger btn-sm" data-delete-session="${s.id}">Delete</button>
            </div>
          </div>
        `
      )
      .join('');

    listEl.querySelectorAll('[data-open-session]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        try {
          const detailRes = await apiRequest(`/interviews/${btn.dataset.openSession}`);
          const detail = detailRes.data;
          if (detail.status === 'IN_PROGRESS') {
            activeSession = detail;
            const firstUnanswered = (detail.questions || []).findIndex((q) => !q.answeredAt);
            activeQuestionIndex = firstUnanswered >= 0 ? firstUnanswered : 0;
            renderActiveInterviewRoom(true);
            window.scrollTo({ top: 0, behavior: 'smooth' });
          } else {
            openSessionReviewModal(detail);
          }
        } catch (error) {
          showToast(error.message, 'error');
        }
      });
    });

    listEl.querySelectorAll('[data-delete-session]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        if (!window.confirm('Delete this interview session?')) return;
        try {
          await apiRequest(`/interviews/${btn.dataset.deleteSession}`, { method: 'DELETE' });
          if (activeSession && String(activeSession.id) === btn.dataset.deleteSession) {
            activeSession = null;
            const roomEl = document.getElementById('interview-room-container');
            if (roomEl) roomEl.innerHTML = '';
          }
          showToast('Interview session deleted', 'success');
          await loadInterviewSessions();
        } catch (error) {
          showToast(error.message, 'error');
        }
      });
    });
  } catch (error) {
    listEl.innerHTML = `<div class="empty-state">Error loading sessions: ${escapeHtml(error.message)}</div>`;
  }
}

function openSessionReviewModal(session) {
  const questionsHtml = (session.questions || [])
    .map(
      (q) => `
        <div class="list-row" style="flex-direction: column; align-items: stretch;">
          <div style="display: flex; justify-content: space-between; gap: 8px;">
            <strong>Q${q.questionOrder}: ${escapeHtml(q.focusSkill || q.category)}</strong>
            <span class="badge badge-info">${q.score !== null && q.score !== undefined ? `${q.score}/100` : 'Unanswered'}</span>
          </div>
          <p class="small-text">${escapeHtml(q.questionText)}</p>
          <div class="small-text muted"><strong>Your Answer:</strong> ${escapeHtml(q.candidateAnswer || 'Skipped')}</div>
          <div class="small-text"><strong>Feedback:</strong> ${escapeHtml(q.aiFeedback || 'N/A')}</div>
        </div>
      `
    )
    .join('');

  openModal(
    `Interview Review — ${session.targetRole} (${session.overallScore ?? 0}/100)`,
    `<p>${escapeHtml(session.overallFeedback || '')}</p><div class="item-list">${questionsHtml}</div>`
  );
}
