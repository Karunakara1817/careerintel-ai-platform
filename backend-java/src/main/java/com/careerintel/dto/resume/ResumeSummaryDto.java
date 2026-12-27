package com.careerintel.dto.resume;

import java.time.LocalDateTime;
import java.util.List;

public record ResumeSummaryDto(
        Long id,
        String title,
        String targetRole,
        Integer versionNumber,
        String originalFileName,
        Long fileSizeBytes,
        Integer pageCount,
        Integer wordCount,
        List<String> extractedSkills,
        List<String> detectedSections,
        Integer qualityScore,
        boolean primaryResume,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
