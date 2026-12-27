package com.careerintel.dto.interview;

import com.careerintel.entity.InterviewDifficulty;
import com.careerintel.entity.InterviewType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record StartInterviewRequest(
        Long resumeId,

        Long jobDescriptionId,

        @Size(max = 160, message = "Target role cannot exceed 160 characters")
        String targetRole,

        InterviewType interviewType,

        InterviewDifficulty difficulty,

        @Min(value = 3, message = "Minimum question count is 3")
        @Max(value = 10, message = "Maximum question count is 10")
        Integer questionCount
) {}
