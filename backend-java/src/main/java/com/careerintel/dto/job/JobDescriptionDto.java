package com.careerintel.dto.job;

import com.careerintel.entity.EmploymentType;
import com.careerintel.entity.ExperienceLevel;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record JobDescriptionDto(
        Long id,
        String companyName,
        String roleTitle,
        String location,
        EmploymentType employmentType,
        ExperienceLevel experienceLevel,
        BigDecimal minExperienceYears,
        String rawDescription,
        List<String> requiredSkills,
        List<String> preferredSkills,
        String sourceUrl,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
