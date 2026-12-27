package com.careerintel.dto.interview;

import com.careerintel.entity.InterviewDifficulty;
import com.careerintel.entity.InterviewStatus;
import com.careerintel.entity.InterviewType;

import java.time.LocalDateTime;
import java.util.List;

public record InterviewSessionDetailDto(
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
        String overallFeedback,
        List<String> strengths,
        List<String> improvementAreas,
        boolean aiGenerated,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        List<InterviewQuestionDto> questions
) {}
