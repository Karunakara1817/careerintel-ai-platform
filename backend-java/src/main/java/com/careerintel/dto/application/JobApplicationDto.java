package com.careerintel.dto.application;

import com.careerintel.entity.ApplicationStatus;
import com.careerintel.entity.ReadinessTier;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record JobApplicationDto(
        Long id,
        Long jobDescriptionId,
        Long resumeId,
        String resumeTitle,
        Integer resumeVersion,
        Long readinessAssessmentId,
        Integer readinessScore,
        ReadinessTier readinessTier,
        String companyName,
        String roleTitle,
        String location,
        String jobUrl,
        ApplicationStatus status,
        LocalDate appliedDate,
        LocalDate nextFollowUpDate,
        String salaryExpectation,
        String notes,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
