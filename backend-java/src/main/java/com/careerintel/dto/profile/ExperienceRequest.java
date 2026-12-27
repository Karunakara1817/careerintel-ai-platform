package com.careerintel.dto.profile;

import com.careerintel.entity.ExperienceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ExperienceRequest(
        @NotBlank(message = "Company name is required")
        @Size(max = 150)
        String companyName,

        @NotBlank(message = "Role title is required")
        @Size(max = 150)
        String roleTitle,

        ExperienceType experienceType,

        @Size(max = 120)
        String location,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        LocalDate endDate,

        boolean current,

        @Size(max = 3000)
        String description
) {}
