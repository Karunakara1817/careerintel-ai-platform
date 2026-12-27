package com.careerintel.dto.dashboard;

import com.careerintel.dto.application.JobApplicationDto;
import com.careerintel.dto.readiness.ReadinessAssessmentDto;

import java.util.List;
import java.util.Map;

public record DashboardSummaryDto(
        long totalResumes,
        long totalJobDescriptions,
        long totalAnalyses,
        long completedInterviews,
        long totalReadinessAssessments,
        long totalApplications,
        Integer averageResumeQualityScore,
        Integer averageMatchScore,
        Integer averageInterviewScore,
        Integer averageReadinessScore,
        Integer highestReadinessScore,
        Map<String, Long> applicationsByStatus,
        List<ReadinessAssessmentDto> recentReadinessAssessments,
        List<JobApplicationDto> upcomingFollowUps
) {}
