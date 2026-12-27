package com.careerintel.dto.application;

import com.careerintel.entity.ApplicationStatus;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record JobApplicationRequest(
        Long jobDescriptionId,

        Long resumeId,

        Long readinessAssessmentId,

        @Size(max = 150, message = "Company name cannot exceed 150 characters")
        String companyName,

        @Size(max = 160, message = "Role title cannot exceed 160 characters")
        String roleTitle,

        @Size(max = 120, message = "Location cannot exceed 120 characters")
        String location,

        @Size(max = 300, message = "Job URL cannot exceed 300 characters")
        String jobUrl,

        ApplicationStatus status,

        LocalDate appliedDate,

        LocalDate nextFollowUpDate,

        @Size(max = 80, message = "Salary expectation cannot exceed 80 characters")
        String salaryExpectation,

        @Size(max = 3000, message = "Notes cannot exceed 3000 characters")
        String notes
) {}
