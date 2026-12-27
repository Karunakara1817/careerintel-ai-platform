package com.careerintel.service;

import com.careerintel.dto.job.JobDescriptionDto;
import com.careerintel.dto.job.JobDescriptionRequest;
import com.careerintel.entity.EmploymentType;
import com.careerintel.entity.ExperienceLevel;
import com.careerintel.entity.JobDescription;
import com.careerintel.entity.User;
import com.careerintel.exception.ResourceNotFoundException;
import com.careerintel.repository.JobDescriptionRepository;
import com.careerintel.repository.ResumeAnalysisRepository;
import com.careerintel.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class JobDescriptionService {

    private final JobDescriptionRepository jobDescriptionRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final UserRepository userRepository;
    private final SkillExtractionService skillExtractionService;

    public JobDescriptionService(
            JobDescriptionRepository jobDescriptionRepository,
            ResumeAnalysisRepository resumeAnalysisRepository,
            UserRepository userRepository,
            SkillExtractionService skillExtractionService
    ) {
        this.jobDescriptionRepository = jobDescriptionRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.userRepository = userRepository;
        this.skillExtractionService = skillExtractionService;
    }

    @Transactional
    public JobDescriptionDto createJobDescription(Long userId, JobDescriptionRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<String> resolvedRequired = resolveRequiredSkills(request);
        List<String> resolvedPreferred = resolvePreferredSkills(request, resolvedRequired);

        JobDescription jd = JobDescription.builder()
                .user(user)
                .companyName(request.companyName().trim())
                .roleTitle(request.roleTitle().trim())
                .location(trimOrNull(request.location()))
                .employmentType(request.employmentType() != null ? request.employmentType() : EmploymentType.FULL_TIME)
                .experienceLevel(request.experienceLevel() != null ? request.experienceLevel() : ExperienceLevel.FRESHER)
                .minExperienceYears(request.minExperienceYears())
                .rawDescription(request.rawDescription().trim())
                .requiredSkills(skillExtractionService.joinComma(resolvedRequired))
                .preferredSkills(skillExtractionService.joinComma(resolvedPreferred))
                .sourceUrl(trimOrNull(request.sourceUrl()))
                .build();

        return toDto(jobDescriptionRepository.save(jd));
    }

    @Transactional(readOnly = true)
    public List<JobDescriptionDto> listJobDescriptions(Long userId) {
        return jobDescriptionRepository.findAllByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public JobDescriptionDto getJobDescription(Long userId, Long jobDescriptionId) {
        JobDescription jd = getOwnedJobDescription(userId, jobDescriptionId);
        return toDto(jd);
    }

    @Transactional
    public JobDescriptionDto updateJobDescription(Long userId, Long jobDescriptionId, JobDescriptionRequest request) {
        JobDescription jd = getOwnedJobDescription(userId, jobDescriptionId);

        List<String> resolvedRequired = resolveRequiredSkills(request);
        List<String> resolvedPreferred = resolvePreferredSkills(request, resolvedRequired);

        jd.setCompanyName(request.companyName().trim());
        jd.setRoleTitle(request.roleTitle().trim());
        jd.setLocation(trimOrNull(request.location()));
        jd.setEmploymentType(request.employmentType() != null ? request.employmentType() : EmploymentType.FULL_TIME);
        jd.setExperienceLevel(
                request.experienceLevel() != null ? request.experienceLevel() : ExperienceLevel.FRESHER
        );
        jd.setMinExperienceYears(request.minExperienceYears());
        jd.setRawDescription(request.rawDescription().trim());
        jd.setRequiredSkills(skillExtractionService.joinComma(resolvedRequired));
        jd.setPreferredSkills(skillExtractionService.joinComma(resolvedPreferred));
        jd.setSourceUrl(trimOrNull(request.sourceUrl()));

        return toDto(jobDescriptionRepository.save(jd));
    }

    @Transactional
    public void deleteJobDescription(Long userId, Long jobDescriptionId) {
        JobDescription jd = getOwnedJobDescription(userId, jobDescriptionId);
        resumeAnalysisRepository.deleteAllByJobDescriptionIdAndUserId(jobDescriptionId, userId);
        jobDescriptionRepository.delete(jd);
    }

    private JobDescription getOwnedJobDescription(Long userId, Long jobDescriptionId) {
        return jobDescriptionRepository.findByIdAndUserId(jobDescriptionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Job description not found"));
    }

    private List<String> resolveRequiredSkills(JobDescriptionRequest request) {
        List<String> provided = skillExtractionService.normalizeSkillList(request.requiredSkills());
        if (!provided.isEmpty()) {
            return provided;
        }
        return skillExtractionService.extractSkillsFromText(request.rawDescription());
    }

    private List<String> resolvePreferredSkills(JobDescriptionRequest request, List<String> requiredSkills) {
        List<String> provided = skillExtractionService.normalizeSkillList(request.preferredSkills());
        if (provided.isEmpty()) {
            return List.of();
        }
        List<String> requiredLower = requiredSkills.stream().map(String::toLowerCase).toList();
        return provided.stream()
                .filter(skill -> !requiredLower.contains(skill.toLowerCase()))
                .toList();
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private JobDescriptionDto toDto(JobDescription jd) {
        return new JobDescriptionDto(
                jd.getId(),
                jd.getCompanyName(),
                jd.getRoleTitle(),
                jd.getLocation(),
                jd.getEmploymentType(),
                jd.getExperienceLevel(),
                jd.getMinExperienceYears(),
                jd.getRawDescription(),
                skillExtractionService.splitComma(jd.getRequiredSkills()),
                skillExtractionService.splitComma(jd.getPreferredSkills()),
                jd.getSourceUrl(),
                jd.getCreatedAt(),
                jd.getUpdatedAt()
        );
    }
}
