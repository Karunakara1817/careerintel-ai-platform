package com.careerintel.dto.interview;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SubmitAnswerRequest(
        @NotNull(message = "questionId is required")
        Long questionId,

        @NotBlank(message = "Answer text is required")
        @Size(min = 10, max = 8000, message = "Answer must be between 10 and 8000 characters")
        String answer
) {}
