package com.careerintel.dto.readiness;

import com.careerintel.entity.ReadinessTier;

import java.time.LocalDateTime;
import java.util.List;

public record ReadinessAssessmentDto(
        Long id,
        Long resumeId,
        String resumeTitle,
        Integer resumeVersion,
        Long jobDescriptionId,
        String companyName,
        String roleTitle,
        Long resumeAnalysisId,
        Long interviewSessionId,
        Integer resumeMatchScore,
        Integer interviewScore,
        Integer resumeQualityScore,
        Integer overallReadinessScore,
        ReadinessTier readinessTier,
        double resumeMatchWeight,
        double interviewWeight,
        double resumeQualityWeight,
        String aiRoadmapSummary,
        List<String> priorityActions,
        List<String> keyRisks,
        boolean aiGenerated,
        LocalDateTime createdAt
) {}
