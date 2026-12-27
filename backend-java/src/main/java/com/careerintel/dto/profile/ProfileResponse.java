package com.careerintel.dto.profile;

import java.math.BigDecimal;

public record ProfileResponse(
        Long id,
        String headline,
        String targetRole,
        String summary,
        String phone,
        String location,
        BigDecimal yearsOfExperience,
        String githubUrl,
        String linkedinUrl,
        String portfolioUrl
) {}
