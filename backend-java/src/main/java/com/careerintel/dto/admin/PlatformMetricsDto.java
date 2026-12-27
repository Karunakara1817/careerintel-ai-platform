package com.careerintel.dto.admin;

import java.util.List;

public record PlatformMetricsDto(
        long totalUsers,
        long activeUsers,
        long totalCandidates,
        long totalAdmins,
        long totalResumes,
        long totalJobDescriptions,
        long totalResumeAnalyses,
        long totalInterviewSessions,
        long completedInterviewSessions,
        long totalReadinessAssessments,
        long totalJobApplications,
        long totalCatalogSkills,
        List<AdminUserDto> recentUsers
) {}
