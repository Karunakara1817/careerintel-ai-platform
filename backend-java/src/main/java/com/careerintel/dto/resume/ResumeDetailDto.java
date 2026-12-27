package com.careerintel.dto.resume;

import java.time.LocalDateTime;
import java.util.List;

public record ResumeDetailDto(
        Long id,
        String title,
        String targetRole,
        Integer versionNumber,
        String originalFileName,
        Long fileSizeBytes,
        Integer pageCount,
        Integer wordCount,
        String rawText,
        List<String> extractedSkills,
        List<String> detectedSections,
        String detectedEmail,
        String detectedPhone,
        String detectedGithubUrl,
        String detectedLinkedinUrl,
        Integer qualityScore,
        List<String> qualityFeedback,
        boolean primaryResume,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
