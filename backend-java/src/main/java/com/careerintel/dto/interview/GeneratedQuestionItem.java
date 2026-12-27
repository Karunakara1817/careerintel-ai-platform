package com.careerintel.dto.interview;

import java.util.List;

public record GeneratedQuestionItem(
        String category,
        String focusSkill,
        String questionText,
        List<String> expectedKeyPoints
) {}
