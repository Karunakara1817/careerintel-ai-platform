package com.careerintel.service;

import com.careerintel.dto.interview.AnswerEvaluationResult;
import com.careerintel.dto.interview.GeneratedQuestionItem;
import com.careerintel.dto.interview.InterviewQuestionDto;
import com.careerintel.dto.interview.InterviewSessionDetailDto;
import com.careerintel.dto.interview.InterviewSessionSummaryDto;
import com.careerintel.dto.interview.SessionSummaryResult;
import com.careerintel.dto.interview.StartInterviewRequest;
import com.careerintel.dto.interview.SubmitAnswerRequest;
import com.careerintel.entity.InterviewDifficulty;
import com.careerintel.entity.InterviewQuestion;
import com.careerintel.entity.InterviewSession;
import com.careerintel.entity.InterviewStatus;
import com.careerintel.entity.InterviewType;
import com.careerintel.entity.JobDescription;
import com.careerintel.entity.Resume;
import com.careerintel.entity.User;
import com.careerintel.exception.BadRequestException;
import com.careerintel.exception.ResourceNotFoundException;
import com.careerintel.repository.InterviewQuestionRepository;
import com.careerintel.repository.InterviewSessionRepository;
import com.careerintel.repository.JobDescriptionRepository;
import com.careerintel.repository.ResumeRepository;
import com.careerintel.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class InterviewService {

    private static final String ITEM_DELIMITER = " || ";

    private final InterviewSessionRepository sessionRepository;
    private final InterviewQuestionRepository questionRepository;
    private final UserRepository userRepository;
    private final ResumeRepository resumeRepository;
    private final JobDescriptionRepository jobDescriptionRepository;
    private final SkillExtractionService skillExtractionService;
    private final GeminiInterviewService geminiInterviewService;

    public InterviewService(
            InterviewSessionRepository sessionRepository,
            InterviewQuestionRepository questionRepository,
            UserRepository userRepository,
            ResumeRepository resumeRepository,
            JobDescriptionRepository jobDescriptionRepository,
            SkillExtractionService skillExtractionService,
            GeminiInterviewService geminiInterviewService
    ) {
        this.sessionRepository = sessionRepository;
        this.questionRepository = questionRepository;
        this.userRepository = userRepository;
        this.resumeRepository = resumeRepository;
        this.jobDescriptionRepository = jobDescriptionRepository;
        this.skillExtractionService = skillExtractionService;
        this.geminiInterviewService = geminiInterviewService;
    }

    @Transactional
    public InterviewSessionDetailDto startSession(Long userId, StartInterviewRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Resume resume = resolveOptionalResume(userId, request.resumeId());
        JobDescription jd = resolveOptionalJobDescription(userId, request.jobDescriptionId());

        String targetRole = resolveTargetRole(request.targetRole(), jd, resume);
        InterviewType type = request.interviewType() != null ? request.interviewType() : InterviewType.MIXED;
        InterviewDifficulty difficulty = request.difficulty() != null
                ? request.difficulty()
                : InterviewDifficulty.MEDIUM;
        int questionCount = request.questionCount() != null ? request.questionCount() : 5;

        List<String> focusSkills = collectFocusSkills(jd, resume);
        String resumeText = resume != null ? resume.getRawText() : "";
        String jdText = jd != null ? jd.getRawDescription() : "";
        String companyName = jd != null ? jd.getCompanyName() : null;

        GeminiInterviewService.QuestionGenerationBundle bundle = geminiInterviewService.generateQuestions(
                user.isAiConsentGranted(),
                targetRole,
                companyName,
                type,
                difficulty,
                questionCount,
                focusSkills,
                resumeText,
                jdText
        );

        InterviewSession session = InterviewSession.builder()
                .user(user)
                .resume(resume)
                .jobDescription(jd)
                .targetRole(targetRole)
                .interviewType(type)
                .difficulty(difficulty)
                .status(InterviewStatus.IN_PROGRESS)
                .totalQuestions(bundle.questions().size())
                .answeredQuestions(0)
                .aiGenerated(bundle.aiGenerated())
                .startedAt(LocalDateTime.now())
                .build();

        InterviewSession savedSession = sessionRepository.save(session);

        List<InterviewQuestion> savedQuestions = new ArrayList<>();
        int order = 1;
        for (GeneratedQuestionItem item : bundle.questions()) {
            InterviewQuestion question = InterviewQuestion.builder()
                    .session(savedSession)
                    .questionOrder(order++)
                    .category(item.category())
                    .focusSkill(item.focusSkill())
                    .questionText(item.questionText())
                    .expectedKeyPoints(joinItems(item.expectedKeyPoints()))
                    .build();
            savedQuestions.add(questionRepository.save(question));
        }

        return toDetailDto(savedSession, savedQuestions);
    }

    @Transactional
    public InterviewQuestionDto submitAnswer(Long userId, Long sessionId, SubmitAnswerRequest request) {
        InterviewSession session = getOwnedSession(userId, sessionId);
        if (session.getStatus() != InterviewStatus.IN_PROGRESS) {
            throw new BadRequestException("Answers can only be submitted to an active in-progress interview session");
        }

        InterviewQuestion question = questionRepository.findByIdAndSessionId(request.questionId(), sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview question not found in this session"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<String> expectedPoints = splitItems(question.getExpectedKeyPoints());
        AnswerEvaluationResult evaluation = geminiInterviewService.evaluateAnswer(
                user.isAiConsentGranted(),
                session.getTargetRole(),
                session.getDifficulty(),
                question.getQuestionText(),
                question.getFocusSkill(),
                expectedPoints,
                request.answer().trim()
        );

        question.setCandidateAnswer(request.answer().trim());
        question.setTechnicalAccuracyScore(evaluation.technicalAccuracyScore());
        question.setClarityScore(evaluation.clarityScore());
        question.setCompletenessScore(evaluation.completenessScore());
        question.setScore(evaluation.overallScore());
        question.setAiFeedback(evaluation.feedback());
        question.setSampleStrongAnswer(evaluation.sampleStrongAnswer());
        question.setAnsweredAt(LocalDateTime.now());

        InterviewQuestion savedQuestion = questionRepository.save(question);
        recalculateRunningProgress(session);

        return toQuestionDto(savedQuestion);
    }

    @Transactional
    public InterviewSessionDetailDto completeSession(Long userId, Long sessionId) {
        InterviewSession session = getOwnedSession(userId, sessionId);
        if (session.getStatus() == InterviewStatus.COMPLETED) {
            List<InterviewQuestion> existingQuestions = questionRepository.findAllBySessionIdOrderByQuestionOrderAsc(sessionId);
            return toDetailDto(session, existingQuestions);
        }

        List<InterviewQuestion> questions = questionRepository.findAllBySessionIdOrderByQuestionOrderAsc(sessionId);
        int answeredCount = (int) questions.stream().filter(q -> q.getAnsweredAt() != null).count();
        if (answeredCount == 0) {
            throw new BadRequestException("Submit at least one answer before completing the mock interview");
        }

        int totalCount = Math.max(1, questions.size());
        int totalOverall = 0;
        int totalTechnical = 0;
        int totalClarity = 0;
        int totalCompleteness = 0;

        for (InterviewQuestion q : questions) {
            totalOverall += q.getScore() != null ? q.getScore() : 0;
            totalTechnical += q.getTechnicalAccuracyScore() != null ? q.getTechnicalAccuracyScore() : 0;
            totalClarity += q.getClarityScore() != null ? q.getClarityScore() : 0;
            totalCompleteness += q.getCompletenessScore() != null ? q.getCompletenessScore() : 0;
        }

        int finalOverall = (int) Math.round((double) totalOverall / totalCount);
        int finalTechnical = (int) Math.round((double) totalTechnical / totalCount);
        int finalClarity = (int) Math.round((double) totalClarity / totalCount);
        int finalCompleteness = (int) Math.round((double) totalCompleteness / totalCount);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        SessionSummaryResult summary = geminiInterviewService.generateSessionSummary(
                user.isAiConsentGranted(),
                session.getTargetRole(),
                finalOverall,
                finalTechnical,
                finalClarity,
                finalCompleteness,
                questions
        );

        session.setAnsweredQuestions(answeredCount);
        session.setOverallScore(finalOverall);
        session.setTechnicalScore(finalTechnical);
        session.setClarityScore(finalClarity);
        session.setCompletenessScore(finalCompleteness);
        session.setOverallFeedback(summary.overallFeedback());
        session.setStrengths(joinItems(summary.strengths()));
        session.setImprovementAreas(joinItems(summary.improvementAreas()));
        session.setAiGenerated(session.isAiGenerated() || summary.aiGenerated());
        session.setStatus(InterviewStatus.COMPLETED);
        session.setCompletedAt(LocalDateTime.now());

        InterviewSession saved = sessionRepository.save(session);
        return toDetailDto(saved, questions);
    }

    @Transactional(readOnly = true)
    public List<InterviewSessionSummaryDto> listSessions(Long userId, Long jobDescriptionId) {
        List<InterviewSession> sessions = jobDescriptionId != null
                ? sessionRepository.findAllByUserIdAndJobDescriptionIdOrderByCreatedAtDesc(userId, jobDescriptionId)
                : sessionRepository.findAllByUserIdOrderByCreatedAtDesc(userId);
        return sessions.stream().map(this::toSummaryDto).toList();
    }

    @Transactional(readOnly = true)
    public InterviewSessionDetailDto getSessionDetail(Long userId, Long sessionId) {
        InterviewSession session = getOwnedSession(userId, sessionId);
        List<InterviewQuestion> questions = questionRepository.findAllBySessionIdOrderByQuestionOrderAsc(sessionId);
        return toDetailDto(session, questions);
    }

    @Transactional
    public void deleteSession(Long userId, Long sessionId) {
        InterviewSession session = getOwnedSession(userId, sessionId);
        questionRepository.deleteAllBySessionId(sessionId);
        sessionRepository.delete(session);
    }

    private void recalculateRunningProgress(InterviewSession session) {
        List<InterviewQuestion> questions = questionRepository.findAllBySessionIdOrderByQuestionOrderAsc(session.getId());
        List<InterviewQuestion> answered = questions.stream()
                .filter(q -> q.getAnsweredAt() != null)
                .toList();

        session.setAnsweredQuestions(answered.size());
        if (!answered.isEmpty()) {
            int avgOverall = (int) Math.round(
                    answered.stream().mapToInt(q -> q.getScore() != null ? q.getScore() : 0).average().orElse(0)
            );
            int avgTech = (int) Math.round(
                    answered.stream().mapToInt(q -> q.getTechnicalAccuracyScore() != null ? q.getTechnicalAccuracyScore() : 0).average().orElse(0)
            );
            int avgClarity = (int) Math.round(
                    answered.stream().mapToInt(q -> q.getClarityScore() != null ? q.getClarityScore() : 0).average().orElse(0)
            );
            int avgCompleteness = (int) Math.round(
                    answered.stream().mapToInt(q -> q.getCompletenessScore() != null ? q.getCompletenessScore() : 0).average().orElse(0)
            );
            session.setOverallScore(avgOverall);
            session.setTechnicalScore(avgTech);
            session.setClarityScore(avgClarity);
            session.setCompletenessScore(avgCompleteness);
        }
        sessionRepository.save(session);
    }

    private InterviewSession getOwnedSession(Long userId, Long sessionId) {
        return sessionRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview session not found"));
    }

    private Resume resolveOptionalResume(Long userId, Long resumeId) {
        if (resumeId != null) {
            return resumeRepository.findByIdAndUserId(resumeId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Resume version not found"));
        }
        return resumeRepository.findByUserIdAndPrimaryResumeTrue(userId).orElse(null);
    }

    private JobDescription resolveOptionalJobDescription(Long userId, Long jobDescriptionId) {
        if (jobDescriptionId == null) {
            return null;
        }
        return jobDescriptionRepository.findByIdAndUserId(jobDescriptionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Job description not found"));
    }

    private String resolveTargetRole(String requestedRole, JobDescription jd, Resume resume) {
        if (requestedRole != null && !requestedRole.isBlank()) {
            return requestedRole.trim();
        }
        if (jd != null && jd.getRoleTitle() != null && !jd.getRoleTitle().isBlank()) {
            return jd.getRoleTitle().trim();
        }
        if (resume != null && resume.getTargetRole() != null && !resume.getTargetRole().isBlank()) {
            return resume.getTargetRole().trim();
        }
        return "Software Developer";
    }

    private List<String> collectFocusSkills(JobDescription jd, Resume resume) {
        Set<String> skills = new LinkedHashSet<>();
        if (jd != null) {
            skills.addAll(skillExtractionService.splitComma(jd.getRequiredSkills()));
            skills.addAll(skillExtractionService.splitComma(jd.getPreferredSkills()));
        }
        if (resume != null) {
            skills.addAll(skillExtractionService.splitComma(resume.getExtractedSkills()));
        }
        return new ArrayList<>(skills);
    }

    private String joinItems(List<String> items) {
        if (items == null || items.isEmpty()) {
            return "";
        }
        return String.join(ITEM_DELIMITER, items);
    }

    private List<String> splitItems(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split("\\|\\|"))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    private InterviewQuestionDto toQuestionDto(InterviewQuestion question) {
        return new InterviewQuestionDto(
                question.getId(),
                question.getQuestionOrder(),
                question.getCategory(),
                question.getFocusSkill(),
                question.getQuestionText(),
                splitItems(question.getExpectedKeyPoints()),
                question.getCandidateAnswer(),
                question.getScore(),
                question.getTechnicalAccuracyScore(),
                question.getClarityScore(),
                question.getCompletenessScore(),
                question.getAiFeedback(),
                question.getSampleStrongAnswer(),
                question.getAnsweredAt()
        );
    }

    private InterviewSessionSummaryDto toSummaryDto(InterviewSession session) {
        return new InterviewSessionSummaryDto(
                session.getId(),
                session.getResume() != null ? session.getResume().getId() : null,
                session.getJobDescription() != null ? session.getJobDescription().getId() : null,
                session.getJobDescription() != null ? session.getJobDescription().getCompanyName() : null,
                session.getTargetRole(),
                session.getInterviewType(),
                session.getDifficulty(),
                session.getStatus(),
                session.getTotalQuestions(),
                session.getAnsweredQuestions(),
                session.getOverallScore(),
                session.getTechnicalScore(),
                session.getClarityScore(),
                session.getCompletenessScore(),
                session.isAiGenerated(),
                session.getStartedAt(),
                session.getCompletedAt()
        );
    }

    private InterviewSessionDetailDto toDetailDto(InterviewSession session, List<InterviewQuestion> questions) {
        return new InterviewSessionDetailDto(
                session.getId(),
                session.getResume() != null ? session.getResume().getId() : null,
                session.getJobDescription() != null ? session.getJobDescription().getId() : null,
                session.getJobDescription() != null ? session.getJobDescription().getCompanyName() : null,
                session.getTargetRole(),
                session.getInterviewType(),
                session.getDifficulty(),
                session.getStatus(),
                session.getTotalQuestions(),
                session.getAnsweredQuestions(),
                session.getOverallScore(),
                session.getTechnicalScore(),
                session.getClarityScore(),
                session.getCompletenessScore(),
                session.getOverallFeedback(),
                splitItems(session.getStrengths()),
                splitItems(session.getImprovementAreas()),
                session.isAiGenerated(),
                session.getStartedAt(),
                session.getCompletedAt(),
                questions.stream().map(this::toQuestionDto).toList()
        );
    }
}
