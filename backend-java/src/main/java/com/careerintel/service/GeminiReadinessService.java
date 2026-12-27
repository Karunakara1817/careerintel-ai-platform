package com.careerintel.service;

import com.careerintel.dto.readiness.ReadinessRoadmapResult;
import com.careerintel.entity.ReadinessTier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class GeminiReadinessService {

    private static final Logger log = LoggerFactory.getLogger(GeminiReadinessService.class);

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;

    public GeminiReadinessService(ObjectProvider<ChatClient.Builder> chatClientBuilderProvider) {
        this.chatClientBuilderProvider = chatClientBuilderProvider;
    }

    public ReadinessRoadmapResult generateRoadmap(
            boolean aiConsentGranted,
            String companyName,
            String roleTitle,
            int overallReadinessScore,
            ReadinessTier readinessTier,
            int resumeMatchScore,
            int interviewScore,
            int resumeQualityScore,
            List<String> missingRequiredSkills,
            List<String> interviewImprovements
    ) {
        ReadinessRoadmapResult fallback = buildDeterministicFallback(
                companyName,
                roleTitle,
                overallReadinessScore,
                readinessTier,
                resumeMatchScore,
                interviewScore,
                resumeQualityScore,
                missingRequiredSkills,
                interviewImprovements
        );

        if (!aiConsentGranted) {
            return fallback;
        }

        ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
        if (builder == null) {
            return fallback;
        }

        String prompt = """
            You are a senior career strategist advising a software engineering candidate.
            All numerical scores and readiness tier below were computed deterministically by the backend. Do NOT alter or invent scores.

            Target Company: %s
            Target Role: %s
            Overall Readiness Score: %d/100 (%s)
            - Resume Match Score (40%% weight): %d/100
            - Mock Interview Score (50%% weight): %d/100
            - Resume Quality Score (10%% weight): %d/100

            Missing Required Skills: %s
            Interview Improvement Areas: %s

            Respond using ONLY the exact three section headers below, with 3 concise bullet points per list section and no markdown bolding:

            [SUMMARY]
            Write 2 to 3 crisp sentences evaluating whether the candidate should apply immediately or close specific gaps first.

            [PRIORITY_ACTIONS]
            - Action 1
            - Action 2
            - Action 3

            [KEY_RISKS]
            - Risk 1
            - Risk 2
            - Risk 3
            """.formatted(
                companyName,
                roleTitle,
                overallReadinessScore,
                readinessTier.name(),
                resumeMatchScore,
                interviewScore,
                resumeQualityScore,
                formatList(missingRequiredSkills),
                formatList(interviewImprovements)
        );

        try {
            String raw = builder.build().prompt(prompt).call().content();
            if (raw == null || raw.isBlank()) {
                return fallback;
            }
            return parseRoadmap(raw, fallback);
        } catch (Exception ex) {
            log.warn("Gemini readiness roadmap failed, using deterministic fallback: {}", ex.getMessage());
            return fallback;
        }
    }

    private ReadinessRoadmapResult parseRoadmap(String raw, ReadinessRoadmapResult fallback) {
        String currentSection = "";
        StringBuilder summaryBuilder = new StringBuilder();
        List<String> actions = new ArrayList<>();
        List<String> risks = new ArrayList<>();

        for (String line : raw.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String upper = trimmed.toUpperCase();
            if (upper.equals("[SUMMARY]") || upper.equals("SUMMARY:")) {
                currentSection = "SUMMARY";
                continue;
            }
            if (upper.equals("[PRIORITY_ACTIONS]") || upper.equals("PRIORITY_ACTIONS:")) {
                currentSection = "ACTIONS";
                continue;
            }
            if (upper.equals("[KEY_RISKS]") || upper.equals("KEY_RISKS:")) {
                currentSection = "RISKS";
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
                case "ACTIONS" -> actions.add(cleanedBullet);
                case "RISKS" -> risks.add(cleanedBullet);
                default -> {
                }
            }
        }

        return new ReadinessRoadmapResult(
                summaryBuilder.isEmpty() ? fallback.summary() : summaryBuilder.toString(),
                actions.isEmpty() ? fallback.priorityActions() : actions,
                risks.isEmpty() ? fallback.keyRisks() : risks,
                true
        );
    }

    private ReadinessRoadmapResult buildDeterministicFallback(
            String companyName,
            String roleTitle,
            int overallScore,
            ReadinessTier tier,
            int matchScore,
            int interviewScore,
            int qualityScore,
            List<String> missingRequiredSkills,
            List<String> interviewImprovements
    ) {
        String verdict = switch (tier) {
            case JOB_READY -> "You are well-positioned to apply immediately";
            case ALMOST_READY -> "You are close to application readiness with targeted refinement";
            case NEEDS_PREPARATION -> "Focus on closing key skill and interview gaps before applying";
            case NOT_READY -> "Build foundational project and interview coverage before targeting this role";
        };

        String summary = verdict + " for " + roleTitle + " at " + companyName
                + " with a combined readiness score of " + overallScore + "/100 (" + tier.name() + ").";

        List<String> actions = new ArrayList<>();
        if (!missingRequiredSkills.isEmpty()) {
            actions.add("Address missing required skills in projects and resume bullets: "
                    + String.join(", ", missingRequiredSkills));
        }
        if (interviewScore < 75) {
            actions.add("Run another timed mock interview focusing on deeper technical trade-offs and structured answers");
        }
        if (qualityScore < 75) {
            actions.add("Improve resume formatting, add quantified metrics, and verify all core ATS sections");
        }
        if (actions.isEmpty()) {
            actions.add("Submit your tailored resume and track recruiter follow-ups inside the application pipeline");
        }

        List<String> risks = new ArrayList<>();
        if (matchScore < 65) {
            risks.add("Resume-to-JD match score (" + matchScore + "/100) could reduce initial ATS shortlisting odds");
        }
        if (interviewScore < 65) {
            risks.add("Mock interview score (" + interviewScore + "/100) indicates risk during live technical rounds");
        }
        if (!interviewImprovements.isEmpty()) {
            risks.add("Recurring interview gap: " + interviewImprovements.get(0));
        }
        if (risks.isEmpty()) {
            risks.add("Maintain interview sharpness with one timed revision round before screening calls");
        }

        return new ReadinessRoadmapResult(summary, actions, risks, false);
    }

    private String formatList(List<String> items) {
        return (items == null || items.isEmpty()) ? "None" : String.join(", ", items);
    }
}
