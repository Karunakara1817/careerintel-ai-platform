package com.careerintel.dto.application;

import com.careerintel.entity.ApplicationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ApplicationStatusUpdateRequest(
        @NotNull(message = "Application status is required")
        ApplicationStatus status,

        LocalDate nextFollowUpDate,

        @Size(max = 3000, message = "Notes cannot exceed 3000 characters")
        String notes
) {}
