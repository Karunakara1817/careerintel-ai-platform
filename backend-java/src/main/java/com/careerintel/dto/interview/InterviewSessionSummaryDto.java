package com.careerintel.dto.interview;

import com.careerintel.entity.InterviewDifficulty;
import com.careerintel.entity.InterviewStatus;
import com.careerintel.entity.InterviewType;

import java.time.LocalDateTime;

public record InterviewSessionSummaryDto(
        Long id,
        Long resumeId,
        Long jobDescriptionId,
        String companyName,
        String targetRole,
        InterviewType interviewType,
        InterviewDifficulty difficulty,
        InterviewStatus status,
        Integer totalQuestions,
        Integer answeredQuestions,
        Integer overallScore,
        Integer technicalScore,
        Integer clarityScore,
        Integer completenessScore,
        boolean aiGenerated,
        LocalDateTime startedAt,
        LocalDateTime completedAt
) {}
