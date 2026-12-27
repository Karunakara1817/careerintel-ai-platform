package com.careerintel.dto.analysis;

import jakarta.validation.constraints.NotNull;

public record RunAnalysisRequest(
        Long resumeId,

        @NotNull(message = "jobDescriptionId is required")
        Long jobDescriptionId
) {}
