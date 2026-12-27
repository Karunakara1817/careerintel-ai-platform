package com.careerintel.dto.profile;

import com.careerintel.entity.SkillCategory;
import com.careerintel.entity.SkillProficiency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserSkillRequest(
        @NotBlank(message = "Skill name is required")
        @Size(max = 100)
        String skillName,

        SkillCategory category,

        SkillProficiency proficiency,

        @Size(max = 500)
        String evidenceNote
) {}
