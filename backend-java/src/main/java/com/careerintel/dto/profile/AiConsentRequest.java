package com.careerintel.dto.profile;

import jakarta.validation.constraints.NotNull;

public record AiConsentRequest(
        @NotNull(message = "aiConsentGranted is required")
        Boolean aiConsentGranted
) {}
