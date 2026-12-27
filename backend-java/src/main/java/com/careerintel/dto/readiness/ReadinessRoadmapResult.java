package com.careerintel.dto.readiness;

import java.util.List;

public record ReadinessRoadmapResult(
        String summary,
        List<String> priorityActions,
        List<String> keyRisks,
        boolean aiGenerated
) {}
