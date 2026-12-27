package com.careerintel.dto.profile;

import java.time.LocalDate;

public record ProjectDto(
        Long id,
        String title,
        String description,
        String techStack,
        String repoUrl,
        String liveUrl,
        LocalDate startDate,
        LocalDate endDate
) {}
