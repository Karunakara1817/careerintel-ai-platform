package com.careerintel.dto.profile;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ProjectRequest(
        @NotBlank(message = "Project title is required")
        @Size(max = 150)
        String title,

        @NotBlank(message = "Project description is required")
        @Size(max = 3000)
        String description,

        @Size(max = 300)
        String techStack,

        @Size(max = 255)
        String repoUrl,

        @Size(max = 255)
        String liveUrl,

        LocalDate startDate,

        LocalDate endDate
) {}
