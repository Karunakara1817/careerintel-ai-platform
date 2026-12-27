package com.careerintel.dto.profile;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EducationRequest(
        @NotBlank(message = "Institution is required")
        @Size(max = 180)
        String institution,

        @NotBlank(message = "Degree is required")
        @Size(max = 120)
        String degree,

        @Size(max = 120)
        String fieldOfStudy,

        @NotNull(message = "Start year is required")
        @Min(1950)
        @Max(2100)
        Integer startYear,

        @Min(1950)
        @Max(2100)
        Integer endYear,

        boolean current,

        @Size(max = 30)
        String gradeOrCgpa
) {}
