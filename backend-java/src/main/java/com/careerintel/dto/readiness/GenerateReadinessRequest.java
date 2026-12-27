package com.careerintel.dto.readiness;

import jakarta.validation.constraints.NotNull;

public record GenerateReadinessRequest(
        @NotNull(message = "jobDescriptionId is required")
        Long jobDescriptionId,

        Long resumeAnalysisId,

        Long interviewSessionId
) {}
