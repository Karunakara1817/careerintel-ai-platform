package com.careerintel.service;

import com.careerintel.dto.resume.ResumeParsedData;
import com.careerintel.entity.Skill;
import com.careerintel.exception.BadRequestException;
import com.careerintel.repository.SkillRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ResumeParserService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}"
    );
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(?:\\+?\\d{1,3}[\\s.-]?)?(?:\\(?\\d{3,5}\\)?[\\s.-]?)?\\d{3,5}[\\s.-]?\\d{4,5}"
    );
    private static final Pattern GITHUB_PATTERN = Pattern.compile(
            "(?i)(?:https?://)?(?:www\\.)?github\\.com/[a-zA-Z0-9_-]+"
    );
    private static final Pattern LINKEDIN_PATTERN = Pattern.compile(
            "(?i)(?:https?://)?(?:www\\.)?linkedin\\.com/in/[a-zA-Z0-9_-]+"
    );
    private static final Pattern METRIC_PATTERN = Pattern.compile(
            "\\b\\d+(?:\\.\\d+)?\\s*(?:%|ms|sec|seconds|x|\\+|k|m|users|requests|endpoints|tables|apis)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final List<String> BUILT_IN_SKILLS = List.of(
            "Java", "Python", "JavaScript", "TypeScript", "C", "C++", "C#", "Go", "Kotlin", "SQL",
            "Spring Boot", "Spring Security", "Spring Data JPA", "Spring AI", "Hibernate",
            "Node.js", "Express.js", "React", "Angular", "Vue.js", "Next.js", "HTML", "CSS", "Tailwind CSS",
            "MySQL", "PostgreSQL", "MongoDB", "Redis", "Oracle", "SQLite",
            "REST API", "GraphQL", "Microservices", "JWT", "OAuth2", "Maven", "Gradle",
            "Git", "GitHub", "Docker", "Kubernetes", "AWS", "Azure", "GCP", "Linux", "CI/CD",
            "JUnit", "Mockito", "Postman", "Swagger", "OpenAPI",
            "Data Structures", "Algorithms", "OOP", "System Design", "DBMS", "Operating Systems", "Computer Networks",
            "Machine Learning", "Deep Learning", "LangChain", "RAG", "TensorFlow", "PyTorch"
    );

    private static final List<String> ACTION_VERBS = List.of(
            "developed", "built", "designed", "implemented", "engineered", "optimized",
            "architected", "deployed", "automated", "integrated", "reduced", "improved",
            "created", "led", "delivered", "migrated", "refactored"
    );

    private static final Map<String, List<String>> SECTION_KEYWORDS = buildSectionKeywords();

    private final SkillRepository skillRepository;

    public ResumeParserService(SkillRepository skillRepository) {
        this.skillRepository = skillRepository;
    }

    public ResumeParsedData parsePdf(byte[] pdfBytes) {
        String extractedText;
        int pageCount;

        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            if (document.isEncrypted()) {
                throw new BadRequestException("Password-protected PDF resumes are not supported");
            }
            pageCount = document.getNumberOfPages();
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            extractedText = stripper.getText(document);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BadRequestException("Failed to extract text from the uploaded PDF");
        }

        String normalizedText = normalizeText(extractedText);
        if (normalizedText.length() < 40) {
            throw new BadRequestException(
                    "Could not extract readable text from this PDF. Please upload a text-based PDF resume"
            );
        }

        int wordCount = countWords(normalizedText);
        String email = extractFirstMatch(EMAIL_PATTERN, normalizedText);
        String phone = extractPhone(normalizedText);
        String githubUrl = normalizeUrl(extractFirstMatch(GITHUB_PATTERN, normalizedText));
        String linkedinUrl = normalizeUrl(extractFirstMatch(LINKEDIN_PATTERN, normalizedText));
        List<String> detectedSections = detectSections(normalizedText);
        List<String> extractedSkills = extractSkills(normalizedText);

        QualityEvaluation evaluation = evaluateQuality(
                normalizedText,
                pageCount,
                wordCount,
                email,
                phone,
                githubUrl,
                linkedinUrl,
                detectedSections,
                extractedSkills
        );

        return new ResumeParsedData(
                normalizedText,
                pageCount,
                wordCount,
                extractedSkills,
                detectedSections,
                email,
                phone,
                githubUrl,
                linkedinUrl,
                evaluation.score(),
                evaluation.feedback()
        );
    }

    private String normalizeText(String raw) {
        if (raw == null) {
            return "";
        }
        String unifiedLineEndings = raw.replace("\r\n", "\n").replace("\r", "\n");
        String collapsedSpaces = unifiedLineEndings.replaceAll("[ \\t\\f\\u00A0]+", " ");
        String collapsedNewlines = collapsedSpaces.replaceAll("\\n{3,}", "\n\n");
        return collapsedNewlines.trim();
    }

    private int countWords(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        return text.trim().split("\\s+").length;
    }

    private String extractFirstMatch(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group().trim() : null;
    }

    private String extractPhone(String text) {
        Matcher matcher = PHONE_PATTERN.matcher(text);
        while (matcher.find()) {
            String candidate = matcher.group().trim();
            String digitsOnly = candidate.replaceAll("\\D", "");
            if (digitsOnly.length() >= 10 && digitsOnly.length() <= 13) {
                return candidate;
            }
        }
        return null;
    }

    private String normalizeUrl(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String trimmed = url.trim();
        if (!trimmed.toLowerCase().startsWith("http")) {
            return "https://" + trimmed;
        }
        return trimmed;
    }

    private List<String> detectSections(String text) {
        Set<String> found = new LinkedHashSet<>();
        String[] lines = text.split("\\n");
        for (String line : lines) {
            String cleanedLine = line.trim().replaceAll("[:\\-|•]+", "").trim().toLowerCase();
            if (cleanedLine.isEmpty() || cleanedLine.length() > 45) {
                continue;
            }
            for (Map.Entry<String, List<String>> entry : SECTION_KEYWORDS.entrySet()) {
                for (String keyword : entry.getValue()) {
                    if (cleanedLine.equals(keyword) || cleanedLine.startsWith(keyword + " ")) {
                        found.add(entry.getKey());
                        break;
                    }
                }
            }
        }
        return new ArrayList<>(found);
    }

    private List<String> extractSkills(String text) {
        Map<String, String> catalog = new LinkedHashMap<>();
        for (String builtIn : BUILT_IN_SKILLS) {
            catalog.put(builtIn.toLowerCase(), builtIn);
        }
        for (Skill dbSkill : skillRepository.findAll()) {
            catalog.putIfAbsent(dbSkill.getNormalizedName(), dbSkill.getName());
        }

        List<String> matched = new ArrayList<>();
        for (String displayName : catalog.values()) {
            Pattern skillPattern = Pattern.compile(
                    "(?i)(?<![a-zA-Z0-9_+#])" + Pattern.quote(displayName) + "(?![a-zA-Z0-9_+#])"
            );
            if (skillPattern.matcher(text).find()) {
                matched.add(displayName);
            }
        }
        return matched;
    }

    private QualityEvaluation evaluateQuality(
            String text,
            int pageCount,
            int wordCount,
            String email,
            String phone,
            String githubUrl,
            String linkedinUrl,
            List<String> sections,
            List<String> skills
    ) {
        int score = 0;
        List<String> feedback = new ArrayList<>();

        if (email != null) {
            score += 6;
        } else {
            feedback.add("Add a clear professional email address in the header");
        }

        if (phone != null) {
            score += 4;
        } else {
            feedback.add("Include a contact phone number");
        }

        if (githubUrl != null) {
            score += 5;
        } else {
            feedback.add("Add your GitHub profile link to showcase code repositories");
        }

        if (linkedinUrl != null) {
            score += 5;
        } else {
            feedback.add("Include your LinkedIn profile URL");
        }

        int coreSectionsMatched = 0;
        List<String> expectedCore = List.of("EDUCATION", "SKILLS", "PROJECTS", "EXPERIENCE");
        for (String core : expectedCore) {
            if (sections.contains(core)) {
                coreSectionsMatched++;
            }
        }
        score += coreSectionsMatched * 5;
        if (sections.contains("SUMMARY")) {
            score += 5;
        } else {
            feedback.add("Add a concise professional summary tailored to your target role");
        }
        if (coreSectionsMatched < 3) {
            feedback.add("Use standard ATS headings such as Education, Technical Skills, Projects, and Experience");
        }

        if (wordCount >= 250 && wordCount <= 900) {
            score += 15;
        } else if (wordCount >= 150 && wordCount <= 1200) {
            score += 10;
            feedback.add("Aim for 300 to 800 words for optimal ATS and recruiter readability");
        } else {
            score += 4;
            feedback.add("Resume length is outside the ideal range; keep it concise and focused within 1 to 2 pages");
        }

        if (pageCount > 2) {
            score = Math.max(0, score - 5);
            feedback.add("Reduce resume length to 1 or 2 pages for early-career software roles");
        }

        if (skills.size() >= 8) {
            score += 15;
        } else if (skills.size() >= 4) {
            score += 10;
            feedback.add("Highlight additional relevant frameworks, databases, and tools in a dedicated Technical Skills section");
        } else {
            score += 4;
            feedback.add("Very few technical skills were detected; explicitly list languages, frameworks, and databases");
        }

        int metricCount = 0;
        Matcher metricMatcher = METRIC_PATTERN.matcher(text);
        while (metricMatcher.find()) {
            metricCount++;
        }
        if (metricCount >= 3) {
            score += 15;
        } else if (metricCount >= 1) {
            score += 8;
            feedback.add("Add more measurable results such as percentages, latency reductions, or user/API scale");
        } else {
            feedback.add("Quantify project and internship impact using concrete metrics and numbers");
        }

        String lowerText = text.toLowerCase();
        long actionVerbHits = ACTION_VERBS.stream()
                .filter(verb -> Pattern.compile("\\b" + verb + "\\b").matcher(lowerText).find())
                .count();
        if (actionVerbHits >= 4) {
            score += 10;
        } else if (actionVerbHits >= 2) {
            score += 6;
            feedback.add("Start more bullet points with strong engineering action verbs such as Built, Designed, or Optimized");
        } else {
            score += 2;
            feedback.add("Rewrite passive descriptions using strong action verbs");
        }

        int finalScore = Math.min(100, Math.max(0, score));
        return new QualityEvaluation(finalScore, feedback);
    }

    private static Map<String, List<String>> buildSectionKeywords() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put("SUMMARY", List.of("summary", "professional summary", "objective", "career objective", "profile", "about me"));
        map.put("EDUCATION", List.of("education", "academic background", "academics", "qualifications"));
        map.put("SKILLS", List.of("skills", "technical skills", "core competencies", "technologies", "tech stack"));
        map.put("PROJECTS", List.of("projects", "personal projects", "academic projects", "key projects"));
        map.put("EXPERIENCE", List.of("experience", "work experience", "internships", "internship", "employment", "professional experience"));
        map.put("CERTIFICATIONS", List.of("certifications", "certificates", "licenses", "courses"));
        map.put("ACHIEVEMENTS", List.of("achievements", "awards", "honors", "accomplishments"));
        return map;
    }

    private record QualityEvaluation(int score, List<String> feedback) {}
}
