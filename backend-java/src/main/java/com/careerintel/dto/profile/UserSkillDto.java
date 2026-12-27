package com.careerintel.dto.profile;

import com.careerintel.entity.SkillCategory;
import com.careerintel.entity.SkillProficiency;

public record UserSkillDto(
        Long id,
        Long skillId,
        String skillName,
        SkillCategory category,
        SkillProficiency proficiency,
        String evidenceNote
) {}
