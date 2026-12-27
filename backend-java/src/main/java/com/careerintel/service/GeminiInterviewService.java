package com.careerintel.service;

import com.careerintel.dto.interview.AnswerEvaluationResult;
import com.careerintel.dto.interview.GeneratedQuestionItem;
import com.careerintel.dto.interview.SessionSummaryResult;
import com.careerintel.entity.InterviewDifficulty;
import com.careerintel.entity.InterviewQuestion;
import com.careerintel.entity.InterviewType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class GeminiInterviewService {

    private static final Logger log = LoggerFactory.getLogger(GeminiInterviewService.class);
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\d+");

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;

    public GeminiInterviewService(ObjectProvider<ChatClient.Builder> chatClientBuilderProvider) {
        this.chatClientBuilderProvider = chatClientBuilderProvider;
    }

    public QuestionGenerationBundle generateQuestions(
            boolean aiConsentGranted,
            String targetRole,
            String companyName,
            InterviewType interviewType,
            InterviewDifficulty difficulty,
            int questionCount,
            List<String> focusSkills,
            String resumeExcerpt,
            String jdExcerpt
    ) {
        List<GeneratedQuestionItem> fallback = buildFallbackQuestions(
                targetRole,
                interviewType,
                difficulty,
                questionCount,
                focusSkills
        );

        if (!aiConsentGranted) {
            return new QuestionGenerationBundle(fallback, false);
        }

        ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
        if (builder == null) {
            return new QuestionGenerationBundle(fallback, false);
        }

        String prompt = """
            You are a senior technical interviewer designing realistic interview questions.
            Generate exactly %d distinct interview questions for the role below.

            Target Role: %s
            Target Company: %s
            Interview Type: %s
            Difficulty: %s
            Priority Skills: %s

            Resume Excerpt:
            %s

            Job Description Excerpt:
            %s

            Respond using ONLY repeating blocks with the exact markers below. Do not use markdown bolding or numbering outside the markers:

            [QUESTION]
            CATEGORY: TECHNICAL or BEHAVIORAL or SYSTEM_DESIGN or PROJECT
            SKILL: Primary skill tested
            TEXT: Clear, realistic interview question in 1 to 2 sentences
            KEYPOINTS: key point 1 | key point 2 | key point 3
            """.formatted(
                questionCount,
                targetRole,
                companyName != null ? companyName : "General Tech Company",
                interviewType.name(),
                difficulty.name(),
                focusSkills.isEmpty() ? targetRole : String.join(", ", focusSkills),
                truncate(resumeExcerpt, 1600),
                truncate(jdExcerpt, 1400)
        );

        try {
            String raw = builder.build().prompt(prompt).call().content();
            List<GeneratedQuestionItem> parsed = parseGeneratedQuestions(raw, questionCount, interviewType);
            if (parsed.size() >= Math.min(3, questionCount)) {
                while (parsed.size() < questionCount && parsed.size() < fallback.size()) {
                    parsed.add(fallback.get(parsed.size()));
                }
                return new QuestionGenerationBundle(parsed.subList(0, Math.min(questionCount, parsed.size())), true);
            }
            return new QuestionGenerationBundle(fallback, false);
        } catch (Exception ex) {
            log.warn("Gemini interview question generation failed, using fallback: {}", ex.getMessage());
            return new QuestionGenerationBundle(fallback, false);
        }
    }

    public AnswerEvaluationResult evaluateAnswer(
            boolean aiConsentGranted,
            String targetRole,
            InterviewDifficulty difficulty,
            String questionText,
            String focusSkill,
            List<String> expectedKeyPoints,
            String candidateAnswer
    ) {
        AnswerEvaluationResult fallback = evaluateDeterministically(
                questionText,
                focusSkill,
                expectedKeyPoints,
                candidateAnswer
        );

        if (!aiConsentGranted) {
            return fallback;
        }

        ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
        if (builder == null) {
            return fallback;
        }

        String prompt = """
            You are a strict but constructive technical interviewer evaluating a candidate's response.

            Target Role: %s
            Difficulty: %s
            Focus Skill: %s
            Interview Question: %s
            Expected Key Points: %s

            Candidate Answer:
            %s

            Score each dimension as an integer from 0 to 100 based on correctness, depth, and clarity.
            Respond using ONLY the exact markers below and no markdown bolding:

            TECHNICAL_ACCURACY: integer 0-100
            CLARITY: integer 0-100
            COMPLETENESS: integer 0-100
            FEEDBACK: 2 to 3 specific sentences explaining what was right and what was missed
            SAMPLE_ANSWER: 3 to 4 concise sentences demonstrating an ideal strong answer
            """.formatted(
                targetRole,
                difficulty.name(),
                focusSkill != null ? focusSkill : targetRole,
                questionText,
                expectedKeyPoints.isEmpty() ? "Accuracy, real-world trade-offs, and clear structure" : String.join("; ", expectedKeyPoints),
                truncate(candidateAnswer, 3000)
        );

        try {
            String raw = builder.build().prompt(prompt).call().content();
            if (raw == null || raw.isBlank()) {
                return fallback;
            }
            return parseAnswerEvaluation(raw, fallback);
        } catch (Exception ex) {
            log.warn("Gemini answer evaluation failed, using deterministic fallback: {}", ex.getMessage());
            return fallback;
        }
    }

    public SessionSummaryResult generateSessionSummary(
            boolean aiConsentGranted,
            String targetRole,
            int overallScore,
            int technicalScore,
            int clarityScore,
            int completenessScore,
            List<InterviewQuestion> questions
    ) {
        SessionSummaryResult fallback = buildDeterministicSessionSummary(
                targetRole,
                overallScore,
                technicalScore,
                clarityScore,
                completenessScore,
                questions
        );

        if (!aiConsentGranted) {
            return fallback;
        }

        ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
        if (builder == null) {
            return fallback;
        }

        StringBuilder digest = new StringBuilder();
        for (InterviewQuestion q : questions) {
            digest.append("Q").append(q.getQuestionOrder())
                    .append(" [").append(q.getFocusSkill() != null ? q.getFocusSkill() : q.getCategory()).append("]")
                    .append(" Score: ").append(q.getScore() != null ? q.getScore() : 0).append("/100")
                    .append(" | Feedback: ").append(q.getAiFeedback() != null ? q.getAiFeedback() : "Unanswered")
                    .append("\n");
        }

        String prompt = """
            You are a hiring panel interviewer summarizing a completed mock interview.
            All numerical scores below were already computed deterministically by the backend. Do not invent new scores.

            Target Role: %s
            Overall Interview Score: %d/100
            Technical Accuracy Average: %d/100
            Completeness Average: %d/100
            Clarity Average: %d/100

            Question Performance:
            %s

            Respond using ONLY the exact three headers below with 3 concise bullet points per list section:

            [FEEDBACK]
            Write 2 to 3 crisp sentences summarizing overall interview readiness.

            [STRENGTHS]
            - Point 1
            - Point 2
            - Point 3

            [IMPROVEMENTS]
            - Point 1
            - Point 2
            - Point 3
            """.formatted(
                targetRole,
                overallScore,
                technicalScore,
                completenessScore,
                clarityScore,
                truncate(digest.toString(), 2500)
        );

        try {
            String raw = builder.build().prompt(prompt).call().content();
            if (raw == null || raw.isBlank()) {
                return fallback;
            }
            return parseSessionSummary(raw, fallback);
        } catch (Exception ex) {
            log.warn("Gemini session summary failed, using deterministic fallback: {}", ex.getMessage());
            return fallback;
        }
    }

    private List<GeneratedQuestionItem> parseGeneratedQuestions(
            String raw,
            int limit,
            InterviewType defaultType
    ) {
        List<GeneratedQuestionItem> results = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return results;
        }

        String[] blocks = raw.split("(?i)\\[QUESTION\\]");
        for (String block : blocks) {
            String trimmedBlock = block.trim();
            if (trimmedBlock.isEmpty()) {
                continue;
            }
            String category = defaultType.name();
            String skill = "Core Fundamentals";
            String text = null;
            List<String> keyPoints = new ArrayList<>();

            for (String line : trimmedBlock.split("\\r?\\n")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String upper = trimmed.toUpperCase();
                if (upper.startsWith("CATEGORY:")) {
                    category = trimmed.substring("CATEGORY:".length()).trim().toUpperCase();
                } else if (upper.startsWith("SKILL:")) {
                    skill = trimmed.substring("SKILL:".length()).trim();
                } else if (upper.startsWith("TEXT:")) {
                    text = trimmed.substring("TEXT:".length()).trim();
                } else if (upper.startsWith("KEYPOINTS:")) {
                    String rawPoints = trimmed.substring("KEYPOINTS:".length()).trim();
                    keyPoints = Arrays.stream(rawPoints.split("\\|"))
                            .map(String::trim)
                            .filter(item -> !item.isEmpty())
                            .toList();
                }
            }

            if (text != null && text.length() >= 15) {
                if (keyPoints.isEmpty()) {
                    keyPoints = List.of("Clear conceptual explanation", "Concrete implementation example", "Edge cases or trade-offs");
                }
                results.add(new GeneratedQuestionItem(category, skill, text, keyPoints));
                if (results.size() >= limit) {
                    break;
                }
            }
        }
        return results;
    }

    private AnswerEvaluationResult parseAnswerEvaluation(String raw, AnswerEvaluationResult fallback) {
        Integer technical = null;
        Integer clarity = null;
        Integer completeness = null;
        StringBuilder feedback = new StringBuilder();
        StringBuilder sample = new StringBuilder();
        String activeField = "";

        for (String line : raw.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String upper = trimmed.toUpperCase();
            if (upper.startsWith("TECHNICAL_ACCURACY:")) {
                technical = extractScore(trimmed.substring("TECHNICAL_ACCURACY:".length()));
                activeField = "";
            } else if (upper.startsWith("CLARITY:")) {
                clarity = extractScore(trimmed.substring("CLARITY:".length()));
                activeField = "";
            } else if (upper.startsWith("COMPLETENESS:")) {
                completeness = extractScore(trimmed.substring("COMPLETENESS:".length()));
                activeField = "";
            } else if (upper.startsWith("FEEDBACK:")) {
                feedback.append(trimmed.substring("FEEDBACK:".length()).trim());
                activeField = "FEEDBACK";
            } else if (upper.startsWith("SAMPLE_ANSWER:")) {
                sample.append(trimmed.substring("SAMPLE_ANSWER:".length()).trim());
                activeField = "SAMPLE";
            } else if ("FEEDBACK".equals(activeField)) {
                if (!feedback.isEmpty()) {
                    feedback.append(" ");
                }
                feedback.append(trimmed);
            } else if ("SAMPLE".equals(activeField)) {
                if (!sample.isEmpty()) {
                    sample.append(" ");
                }
                sample.append(trimmed);
            }
        }

        int resolvedTech = technical != null ? clampScore(technical) : fallback.technicalAccuracyScore();
        int resolvedClarity = clarity != null ? clampScore(clarity) : fallback.clarityScore();
        int resolvedCompleteness = completeness != null ? clampScore(completeness) : fallback.completenessScore();
        int overall = computeWeightedQuestionScore(resolvedTech, resolvedCompleteness, resolvedClarity);

        String resolvedFeedback = feedback.isEmpty() ? fallback.feedback() : feedback.toString().trim();
        String resolvedSample = sample.isEmpty() ? fallback.sampleStrongAnswer() : sample.toString().trim();

        return new AnswerEvaluationResult(
                resolvedTech,
                resolvedClarity,
                resolvedCompleteness,
                overall,
                resolvedFeedback,
                resolvedSample,
                true
        );
    }

    private SessionSummaryResult parseSessionSummary(String raw, SessionSummaryResult fallback) {
        String currentSection = "";
        StringBuilder feedbackBuilder = new StringBuilder();
        List<String> strengths = new ArrayList<>();
        List<String> improvements = new ArrayList<>();

        for (String line : raw.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String upper = trimmed.toUpperCase();
            if (upper.equals("[FEEDBACK]") || upper.equals("FEEDBACK:")) {
                currentSection = "FEEDBACK";
                continue;
            }
            if (upper.equals("[STRENGTHS]") || upper.equals("STRENGTHS:")) {
                currentSection = "STRENGTHS";
                continue;
            }
            if (upper.equals("[IMPROVEMENTS]") || upper.equals("IMPROVEMENTS:")) {
                currentSection = "IMPROVEMENTS";
                continue;
            }

            String cleanedBullet = trimmed.replaceFirst("^[-*•\\d.)\\s]+", "").trim();
            if (cleanedBullet.isEmpty()) {
                continue;
            }

            switch (currentSection) {
                case "FEEDBACK" -> {
                    if (!feedbackBuilder.isEmpty()) {
                        feedbackBuilder.append(" ");
                    }
                    feedbackBuilder.append(trimmed);
                }
                case "STRENGTHS" -> strengths.add(cleanedBullet);
                case "IMPROVEMENTS" -> improvements.add(cleanedBullet);
                default -> {
                }
            }
        }

        return new SessionSummaryResult(
                feedbackBuilder.isEmpty() ? fallback.overallFeedback() : feedbackBuilder.toString(),
                strengths.isEmpty() ? fallback.strengths() : strengths,
                improvements.isEmpty() ? fallback.improvementAreas() : improvements,
                true
        );
    }

    private AnswerEvaluationResult evaluateDeterministically(
            String questionText,
            String focusSkill,
            List<String> expectedKeyPoints,
            String candidateAnswer
    ) {
        String answerLower = candidateAnswer.toLowerCase();
        int wordCount = candidateAnswer.trim().split("\\s+").length;

        int matchedPoints = 0;
        for (String point : expectedKeyPoints) {
            String[] words = point.toLowerCase().replaceAll("[^a-z0-9\\s]", " ").split("\\s+");
            long hits = Arrays.stream(words)
                    .filter(w -> w.length() >= 4 && answerLower.contains(w))
                    .count();
            if (hits > 0) {
                matchedPoints++;
            }
        }

        int keyPointCoverage = expectedKeyPoints.isEmpty()
                ? 60
                : (int) Math.round((matchedPoints * 100.0) / expectedKeyPoints.size());

        int lengthScore;
        if (wordCount >= 45 && wordCount <= 260) {
            lengthScore = 85;
        } else if (wordCount >= 25) {
            lengthScore = 70;
        } else {
            lengthScore = 45;
        }

        boolean mentionsFocus = focusSkill != null && !focusSkill.isBlank()
                && answerLower.contains(focusSkill.toLowerCase());

        int technical = clampScore((int) Math.round((keyPointCoverage * 0.70) + (mentionsFocus ? 25 : 10)));
        int completeness = clampScore((int) Math.round((keyPointCoverage * 0.65) + (lengthScore * 0.35)));
        int clarity = clampScore(lengthScore);
        int overall = computeWeightedQuestionScore(technical, completeness, clarity);

        String feedback = "Your answer covered " + matchedPoints + " of " + expectedKeyPoints.size()
                + " expected concepts for " + (focusSkill != null ? focusSkill : "this topic")
                + ". Strengthen your response by walking through a concrete project example and key edge cases.";

        String sample = "A strong answer directly defines the core concept behind "
                + (focusSkill != null ? focusSkill : "the question")
                + ", covers key points (" + String.join(", ", expectedKeyPoints)
                + "), and concludes with a real implementation example and trade-off.";

        return new AnswerEvaluationResult(technical, clarity, completeness, overall, feedback, sample, false);
    }

    private SessionSummaryResult buildDeterministicSessionSummary(
            String targetRole,
            int overallScore,
            int technicalScore,
            int clarityScore,
            int completenessScore,
            List<InterviewQuestion> questions
    ) {
        String level = overallScore >= 75 ? "strong" : (overallScore >= 55 ? "solid developing" : "early-stage");
        String summary = "You completed the mock interview for " + targetRole + " with an overall score of "
                + overallScore + "/100, reflecting " + level + " readiness across technical depth and communication.";

        List<String> strengths = new ArrayList<>();
        if (technicalScore >= 70) {
            strengths.add("Demonstrated solid technical accuracy across core role concepts");
        }
        if (clarityScore >= 70) {
            strengths.add("Communicated answers with clear structure and readable explanations");
        }
        if (strengths.isEmpty()) {
            strengths.add("Completed structured practice questions aligned to the target role");
        }

        List<String> improvements = new ArrayList<>();
        long unanswered = questions.stream().filter(q -> q.getAnsweredAt() == null).count();
        if (unanswered > 0) {
            improvements.add("Attempt all interview questions to avoid zero scores on skipped items");
        }
        if (completenessScore < 75) {
            improvements.add("Include trade-offs, edge cases, and measurable project examples in answers");
        }
        if (technicalScore < 75) {
            improvements.add("Review underlying architecture and internals for the primary skills in this role");
        }
        if (improvements.isEmpty()) {
            improvements.add("Practice timed harder follow-up scenarios to push readiness above 90%");
        }

        return new SessionSummaryResult(summary, strengths, improvements, false);
    }

    private List<GeneratedQuestionItem> buildFallbackQuestions(
            String targetRole,
            InterviewType type,
            InterviewDifficulty difficulty,
            int count,
            List<String> focusSkills
    ) {
        List<String> skills = focusSkills.isEmpty()
                ? List.of("Java", "Spring Boot", "REST API", "SQL", "System Design")
                : focusSkills;

        List<GeneratedQuestionItem> bank = new ArrayList<>();

        if (type == InterviewType.BEHAVIORAL) {
            bank.add(new GeneratedQuestionItem(
                    "BEHAVIORAL",
                    "Problem Solving",
                    "Describe a difficult bug or production issue you resolved in one of your projects and how you isolated the root cause.",
                    List.of("Situation and symptoms", "Systematic debugging steps", "Root cause and lasting fix")
            ));
            bank.add(new GeneratedQuestionItem(
                    "BEHAVIORAL",
                    "Ownership",
                    "Tell me about a time you had to learn a new framework or tool quickly to deliver a project milestone.",
                    List.of("Learning strategy", "Application to deliverable", "Measurable outcome")
            ));
            bank.add(new GeneratedQuestionItem(
                    "BEHAVIORAL",
                    "Collaboration",
                    "Share an example of handling conflicting technical opinions or tight deadlines while building software.",
                    List.of("Active listening", "Trade-off evaluation", "Team alignment and result")
            ));
            bank.add(new GeneratedQuestionItem(
                    "BEHAVIORAL",
                    "Quality Mindset",
                    "How do you ensure code reliability and maintainability before pushing changes or deploying an application?",
                    List.of("Testing and validation", "Clean code structure", "Edge-case verification")
            ));
            bank.add(new GeneratedQuestionItem(
                    "BEHAVIORAL",
                    "Adaptability",
                    "Describe a project decision you later realized could be improved and what you would redesign today.",
                    List.of("Honest reflection", "Specific architectural limitation", "Concrete improvement plan")
            ));
        } else {
            for (int i = 0; i < Math.max(count, 5); i++) {
                String skill = skills.get(i % skills.size());
                if (type == InterviewType.SYSTEM_DESIGN || (type == InterviewType.MIXED && i % 3 == 2)) {
                    bank.add(new GeneratedQuestionItem(
                            "SYSTEM_DESIGN",
                            skill,
                            "How would you design a scalable backend component using " + skill + " for a " + targetRole + " system at " + difficulty.name().toLowerCase() + " scale?",
                            List.of("API and data model design", "Bottlenecks and caching or indexing", "Security and failure handling")
                    ));
                } else if (type == InterviewType.MIXED && i % 3 == 1) {
                    bank.add(new GeneratedQuestionItem(
                            "PROJECT",
                            skill,
                            "Walk through how you used " + skill + " in a recent project, including one challenging trade-off you had to make.",
                            List.of("Architectural role of the technology", "Concrete implementation details", "Trade-off and measurable impact")
                    ));
                } else {
                    bank.add(new GeneratedQuestionItem(
                            "TECHNICAL",
                            skill,
                            "Explain the core principles and common pitfalls of " + skill + " that a " + targetRole + " must understand.",
                            List.of("Core mechanism and internals", "Best practices in production", "Common failure mode and prevention")
                    ));
                }
            }
        }

        while (bank.size() < count) {
            bank.add(new GeneratedQuestionItem(
                    "TECHNICAL",
                    targetRole,
                    "What are the most critical security, performance, and testing practices you apply when building production features for a " + targetRole + " role?",
                    List.of("Authentication and input validation", "Query and latency optimization", "Automated testing strategy")
            ));
        }

        return bank.subList(0, count);
    }

    private int computeWeightedQuestionScore(int technical, int completeness, int clarity) {
        double weighted = (technical * 0.50) + (completeness * 0.30) + (clarity * 0.20);
        return clampScore((int) Math.round(weighted));
    }

    private Integer extractScore(String value) {
        Matcher matcher = NUMBER_PATTERN.matcher(value);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group());
        }
        return null;
    }

    private int clampScore(int score) {
        return Math.max(0, Math.min(100, score));
    }

    private String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }

    public record QuestionGenerationBundle(
            List<GeneratedQuestionItem> questions,
            boolean aiGenerated
    ) {}
}
