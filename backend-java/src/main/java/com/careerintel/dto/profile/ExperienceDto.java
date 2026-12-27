package com.careerintel.dto.profile;

import com.careerintel.entity.ExperienceType;

import java.time.LocalDate;

public record ExperienceDto(
        Long id,
        String companyName,
        String roleTitle,
        ExperienceType experienceType,
        String location,
        LocalDate startDate,
        LocalDate endDate,
        boolean current,
        String description
) {}
