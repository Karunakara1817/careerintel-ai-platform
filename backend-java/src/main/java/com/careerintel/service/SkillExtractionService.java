package com.careerintel.service;

import com.careerintel.entity.Skill;
import com.careerintel.repository.SkillRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class SkillExtractionService {

    private static final List<String> STANDARD_SKILLS = List.of(
            "Java", "Python", "JavaScript", "TypeScript", "C", "C++", "C#", "Go", "Kotlin", "SQL",
            "Spring Boot", "Spring Security", "Spring Data JPA", "Spring AI", "Spring Cloud", "Hibernate",
            "Node.js", "Express.js", "React", "Angular", "Vue.js", "Next.js", "HTML", "CSS", "Tailwind CSS",
            "MySQL", "PostgreSQL", "MongoDB", "Redis", "Oracle", "SQLite", "Kafka", "RabbitMQ",
            "REST API", "GraphQL", "Microservices", "JWT", "OAuth2", "Maven", "Gradle",
            "Git", "GitHub", "Docker", "Kubernetes", "AWS", "Azure", "GCP", "Linux", "CI/CD", "Jenkins",
            "JUnit", "Mockito", "Postman", "Swagger", "OpenAPI", "Selenium",
            "Data Structures", "Algorithms", "OOP", "System Design", "DBMS", "Operating Systems", "Computer Networks",
            "Machine Learning", "Deep Learning", "LangChain", "RAG", "TensorFlow", "PyTorch"
    );

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "from", "have", "will", "your", "you",
            "are", "our", "all", "can", "not", "but", "was", "were", "has", "had", "been", "being",
            "into", "over", "under", "about", "more", "than", "such", "also", "other", "their",
            "they", "them", "these", "those", "which", "who", "what", "when", "where", "how",
            "role", "team", "work", "working", "strong", "good", "experience", "years", "year",
            "ability", "knowledge", "understanding", "skills", "skill", "looking", "seeking",
            "candidate", "candidates", "should", "must", "nice", "plus", "required", "preferred",
            "responsibilities", "requirements", "qualifications", "company", "position", "job",
            "using", "build", "building", "develop", "developing", "software", "engineer", "developer"
    );

    private final SkillRepository skillRepository;

    public SkillExtractionService(SkillRepository skillRepository) {
        this.skillRepository = skillRepository;
    }

    public List<String> extractSkillsFromText(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        Map<String, String> catalog = new LinkedHashMap<>();
        for (String skill : STANDARD_SKILLS) {
            catalog.put(skill.toLowerCase(), skill);
        }
        for (Skill dbSkill : skillRepository.findAll()) {
            catalog.putIfAbsent(dbSkill.getNormalizedName(), dbSkill.getName());
        }

        List<String> matched = new ArrayList<>();
        for (String displayName : catalog.values()) {
            if (containsSkill(text, displayName)) {
                matched.add(displayName);
            }
        }
        return matched;
    }

    public boolean containsSkill(String text, String skillName) {
        if (text == null || text.isBlank() || skillName == null || skillName.isBlank()) {
            return false;
        }
        Pattern pattern = Pattern.compile(
                "(?i)(?<![a-zA-Z0-9_+#])" + Pattern.quote(skillName.trim()) + "(?![a-zA-Z0-9_+#])"
        );
        return pattern.matcher(text).find();
    }

    public List<String> normalizeSkillList(List<String> rawSkills) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return List.of();
        }
        Map<String, String> unique = new LinkedHashMap<>();
        for (String raw : rawSkills) {
            if (raw == null) {
                continue;
            }
            String trimmed = raw.trim();
            if (!trimmed.isEmpty()) {
                unique.putIfAbsent(trimmed.toLowerCase(), trimmed);
            }
        }
        return new ArrayList<>(unique.values());
    }

    public int computeKeywordOverlapScore(String jdText, String resumeText) {
        Set<String> jdKeywords = extractKeywords(jdText);
        if (jdKeywords.isEmpty()) {
            return 0;
        }
        Set<String> resumeKeywords = extractKeywords(resumeText);
        if (resumeKeywords.isEmpty()) {
            return 0;
        }

        long matchedCount = jdKeywords.stream()
                .filter(resumeKeywords::contains)
                .count();

        double rawRatio = (matchedCount * 100.0) / jdKeywords.size();
        int normalized = (int) Math.round(Math.min(100.0, rawRatio * 1.4));
        return Math.max(0, Math.min(100, normalized));
    }

    public String joinComma(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        return String.join(", ", values);
    }

    public List<String> splitComma(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    private Set<String> extractKeywords(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }
        String cleaned = text.toLowerCase().replaceAll("[^a-z0-9+#.\\s-]", " ");
        for (String token : cleaned.split("\\s+")) {
            String trimmed = token.replaceAll("^[.-]+|[.-]+$", "");
            if (trimmed.length() >= 3 && !STOP_WORDS.contains(trimmed) && !trimmed.matches("\\d+")) {
                tokens.add(trimmed);
            }
        }
        return tokens;
    }
}
