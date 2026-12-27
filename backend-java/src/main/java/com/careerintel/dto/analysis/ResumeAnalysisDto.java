package com.careerintel.dto.analysis;

import java.time.LocalDateTime;
import java.util.List;

public record ResumeAnalysisDto(
        Long id,
        Long resumeId,
        String resumeTitle,
        Integer resumeVersion,
        Long jobDescriptionId,
        String companyName,
        String roleTitle,
        Integer matchScore,
        Integer requiredSkillScore,
        Integer preferredSkillScore,
        Integer keywordOverlapScore,
        Integer resumeQualityScore,
        List<String> matchedRequiredSkills,
        List<String> missingRequiredSkills,
        List<String> matchedPreferredSkills,
        List<String> missingPreferredSkills,
        List<String> extraResumeSkills,
        String aiSummary,
        List<String> aiStrengths,
        List<String> aiGaps,
        List<String> aiRecommendations,
        boolean aiGenerated,
        LocalDateTime createdAt
) {}
