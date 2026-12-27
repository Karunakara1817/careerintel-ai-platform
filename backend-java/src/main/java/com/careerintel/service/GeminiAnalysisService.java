package com.careerintel.service;

import com.careerintel.dto.analysis.AiExplanationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class GeminiAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(GeminiAnalysisService.class);

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;

    public GeminiAnalysisService(ObjectProvider<ChatClient.Builder> chatClientBuilderProvider) {
        this.chatClientBuilderProvider = chatClientBuilderProvider;
    }

    public AiExplanationResult generateExplanation(
            boolean aiConsentGranted,
            String companyName,
            String roleTitle,
            int matchScore,
            int requiredSkillScore,
            int preferredSkillScore,
            int keywordOverlapScore,
            int resumeQualityScore,
            List<String> matchedRequired,
            List<String> missingRequired,
            List<String> matchedPreferred,
            List<String> missingPreferred,
            String resumeText,
            String jdText
    ) {
        AiExplanationResult fallback = buildDeterministicFallback(
                companyName,
                roleTitle,
                matchScore,
                matchedRequired,
                missingRequired,
                missingPreferred
        );

        if (!aiConsentGranted) {
            return fallback;
        }

        ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
        if (builder == null) {
            return fallback;
        }

        String prompt = buildPrompt(
                companyName,
                roleTitle,
                matchScore,
                requiredSkillScore,
                preferredSkillScore,
                keywordOverlapScore,
                resumeQualityScore,
                matchedRequired,
                missingRequired,
                matchedPreferred,
                missingPreferred,
                truncate(resumeText, 2800),
                truncate(jdText, 1800)
        );

        try {
            String response = builder.build()
                    .prompt(prompt)
                    .call()
                    .content();

            if (response == null || response.isBlank()) {
                return fallback;
            }
            return parseStructuredResponse(response, fallback);
        } catch (Exception ex) {
            log.warn("Gemini explanation call failed, using deterministic fallback: {}", ex.getMessage());
            return fallback;
        }
    }

    private String buildPrompt(
            String companyName,
            String roleTitle,
            int matchScore,
            int requiredSkillScore,
            int preferredSkillScore,
            int keywordOverlapScore,
            int resumeQualityScore,
            List<String> matchedRequired,
            List<String> missingRequired,
            List<String> matchedPreferred,
            List<String> missingPreferred,
            String resumeExcerpt,
            String jdExcerpt
    ) {
        return """
            You are a senior technical recruiter and career coach.
            All numerical scores below were already computed deterministically by the backend. Do NOT invent new scores or alter them.
            Explain the resume-to-job alignment clearly and concisely.

            Target Company: %s
            Target Role: %s
            Deterministic Scores:
            - Overall Match Score: %d/100
            - Required Skills Score: %d/100
            - Preferred Skills Score: %d/100
            - Keyword Overlap Score: %d/100
            - Resume Quality Score: %d/100

            Matched Required Skills: %s
            Missing Required Skills: %s
            Matched Preferred Skills: %s
            Missing Preferred Skills: %s

            Resume Excerpt:
            %s

            Job Description Excerpt:
            %s

            Respond using ONLY the exact four section headers below. No markdown bolding, no extra sections, and 3 concise bullet points per list section:

            [SUMMARY]
            Write 2 to 3 crisp sentences explaining the candidate's current fit for this role.

            [STRENGTHS]
            - Point 1
            - Point 2
            - Point 3

            [GAPS]
            - Point 1
            - Point 2
            - Point 3

            [RECOMMENDATIONS]
            - Point 1
            - Point 2
            - Point 3
            """.formatted(
                companyName,
                roleTitle,
                matchScore,
                requiredSkillScore,
                preferredSkillScore,
                keywordOverlapScore,
                resumeQualityScore,
                formatList(matchedRequired),
                formatList(missingRequired),
                formatList(matchedPreferred),
                formatList(missingPreferred),
                resumeExcerpt,
                jdExcerpt
        );
    }

    private AiExplanationResult parseStructuredResponse(String rawResponse, AiExplanationResult fallback) {
        String currentSection = "";
        StringBuilder summaryBuilder = new StringBuilder();
        List<String> strengths = new ArrayList<>();
        List<String> gaps = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();

        for (String line : rawResponse.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String upper = trimmed.toUpperCase();
            if (upper.equals("[SUMMARY]") || upper.equals("SUMMARY:")) {
                currentSection = "SUMMARY";
                continue;
            }
            if (upper.equals("[STRENGTHS]") || upper.equals("STRENGTHS:")) {
                currentSection = "STRENGTHS";
                continue;
            }
            if (upper.equals("[GAPS]") || upper.equals("GAPS:")) {
                currentSection = "GAPS";
                continue;
            }
            if (upper.equals("[RECOMMENDATIONS]") || upper.equals("RECOMMENDATIONS:")) {
                currentSection = "RECOMMENDATIONS";
                continue;
            }

            String cleanedBullet = trimmed.replaceFirst("^[-*•\\d.)\\s]+", "").trim();
            if (cleanedBullet.isEmpty()) {
                continue;
            }

            switch (currentSection) {
                case "SUMMARY" -> {
                    if (!summaryBuilder.isEmpty()) {
                        summaryBuilder.append(" ");
                    }
                    summaryBuilder.append(trimmed);
                }
                case "STRENGTHS" -> strengths.add(cleanedBullet);
                case "GAPS" -> gaps.add(cleanedBullet);
                case "RECOMMENDATIONS" -> recommendations.add(cleanedBullet);
                default -> {
                }
            }
        }

        String resolvedSummary = summaryBuilder.isEmpty() ? fallback.summary() : summaryBuilder.toString();
        List<String> resolvedStrengths = strengths.isEmpty() ? fallback.strengths() : strengths;
        List<String> resolvedGaps = gaps.isEmpty() ? fallback.gaps() : gaps;
        List<String> resolvedRecommendations = recommendations.isEmpty() ? fallback.recommendations() : recommendations;

        return new AiExplanationResult(
                resolvedSummary,
                resolvedStrengths,
                resolvedGaps,
                resolvedRecommendations,
                true
        );
    }

    private AiExplanationResult buildDeterministicFallback(
            String companyName,
            String roleTitle,
            int matchScore,
            List<String> matchedRequired,
            List<String> missingRequired,
            List<String> missingPreferred
    ) {
        String fitLabel = matchScore >= 75 ? "strong" : (matchScore >= 50 ? "moderate" : "early-stage");
        String summary = "Your resume currently shows a " + fitLabel + " alignment (" + matchScore
                + "/100) for the " + roleTitle + " role at " + companyName + ".";

        List<String> strengths = new ArrayList<>();
        if (!matchedRequired.isEmpty()) {
            strengths.add("Demonstrated required skills on resume: " + String.join(", ", matchedRequired));
        } else {
            strengths.add("Resume text was successfully parsed and benchmarked against the target role");
        }

        List<String> gaps = new ArrayList<>();
        if (!missingRequired.isEmpty()) {
            gaps.add("Missing required skills from the job description: " + String.join(", ", missingRequired));
        }
        if (!missingPreferred.isEmpty()) {
            gaps.add("Missing preferred skills that could strengthen shortlisting: " + String.join(", ", missingPreferred));
        }
        if (gaps.isEmpty()) {
            gaps.add("No major technical skill gaps were detected against the parsed skill list");
        }

        List<String> recommendations = new ArrayList<>();
        if (!missingRequired.isEmpty()) {
            recommendations.add("Add verified projects or experience bullets covering: " + String.join(", ", missingRequired));
        }
        recommendations.add("Tailor your project bullet points to reflect exact terminology and measurable outcomes from the job description");

        return new AiExplanationResult(summary, strengths, gaps, recommendations, false);
    }

    private String formatList(List<String> items) {
        return (items == null || items.isEmpty()) ? "None" : String.join(", ", items);
    }

    private String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }
}
