package com.careerintel.service;

import com.careerintel.dto.readiness.GenerateReadinessRequest;
import com.careerintel.dto.readiness.ReadinessAssessmentDto;
import com.careerintel.dto.readiness.ReadinessRoadmapResult;
import com.careerintel.entity.InterviewSession;
import com.careerintel.entity.InterviewStatus;
import com.careerintel.entity.JobDescription;
import com.careerintel.entity.ReadinessAssessment;
import com.careerintel.entity.ReadinessTier;
import com.careerintel.entity.Resume;
import com.careerintel.entity.ResumeAnalysis;
import com.careerintel.entity.User;
import com.careerintel.exception.BadRequestException;
import com.careerintel.exception.ResourceNotFoundException;
import com.careerintel.repository.InterviewSessionRepository;
import com.careerintel.repository.JobDescriptionRepository;
import com.careerintel.repository.ReadinessAssessmentRepository;
import com.careerintel.repository.ResumeAnalysisRepository;
import com.careerintel.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

@Service
public class ReadinessAssessmentService {

    private static final String ITEM_DELIMITER = " || ";

    private final ReadinessAssessmentRepository readinessRepository;
    private final UserRepository userRepository;
    private final JobDescriptionRepository jobDescriptionRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final InterviewSessionRepository interviewSessionRepository;
    private final SkillExtractionService skillExtractionService;
    private final GeminiReadinessService geminiReadinessService;

    @Value("${app.readiness.resume-match-weight:0.40}")
    private double resumeMatchWeight;

    @Value("${app.readiness.interview-weight:0.50}")
    private double interviewWeight;

    @Value("${app.readiness.resume-quality-weight:0.10}")
    private double resumeQualityWeight;

    public ReadinessAssessmentService(
            ReadinessAssessmentRepository readinessRepository,
            UserRepository userRepository,
            JobDescriptionRepository jobDescriptionRepository,
            ResumeAnalysisRepository resumeAnalysisRepository,
            InterviewSessionRepository interviewSessionRepository,
            SkillExtractionService skillExtractionService,
            GeminiReadinessService geminiReadinessService
    ) {
        this.readinessRepository = readinessRepository;
        this.userRepository = userRepository;
        this.jobDescriptionRepository = jobDescriptionRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.interviewSessionRepository = interviewSessionRepository;
        this.skillExtractionService = skillExtractionService;
        this.geminiReadinessService = geminiReadinessService;
    }

    @Transactional
    public ReadinessAssessmentDto generateAssessment(Long userId, GenerateReadinessRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        JobDescription jd = jobDescriptionRepository.findByIdAndUserId(request.jobDescriptionId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Job description not found"));

        ResumeAnalysis analysis = resolveResumeAnalysis(userId, jd.getId(), request.resumeAnalysisId());
        InterviewSession interview = resolveCompletedInterview(userId, jd.getId(), request.interviewSessionId());
        Resume resume = analysis.getResume();

        int matchScore = analysis.getMatchScore();
        int interviewScore = interview.getOverallScore() != null ? interview.getOverallScore() : 0;
        int qualityScore = resume.getQualityScore();

        int overallReadiness = computeWeightedReadiness(matchScore, interviewScore, qualityScore);
        ReadinessTier tier = determineTier(overallReadiness);

        List<String> missingRequired = skillExtractionService.splitComma(analysis.getMissingRequiredSkills());
        List<String> interviewImprovements = splitItems(interview.getImprovementAreas());

        ReadinessRoadmapResult roadmap = geminiReadinessService.generateRoadmap(
                user.isAiConsentGranted(),
                jd.getCompanyName(),
                jd.getRoleTitle(),
                overallReadiness,
                tier,
                matchScore,
                interviewScore,
                qualityScore,
                missingRequired,
                interviewImprovements
        );

        ReadinessAssessment assessment = ReadinessAssessment.builder()
                .user(user)
                .resume(resume)
                .jobDescription(jd)
                .resumeAnalysis(analysis)
                .interviewSession(interview)
                .resumeMatchScore(matchScore)
                .interviewScore(interviewScore)
                .resumeQualityScore(qualityScore)
                .overallReadinessScore(overallReadiness)
                .readinessTier(tier)
                .aiRoadmapSummary(roadmap.summary())
                .priorityActions(joinItems(roadmap.priorityActions()))
                .keyRisks(joinItems(roadmap.keyRisks()))
                .aiGenerated(roadmap.aiGenerated())
                .build();

        return toDto(readinessRepository.save(assessment));
    }

    @Transactional(readOnly = true)
    public List<ReadinessAssessmentDto> listAssessments(Long userId, Long jobDescriptionId) {
        List<ReadinessAssessment> records = jobDescriptionId != null
                ? readinessRepository.findAllByUserIdAndJobDescriptionIdOrderByCreatedAtDesc(userId, jobDescriptionId)
                : readinessRepository.findAllByUserIdOrderByCreatedAtDesc(userId);
        return records.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public ReadinessAssessmentDto getAssessment(Long userId, Long assessmentId) {
        ReadinessAssessment assessment = readinessRepository.findByIdAndUserId(assessmentId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Readiness assessment not found"));
        return toDto(assessment);
    }

    @Transactional
    public void deleteAssessment(Long userId, Long assessmentId) {
        ReadinessAssessment assessment = readinessRepository.findByIdAndUserId(assessmentId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Readiness assessment not found"));
        readinessRepository.delete(assessment);
    }

    private ResumeAnalysis resolveResumeAnalysis(Long userId, Long jobDescriptionId, Long analysisId) {
        if (analysisId != null) {
            ResumeAnalysis analysis = resumeAnalysisRepository.findByIdAndUserId(analysisId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Resume analysis not found"));
            if (!analysis.getJobDescription().getId().equals(jobDescriptionId)) {
                throw new BadRequestException("Selected resume analysis does not belong to the specified job description");
            }
            return analysis;
        }
        return resumeAnalysisRepository
                .findAllByUserIdAndJobDescriptionIdOrderByCreatedAtDesc(userId, jobDescriptionId)
                .stream()
                .findFirst()
                .orElseThrow(() -> new BadRequestException(
                        "Run a resume-to-JD analysis for this job description before generating a readiness assessment"
                ));
    }

    private InterviewSession resolveCompletedInterview(Long userId, Long jobDescriptionId, Long sessionId) {
        if (sessionId != null) {
            InterviewSession session = interviewSessionRepository.findByIdAndUserId(sessionId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Interview session not found"));
            if (session.getStatus() != InterviewStatus.COMPLETED) {
                throw new BadRequestException("Selected interview session must be completed before readiness scoring");
            }
            return session;
        }

        return interviewSessionRepository
                .findAllByUserIdAndJobDescriptionIdOrderByCreatedAtDesc(userId, jobDescriptionId)
                .stream()
                .filter(session -> session.getStatus() == InterviewStatus.COMPLETED)
                .findFirst()
                .or(() -> interviewSessionRepository.findAllByUserIdOrderByCreatedAtDesc(userId)
                        .stream()
                        .filter(session -> session.getStatus() == InterviewStatus.COMPLETED)
                        .findFirst())
                .orElseThrow(() -> new BadRequestException(
                        "Complete at least one mock interview session before generating a readiness assessment"
                ));
    }

    private int computeWeightedReadiness(int matchScore, int interviewScore, int qualityScore) {
        double weightSum = resumeMatchWeight + interviewWeight + resumeQualityWeight;
        if (weightSum <= 0.0) {
            weightSum = 1.0;
        }
        double weighted = (
                (matchScore * resumeMatchWeight)
                        + (interviewScore * interviewWeight)
                        + (qualityScore * resumeQualityWeight)
        ) / weightSum;
        return (int) Math.round(Math.max(0.0, Math.min(100.0, weighted)));
    }

    private ReadinessTier determineTier(int score) {
        if (score >= 80) {
            return ReadinessTier.JOB_READY;
        }
        if (score >= 65) {
            return ReadinessTier.ALMOST_READY;
        }
        if (score >= 45) {
            return ReadinessTier.NEEDS_PREPARATION;
        }
        return ReadinessTier.NOT_READY;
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

    private ReadinessAssessmentDto toDto(ReadinessAssessment assessment) {
        return new ReadinessAssessmentDto(
                assessment.getId(),
                assessment.getResume().getId(),
                assessment.getResume().getTitle(),
                assessment.getResume().getVersionNumber(),
                assessment.getJobDescription().getId(),
                assessment.getJobDescription().getCompanyName(),
                assessment.getJobDescription().getRoleTitle(),
                assessment.getResumeAnalysis().getId(),
                assessment.getInterviewSession().getId(),
                assessment.getResumeMatchScore(),
                assessment.getInterviewScore(),
                assessment.getResumeQualityScore(),
                assessment.getOverallReadinessScore(),
                assessment.getReadinessTier(),
                resumeMatchWeight,
                interviewWeight,
                resumeQualityWeight,
                assessment.getAiRoadmapSummary(),
                splitItems(assessment.getPriorityActions()),
                splitItems(assessment.getKeyRisks()),
                assessment.isAiGenerated(),
                assessment.getCreatedAt()
        );
    }
}
