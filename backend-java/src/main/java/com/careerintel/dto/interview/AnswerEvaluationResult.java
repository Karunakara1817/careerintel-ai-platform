package com.careerintel.dto.interview;

public record AnswerEvaluationResult(
        int technicalAccuracyScore,
        int clarityScore,
        int completenessScore,
        int overallScore,
        String feedback,
        String sampleStrongAnswer,
        boolean aiGenerated
) {}
