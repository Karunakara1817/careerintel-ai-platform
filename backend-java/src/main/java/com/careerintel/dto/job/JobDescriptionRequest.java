package com.careerintel.dto.job;

import com.careerintel.entity.EmploymentType;
import com.careerintel.entity.ExperienceLevel;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record JobDescriptionRequest(
        @NotBlank(message = "Company name is required")
        @Size(max = 150)
        String companyName,

        @NotBlank(message = "Role title is required")
        @Size(max = 160)
        String roleTitle,

        @Size(max = 120)
        String location,

        EmploymentType employmentType,

        ExperienceLevel experienceLevel,

        @DecimalMin(value = "0.0")
        @DecimalMax(value = "50.0")
        BigDecimal minExperienceYears,

        @NotBlank(message = "Job description text is required")
        @Size(min = 30, max = 20000, message = "Job description must be between 30 and 20000 characters")
        String rawDescription,

        List<String> requiredSkills,

        List<String> preferredSkills,

        @Size(max = 300)
        String sourceUrl
) {}
