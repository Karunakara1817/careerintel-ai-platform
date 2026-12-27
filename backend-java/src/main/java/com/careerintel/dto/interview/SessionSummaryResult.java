package com.careerintel.dto.interview;

import java.util.List;

public record SessionSummaryResult(
        String overallFeedback,
        List<String> strengths,
        List<String> improvementAreas,
        boolean aiGenerated
) {}
