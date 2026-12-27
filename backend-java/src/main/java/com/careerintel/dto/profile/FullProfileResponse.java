package com.careerintel.dto.profile;

import com.careerintel.dto.auth.UserSummaryDto;

import java.util.List;

public record FullProfileResponse(
        UserSummaryDto user,
        ProfileResponse profile,
        List<EducationDto> education,
        List<UserSkillDto> skills,
        List<ProjectDto> projects,
        List<ExperienceDto> experiences
) {}
