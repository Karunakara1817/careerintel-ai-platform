package com.careerintel.dto.profile;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProfileUpdateRequest(
        @Size(max = 200, message = "Headline cannot exceed 200 characters")
        String headline,

        @Size(max = 120, message = "Target role cannot exceed 120 characters")
        String targetRole,

        @Size(max = 2000, message = "Summary cannot exceed 2000 characters")
        String summary,

        @Size(max = 30, message = "Phone cannot exceed 30 characters")
        String phone,

        @Size(max = 120, message = "Location cannot exceed 120 characters")
        String location,

        @DecimalMin(value = "0.0", message = "Years of experience cannot be negative")
        @DecimalMax(value = "60.0", message = "Years of experience cannot exceed 60")
        BigDecimal yearsOfExperience,

        @Size(max = 255, message = "GitHub URL cannot exceed 255 characters")
        String githubUrl,

        @Size(max = 255, message = "LinkedIn URL cannot exceed 255 characters")
        String linkedinUrl,

        @Size(max = 255, message = "Portfolio URL cannot exceed 255 characters")
        String portfolioUrl
) {}
