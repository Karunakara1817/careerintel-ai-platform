package com.careerintel.dto.admin;

import com.careerintel.entity.SkillCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminSkillRequest(
        @NotBlank(message = "Skill name is required")
        @Size(max = 100, message = "Skill name cannot exceed 100 characters")
        String name,

        @NotNull(message = "Skill category is required")
        SkillCategory category
) {}
