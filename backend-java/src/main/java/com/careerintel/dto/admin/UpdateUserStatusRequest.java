package com.careerintel.dto.admin;

import jakarta.validation.constraints.NotNull;

public record UpdateUserStatusRequest(
        @NotNull(message = "active flag is required")
        Boolean active
) {}
