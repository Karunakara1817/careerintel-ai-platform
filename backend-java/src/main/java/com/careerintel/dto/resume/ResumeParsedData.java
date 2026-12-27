package com.careerintel.dto.resume;

import java.util.List;

public record ResumeParsedData(
        String rawText,
        int pageCount,
        int wordCount,
        List<String> extractedSkills,
        List<String> detectedSections,
        String detectedEmail,
        String detectedPhone,
        String detectedGithubUrl,
        String detectedLinkedinUrl,
        int qualityScore,
        List<String> qualityFeedback
) {}
