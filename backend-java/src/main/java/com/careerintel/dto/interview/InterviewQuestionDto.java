package com.careerintel.dto.interview;

import java.time.LocalDateTime;
import java.util.List;

public record InterviewQuestionDto(
        Long id,
        Integer questionOrder,
        String category,
        String focusSkill,
        String questionText,
        List<String> expectedKeyPoints,
        String candidateAnswer,
        Integer score,
        Integer technicalAccuracyScore,
        Integer clarityScore,
        Integer completenessScore,
        String aiFeedback,
        String sampleStrongAnswer,
        LocalDateTime answeredAt
) {}
