package com.careerintel.dto.resume;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResumeUpdateRequest(
        @NotBlank(message = "Resume title is required")
        @Size(max = 160, message = "Title cannot exceed 160 characters")
        String title,

        @Size(max = 120, message = "Target role cannot exceed 120 characters")
        String targetRole
) {}
