package com.careerintel.dto.analysis;

import java.util.List;

public record AiExplanationResult(
        String summary,
        List<String> strengths,
        List<String> gaps,
        List<String> recommendations,
        boolean aiGenerated
) {}
