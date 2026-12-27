package com.careerintel.dto.admin;

import com.careerintel.entity.SkillCategory;

import java.time.LocalDateTime;

public record AdminSkillDto(
        Long id,
        String name,
        String normalizedName,
        SkillCategory category,
        long candidateUsageCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
