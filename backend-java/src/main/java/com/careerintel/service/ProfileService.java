package com.careerintel.service;

import com.careerintel.dto.auth.UserSummaryDto;
import com.careerintel.dto.profile.AiConsentRequest;
import com.careerintel.dto.profile.EducationDto;
import com.careerintel.dto.profile.EducationRequest;
import com.careerintel.dto.profile.ExperienceDto;
import com.careerintel.dto.profile.ExperienceRequest;
import com.careerintel.dto.profile.FullProfileResponse;
import com.careerintel.dto.profile.ProfileResponse;
import com.careerintel.dto.profile.ProfileUpdateRequest;
import com.careerintel.dto.profile.ProjectDto;
import com.careerintel.dto.profile.ProjectRequest;
import com.careerintel.dto.profile.UserSkillDto;
import com.careerintel.dto.profile.UserSkillRequest;
import com.careerintel.entity.Education;
import com.careerintel.entity.ExperienceType;
import com.careerintel.entity.Skill;
import com.careerintel.entity.SkillCategory;
import com.careerintel.entity.SkillProficiency;
import com.careerintel.entity.User;
import com.careerintel.entity.UserProfile;
import com.careerintel.entity.UserProject;
import com.careerintel.entity.UserSkill;
import com.careerintel.entity.WorkExperience;
import com.careerintel.exception.BadRequestException;
import com.careerintel.exception.ResourceNotFoundException;
import com.careerintel.repository.EducationRepository;
import com.careerintel.repository.SkillRepository;
import com.careerintel.repository.UserProfileRepository;
import com.careerintel.repository.UserProjectRepository;
import com.careerintel.repository.UserRepository;
import com.careerintel.repository.UserSkillRepository;
import com.careerintel.repository.WorkExperienceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final EducationRepository educationRepository;
    private final SkillRepository skillRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserProjectRepository userProjectRepository;
    private final WorkExperienceRepository workExperienceRepository;

    public ProfileService(
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            EducationRepository educationRepository,
            SkillRepository skillRepository,
            UserSkillRepository userSkillRepository,
            UserProjectRepository userProjectRepository,
            WorkExperienceRepository workExperienceRepository
    ) {
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.educationRepository = educationRepository;
        this.skillRepository = skillRepository;
        this.userSkillRepository = userSkillRepository;
        this.userProjectRepository = userProjectRepository;
        this.workExperienceRepository = workExperienceRepository;
    }

    @Transactional(readOnly = true)
    public FullProfileResponse getFullProfile(Long userId) {
        User user = getUserOrThrow(userId);
        ProfileResponse profile = userProfileRepository.findByUserId(userId)
                .map(this::toProfileResponse)
                .orElse(null);

        List<EducationDto> education = educationRepository.findAllByUserIdOrderByStartYearDesc(userId)
                .stream()
                .map(this::toEducationDto)
                .toList();

        List<UserSkillDto> skills = userSkillRepository.findAllByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toUserSkillDto)
                .toList();

        List<ProjectDto> projects = userProjectRepository.findAllByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toProjectDto)
                .toList();

        List<ExperienceDto> experiences = workExperienceRepository.findAllByUserIdOrderByStartDateDesc(userId)
                .stream()
                .map(this::toExperienceDto)
                .toList();

        return new FullProfileResponse(
                new UserSummaryDto(
                        user.getId(),
                        user.getFullName(),
                        user.getEmail(),
                        user.getRole(),
                        user.isAiConsentGranted()
                ),
                profile,
                education,
                skills,
                projects,
                experiences
        );
    }

    @Transactional
    public ProfileResponse upsertProfile(Long userId, ProfileUpdateRequest request) {
        User user = getUserOrThrow(userId);
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseGet(() -> UserProfile.builder().user(user).build());

        profile.setHeadline(trimOrNull(request.headline()));
        profile.setTargetRole(trimOrNull(request.targetRole()));
        profile.setSummary(trimOrNull(request.summary()));
        profile.setPhone(trimOrNull(request.phone()));
        profile.setLocation(trimOrNull(request.location()));
        profile.setYearsOfExperience(
                request.yearsOfExperience() != null ? request.yearsOfExperience() : BigDecimal.ZERO
        );
        profile.setGithubUrl(trimOrNull(request.githubUrl()));
        profile.setLinkedinUrl(trimOrNull(request.linkedinUrl()));
        profile.setPortfolioUrl(trimOrNull(request.portfolioUrl()));

        return toProfileResponse(userProfileRepository.save(profile));
    }

    @Transactional
    public UserSummaryDto updateAiConsent(Long userId, AiConsentRequest request) {
        User user = getUserOrThrow(userId);
        user.setAiConsentGranted(Boolean.TRUE.equals(request.aiConsentGranted()));
        User saved = userRepository.save(user);
        return new UserSummaryDto(
                saved.getId(),
                saved.getFullName(),
                saved.getEmail(),
                saved.getRole(),
                saved.isAiConsentGranted()
        );
    }

    @Transactional
    public EducationDto addEducation(Long userId, EducationRequest request) {
        validateEducationYears(request);
        User user = getUserOrThrow(userId);
        Education education = Education.builder()
                .user(user)
                .institution(request.institution().trim())
                .degree(request.degree().trim())
                .fieldOfStudy(trimOrNull(request.fieldOfStudy()))
                .startYear(request.startYear())
                .endYear(request.current() ? null : request.endYear())
                .current(request.current())
                .gradeOrCgpa(trimOrNull(request.gradeOrCgpa()))
                .build();
        return toEducationDto(educationRepository.save(education));
    }

    @Transactional
    public EducationDto updateEducation(Long userId, Long educationId, EducationRequest request) {
        validateEducationYears(request);
        Education education = educationRepository.findByIdAndUserId(educationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Education record not found"));

        education.setInstitution(request.institution().trim());
        education.setDegree(request.degree().trim());
        education.setFieldOfStudy(trimOrNull(request.fieldOfStudy()));
        education.setStartYear(request.startYear());
        education.setEndYear(request.current() ? null : request.endYear());
        education.setCurrent(request.current());
        education.setGradeOrCgpa(trimOrNull(request.gradeOrCgpa()));

        return toEducationDto(educationRepository.save(education));
    }

    @Transactional
    public void deleteEducation(Long userId, Long educationId) {
        Education education = educationRepository.findByIdAndUserId(educationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Education record not found"));
        educationRepository.delete(education);
    }

    @Transactional
    public UserSkillDto addOrUpdateSkill(Long userId, UserSkillRequest request) {
        User user = getUserOrThrow(userId);
        String cleanName = request.skillName().trim();
        String normalized = cleanName.toLowerCase();

        Skill skill = skillRepository.findByNormalizedName(normalized)
                .orElseGet(() -> skillRepository.save(
                        Skill.builder()
                                .name(cleanName)
                                .normalizedName(normalized)
                                .category(request.category() != null ? request.category() : SkillCategory.CONCEPT)
                                .build()
                ));

        UserSkill userSkill = userSkillRepository.findByUserIdAndSkillId(userId, skill.getId())
                .orElseGet(() -> UserSkill.builder().user(user).skill(skill).build());

        userSkill.setProficiency(
                request.proficiency() != null ? request.proficiency() : SkillProficiency.INTERMEDIATE
        );
        userSkill.setEvidenceNote(trimOrNull(request.evidenceNote()));

        return toUserSkillDto(userSkillRepository.save(userSkill));
    }

    @Transactional
    public void deleteSkill(Long userId, Long userSkillId) {
        UserSkill userSkill = userSkillRepository.findByIdAndUserId(userSkillId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill record not found"));
        userSkillRepository.delete(userSkill);
    }

    @Transactional
    public ProjectDto addProject(Long userId, ProjectRequest request) {
        validateDateRange(request.startDate(), request.endDate());
        User user = getUserOrThrow(userId);
        UserProject project = UserProject.builder()
                .user(user)
                .title(request.title().trim())
                .description(request.description().trim())
                .techStack(trimOrNull(request.techStack()))
                .repoUrl(trimOrNull(request.repoUrl()))
                .liveUrl(trimOrNull(request.liveUrl()))
                .startDate(request.startDate())
                .endDate(request.endDate())
                .build();
        return toProjectDto(userProjectRepository.save(project));
    }

    @Transactional
    public ProjectDto updateProject(Long userId, Long projectId, ProjectRequest request) {
        validateDateRange(request.startDate(), request.endDate());
        UserProject project = userProjectRepository.findByIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project record not found"));

        project.setTitle(request.title().trim());
        project.setDescription(request.description().trim());
        project.setTechStack(trimOrNull(request.techStack()));
        project.setRepoUrl(trimOrNull(request.repoUrl()));
        project.setLiveUrl(trimOrNull(request.liveUrl()));
        project.setStartDate(request.startDate());
        project.setEndDate(request.endDate());

        return toProjectDto(userProjectRepository.save(project));
    }

    @Transactional
    public void deleteProject(Long userId, Long projectId) {
        UserProject project = userProjectRepository.findByIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project record not found"));
        userProjectRepository.delete(project);
    }

    @Transactional
    public ExperienceDto addExperience(Long userId, ExperienceRequest request) {
        validateDateRange(request.startDate(), request.current() ? null : request.endDate());
        User user = getUserOrThrow(userId);
        WorkExperience experience = WorkExperience.builder()
                .user(user)
                .companyName(request.companyName().trim())
                .roleTitle(request.roleTitle().trim())
                .experienceType(request.experienceType() != null ? request.experienceType() : ExperienceType.INTERNSHIP)
                .location(trimOrNull(request.location()))
                .startDate(request.startDate())
                .endDate(request.current() ? null : request.endDate())
                .current(request.current())
                .description(trimOrNull(request.description()))
                .build();
        return toExperienceDto(workExperienceRepository.save(experience));
    }

    @Transactional
    public ExperienceDto updateExperience(Long userId, Long experienceId, ExperienceRequest request) {
        validateDateRange(request.startDate(), request.current() ? null : request.endDate());
        WorkExperience experience = workExperienceRepository.findByIdAndUserId(experienceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Experience record not found"));

        experience.setCompanyName(request.companyName().trim());
        experience.setRoleTitle(request.roleTitle().trim());
        experience.setExperienceType(
                request.experienceType() != null ? request.experienceType() : ExperienceType.INTERNSHIP
        );
        experience.setLocation(trimOrNull(request.location()));
        experience.setStartDate(request.startDate());
        experience.setEndDate(request.current() ? null : request.endDate());
        experience.setCurrent(request.current());
        experience.setDescription(trimOrNull(request.description()));

        return toExperienceDto(workExperienceRepository.save(experience));
    }

    @Transactional
    public void deleteExperience(Long userId, Long experienceId) {
        WorkExperience experience = workExperienceRepository.findByIdAndUserId(experienceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Experience record not found"));
        workExperienceRepository.delete(experience);
    }

    private User getUserOrThrow(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private void validateEducationYears(EducationRequest request) {
        if (!request.current() && request.endYear() != null && request.endYear() < request.startYear()) {
            throw new BadRequestException("End year cannot be earlier than start year");
        }
    }

    private void validateDateRange(java.time.LocalDate startDate, java.time.LocalDate endDate) {
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new BadRequestException("End date cannot be earlier than start date");
        }
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ProfileResponse toProfileResponse(UserProfile profile) {
        return new ProfileResponse(
                profile.getId(),
                profile.getHeadline(),
                profile.getTargetRole(),
                profile.getSummary(),
                profile.getPhone(),
                profile.getLocation(),
                profile.getYearsOfExperience(),
                profile.getGithubUrl(),
                profile.getLinkedinUrl(),
                profile.getPortfolioUrl()
        );
    }

    private EducationDto toEducationDto(Education education) {
        return new EducationDto(
                education.getId(),
                education.getInstitution(),
                education.getDegree(),
                education.getFieldOfStudy(),
                education.getStartYear(),
                education.getEndYear(),
                education.isCurrent(),
                education.getGradeOrCgpa()
        );
    }

    private UserSkillDto toUserSkillDto(UserSkill userSkill) {
        return new UserSkillDto(
                userSkill.getId(),
                userSkill.getSkill().getId(),
                userSkill.getSkill().getName(),
                userSkill.getSkill().getCategory(),
                userSkill.getProficiency(),
                userSkill.getEvidenceNote()
        );
    }

    private ProjectDto toProjectDto(UserProject project) {
        return new ProjectDto(
                project.getId(),
                project.getTitle(),
                project.getDescription(),
                project.getTechStack(),
                project.getRepoUrl(),
                project.getLiveUrl(),
                project.getStartDate(),
                project.getEndDate()
        );
    }

    private ExperienceDto toExperienceDto(WorkExperience experience) {
        return new ExperienceDto(
                experience.getId(),
                experience.getCompanyName(),
                experience.getRoleTitle(),
                experience.getExperienceType(),
                experience.getLocation(),
                experience.getStartDate(),
                experience.getEndDate(),
                experience.isCurrent(),
                experience.getDescription()
        );
    }
}
