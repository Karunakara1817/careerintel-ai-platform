package com.careerintel.service;

import com.careerintel.dto.application.JobApplicationDto;
import com.careerintel.dto.dashboard.DashboardSummaryDto;
import com.careerintel.dto.readiness.ReadinessAssessmentDto;
import com.careerintel.entity.ApplicationStatus;
import com.careerintel.entity.InterviewSession;
import com.careerintel.entity.InterviewStatus;
import com.careerintel.entity.Resume;
import com.careerintel.entity.ResumeAnalysis;
import com.careerintel.repository.InterviewSessionRepository;
import com.careerintel.repository.JobDescriptionRepository;
import com.careerintel.repository.ResumeAnalysisRepository;
import com.careerintel.repository.ResumeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private final ResumeRepository resumeRepository;
    private final JobDescriptionRepository jobDescriptionRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final InterviewSessionRepository interviewSessionRepository;
    private final ReadinessAssessmentService readinessAssessmentService;
    private final JobApplicationService jobApplicationService;

    public DashboardService(
            ResumeRepository resumeRepository,
            JobDescriptionRepository jobDescriptionRepository,
            ResumeAnalysisRepository resumeAnalysisRepository,
            InterviewSessionRepository interviewSessionRepository,
            ReadinessAssessmentService readinessAssessmentService,
            JobApplicationService jobApplicationService
    ) {
        this.resumeRepository = resumeRepository;
        this.jobDescriptionRepository = jobDescriptionRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.interviewSessionRepository = interviewSessionRepository;
        this.readinessAssessmentService = readinessAssessmentService;
        this.jobApplicationService = jobApplicationService;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryDto getSummary(Long userId) {
        List<Resume> resumes = resumeRepository.findAllByUserIdOrderByVersionNumberDesc(userId);
        long totalJobDescriptions = jobDescriptionRepository.findAllByUserIdOrderByCreatedAtDesc(userId).size();
        List<ResumeAnalysis> analyses = resumeAnalysisRepository.findAllByUserIdOrderByCreatedAtDesc(userId);
        List<InterviewSession> completedInterviews = interviewSessionRepository
                .findAllByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .filter(session -> session.getStatus() == InterviewStatus.COMPLETED)
                .toList();

        List<ReadinessAssessmentDto> assessments = readinessAssessmentService.listAssessments(userId, null);
        List<JobApplicationDto> applications = jobApplicationService.listApplications(userId, null);

        Integer avgQuality = averageOrNull(resumes.stream().map(Resume::getQualityScore).toList());
        Integer avgMatch = averageOrNull(analyses.stream().map(ResumeAnalysis::getMatchScore).toList());
        Integer avgInterview = averageOrNull(completedInterviews.stream().map(InterviewSession::getOverallScore).toList());
        Integer avgReadiness = averageOrNull(assessments.stream().map(ReadinessAssessmentDto::overallReadinessScore).toList());

        Integer highestReadiness = assessments.stream()
                .map(ReadinessAssessmentDto::overallReadinessScore)
                .max(Integer::compareTo)
                .orElse(null);

        Map<String, Long> statusBreakdown = new LinkedHashMap<>();
        for (ApplicationStatus status : ApplicationStatus.values()) {
            long count = applications.stream().filter(app -> app.status() == status).count();
            statusBreakdown.put(status.name(), count);
        }

        List<ReadinessAssessmentDto> recentAssessments = assessments.stream()
                .limit(5)
                .toList();

        List<JobApplicationDto> upcomingFollowUps = applications.stream()
                .filter(app -> app.nextFollowUpDate() != null)
                .filter(app -> app.status() != ApplicationStatus.REJECTED && app.status() != ApplicationStatus.WITHDRAWN)
                .sorted(Comparator.comparing(JobApplicationDto::nextFollowUpDate))
                .limit(5)
                .toList();

        return new DashboardSummaryDto(
                resumes.size(),
                totalJobDescriptions,
                analyses.size(),
                completedInterviews.size(),
                assessments.size(),
                applications.size(),
                avgQuality,
                avgMatch,
                avgInterview,
                avgReadiness,
                highestReadiness,
                statusBreakdown,
                recentAssessments,
                upcomingFollowUps
        );
    }

    private Integer averageOrNull(List<Integer> values) {
        List<Integer> valid = values.stream().filter(v -> v != null).toList();
        if (valid.isEmpty()) {
            return null;
        }
        double avg = valid.stream().mapToInt(Integer::intValue).average().orElse(0.0);
        return (int) Math.round(avg);
    }
}
