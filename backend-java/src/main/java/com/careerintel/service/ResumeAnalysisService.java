package com.careerintel.service;

import com.careerintel.dto.analysis.AiExplanationResult;
import com.careerintel.dto.analysis.ResumeAnalysisDto;
import com.careerintel.dto.analysis.RunAnalysisRequest;
import com.careerintel.entity.JobDescription;
import com.careerintel.entity.Resume;
import com.careerintel.entity.ResumeAnalysis;
import com.careerintel.entity.User;
import com.careerintel.exception.BadRequestException;
import com.careerintel.exception.ResourceNotFoundException;
import com.careerintel.repository.JobDescriptionRepository;
import com.careerintel.repository.ResumeAnalysisRepository;
import com.careerintel.repository.ResumeRepository;
import com.careerintel.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class ResumeAnalysisService {

    private static final String ITEM_DELIMITER = " || ";

    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final ResumeRepository resumeRepository;
    private final JobDescriptionRepository jobDescriptionRepository;
    private final UserRepository userRepository;
    private final SkillExtractionService skillExtractionService;
    private final GeminiAnalysisService geminiAnalysisService;

    public ResumeAnalysisService(
            ResumeAnalysisRepository resumeAnalysisRepository,
            ResumeRepository resumeRepository,
            JobDescriptionRepository jobDescriptionRepository,
            UserRepository userRepository,
            SkillExtractionService skillExtractionService,
            GeminiAnalysisService geminiAnalysisService
    ) {
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.resumeRepository = resumeRepository;
        this.jobDescriptionRepository = jobDescriptionRepository;
        this.userRepository = userRepository;
        this.skillExtractionService = skillExtractionService;
        this.geminiAnalysisService = geminiAnalysisService;
    }

    @Transactional
    public ResumeAnalysisDto runAnalysis(Long userId, RunAnalysisRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Resume resume = resolveResume(userId, request.resumeId());
        JobDescription jd = jobDescriptionRepository.findByIdAndUserId(request.jobDescriptionId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Job description not found"));

        List<String> requiredSkills = skillExtractionService.splitComma(jd.getRequiredSkills());
        List<String> preferredSkills = skillExtractionService.splitComma(jd.getPreferredSkills());
        List<String> resumeExtractedSkills = skillExtractionService.splitComma(resume.getExtractedSkills());
        String resumeText = resume.getRawText();

        List<String> matchedRequired = new ArrayList<>();
        List<String> missingRequired = new ArrayList<>();
        for (String skill : requiredSkills) {
            if (isSkillPresentInResume(skill, resumeExtractedSkills, resumeText)) {
                matchedRequired.add(skill);
            } else {
                missingRequired.add(skill);
            }
        }

        List<String> matchedPreferred = new ArrayList<>();
        List<String> missingPreferred = new ArrayList<>();
        for (String skill : preferredSkills) {
            if (isSkillPresentInResume(skill, resumeExtractedSkills, resumeText)) {
                matchedPreferred.add(skill);
            } else {
                missingPreferred.add(skill);
            }
        }

        Set<String> jdSkillsLower = new LinkedHashSet<>();
        requiredSkills.forEach(s -> jdSkillsLower.add(s.toLowerCase()));
        preferredSkills.forEach(s -> jdSkillsLower.add(s.toLowerCase()));

        List<String> extraResumeSkills = resumeExtractedSkills.stream()
                .filter(skill -> !jdSkillsLower.contains(skill.toLowerCase()))
                .toList();

        int keywordOverlapScore = skillExtractionService.computeKeywordOverlapScore(
                jd.getRawDescription(),
                resumeText
        );

        int requiredSkillScore = requiredSkills.isEmpty()
                ? keywordOverlapScore
                : (int) Math.round((matchedRequired.size() * 100.0) / requiredSkills.size());

        int preferredSkillScore = preferredSkills.isEmpty()
                ? requiredSkillScore
                : (int) Math.round((matchedPreferred.size() * 100.0) / preferredSkills.size());

        int matchScore = computeOverallMatchScore(
                !requiredSkills.isEmpty(),
                !preferredSkills.isEmpty(),
                requiredSkillScore,
                preferredSkillScore,
                keywordOverlapScore
        );

        int resumeQualityScore = resume.getQualityScore();

        AiExplanationResult explanation = geminiAnalysisService.generateExplanation(
                user.isAiConsentGranted(),
                jd.getCompanyName(),
                jd.getRoleTitle(),
                matchScore,
                requiredSkillScore,
                preferredSkillScore,
                keywordOverlapScore,
                resumeQualityScore,
                matchedRequired,
                missingRequired,
                matchedPreferred,
                missingPreferred,
                resumeText,
                jd.getRawDescription()
        );

        ResumeAnalysis analysis = ResumeAnalysis.builder()
                .user(user)
                .resume(resume)
                .jobDescription(jd)
                .matchScore(matchScore)
                .requiredSkillScore(requiredSkillScore)
                .preferredSkillScore(preferredSkillScore)
                .keywordOverlapScore(keywordOverlapScore)
                .resumeQualityScore(resumeQualityScore)
                .matchedRequiredSkills(skillExtractionService.joinComma(matchedRequired))
                .missingRequiredSkills(skillExtractionService.joinComma(missingRequired))
                .matchedPreferredSkills(skillExtractionService.joinComma(matchedPreferred))
                .missingPreferredSkills(skillExtractionService.joinComma(missingPreferred))
                .extraResumeSkills(skillExtractionService.joinComma(extraResumeSkills))
                .aiSummary(explanation.summary())
                .aiStrengths(joinItems(explanation.strengths()))
                .aiGaps(joinItems(explanation.gaps()))
                .aiRecommendations(joinItems(explanation.recommendations()))
                .aiGenerated(explanation.aiGenerated())
                .build();

        ResumeAnalysis saved = resumeAnalysisRepository.save(analysis);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<ResumeAnalysisDto> listAnalyses(Long userId, Long jobDescriptionId, Long resumeId) {
        List<ResumeAnalysis> records;
        if (jobDescriptionId != null) {
            records = resumeAnalysisRepository.findAllByUserIdAndJobDescriptionIdOrderByCreatedAtDesc(
                    userId,
                    jobDescriptionId
            );
        } else if (resumeId != null) {
            records = resumeAnalysisRepository.findAllByUserIdAndResumeIdOrderByCreatedAtDesc(userId, resumeId);
        } else {
            records = resumeAnalysisRepository.findAllByUserIdOrderByCreatedAtDesc(userId);
        }
        return records.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public ResumeAnalysisDto getAnalysis(Long userId, Long analysisId) {
        ResumeAnalysis analysis = resumeAnalysisRepository.findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume analysis not found"));
        return toDto(analysis);
    }

    @Transactional
    public void deleteAnalysis(Long userId, Long analysisId) {
        ResumeAnalysis analysis = resumeAnalysisRepository.findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume analysis not found"));
        resumeAnalysisRepository.delete(analysis);
    }

    private Resume resolveResume(Long userId, Long resumeId) {
        if (resumeId != null) {
            return resumeRepository.findByIdAndUserId(resumeId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Resume version not found"));
        }
        return resumeRepository.findByUserIdAndPrimaryResumeTrue(userId)
                .orElseThrow(() -> new BadRequestException("No primary resume found. Upload a resume first"));
    }

    private boolean isSkillPresentInResume(String skill, List<String> extractedSkills, String rawText) {
        for (String existing : extractedSkills) {
            if (existing.equalsIgnoreCase(skill)) {
                return true;
            }
        }
        return skillExtractionService.containsSkill(rawText, skill);
    }

    private int computeOverallMatchScore(
            boolean hasRequired,
            boolean hasPreferred,
            int requiredScore,
            int preferredScore,
            int keywordScore
    ) {
        double raw;
        if (hasRequired && hasPreferred) {
            raw = (requiredScore * 0.60) + (preferredScore * 0.20) + (keywordScore * 0.20);
        } else if (hasRequired) {
            raw = (requiredScore * 0.75) + (keywordScore * 0.25);
        } else {
            raw = keywordScore;
        }
        return (int) Math.round(Math.max(0.0, Math.min(100.0, raw)));
    }

    private String joinItems(List<String> items) {
        if (items == null || items.isEmpty()) {
            return "";
        }
        return String.join(ITEM_DELIMITER, items);
    }

    private List<String> splitItems(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split("\\|\\|"))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    private ResumeAnalysisDto toDto(ResumeAnalysis analysis) {
        return new ResumeAnalysisDto(
                analysis.getId(),
                analysis.getResume().getId(),
                analysis.getResume().getTitle(),
                analysis.getResume().getVersionNumber(),
                analysis.getJobDescription().getId(),
                analysis.getJobDescription().getCompanyName(),
                analysis.getJobDescription().getRoleTitle(),
                analysis.getMatchScore(),
                analysis.getRequiredSkillScore(),
                analysis.getPreferredSkillScore(),
                analysis.getKeywordOverlapScore(),
                analysis.getResumeQualityScore(),
                skillExtractionService.splitComma(analysis.getMatchedRequiredSkills()),
                skillExtractionService.splitComma(analysis.getMissingRequiredSkills()),
                skillExtractionService.splitComma(analysis.getMatchedPreferredSkills()),
                skillExtractionService.splitComma(analysis.getMissingPreferredSkills()),
                skillExtractionService.splitComma(analysis.getExtraResumeSkills()),
                analysis.getAiSummary(),
                splitItems(analysis.getAiStrengths()),
                splitItems(analysis.getAiGaps()),
                splitItems(analysis.getAiRecommendations()),
                analysis.isAiGenerated(),
                analysis.getCreatedAt()
        );
    }
}
