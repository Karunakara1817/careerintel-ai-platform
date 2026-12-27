package com.careerintel.service;

import com.careerintel.dto.admin.AdminSkillDto;
import com.careerintel.dto.admin.AdminSkillRequest;
import com.careerintel.dto.admin.AdminUserDto;
import com.careerintel.dto.admin.PlatformMetricsDto;
import com.careerintel.dto.admin.UpdateUserRoleRequest;
import com.careerintel.dto.admin.UpdateUserStatusRequest;
import com.careerintel.entity.InterviewStatus;
import com.careerintel.entity.Role;
import com.careerintel.entity.Skill;
import com.careerintel.entity.User;
import com.careerintel.exception.BadRequestException;
import com.careerintel.exception.DuplicateResourceException;
import com.careerintel.exception.ResourceNotFoundException;
import com.careerintel.repository.InterviewSessionRepository;
import com.careerintel.repository.JobApplicationRepository;
import com.careerintel.repository.JobDescriptionRepository;
import com.careerintel.repository.ReadinessAssessmentRepository;
import com.careerintel.repository.ResumeAnalysisRepository;
import com.careerintel.repository.ResumeRepository;
import com.careerintel.repository.SkillRepository;
import com.careerintel.repository.UserRepository;
import com.careerintel.repository.UserSkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final SkillRepository skillRepository;
    private final UserSkillRepository userSkillRepository;
    private final ResumeRepository resumeRepository;
    private final JobDescriptionRepository jobDescriptionRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final InterviewSessionRepository interviewSessionRepository;
    private final ReadinessAssessmentRepository readinessAssessmentRepository;
    private final JobApplicationRepository jobApplicationRepository;

    public AdminService(
            UserRepository userRepository,
            SkillRepository skillRepository,
            UserSkillRepository userSkillRepository,
            ResumeRepository resumeRepository,
            JobDescriptionRepository jobDescriptionRepository,
            ResumeAnalysisRepository resumeAnalysisRepository,
            InterviewSessionRepository interviewSessionRepository,
            ReadinessAssessmentRepository readinessAssessmentRepository,
            JobApplicationRepository jobApplicationRepository
    ) {
        this.userRepository = userRepository;
        this.skillRepository = skillRepository;
        this.userSkillRepository = userSkillRepository;
        this.resumeRepository = resumeRepository;
        this.jobDescriptionRepository = jobDescriptionRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.interviewSessionRepository = interviewSessionRepository;
        this.readinessAssessmentRepository = readinessAssessmentRepository;
        this.jobApplicationRepository = jobApplicationRepository;
    }

    @Transactional(readOnly = true)
    public PlatformMetricsDto getPlatformMetrics() {
        List<AdminUserDto> recentUsers = userRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .limit(10)
                .map(this::toAdminUserDto)
                .toList();

        return new PlatformMetricsDto(
                userRepository.count(),
                userRepository.countByActiveTrue(),
                userRepository.countByRole(Role.CANDIDATE),
                userRepository.countByRole(Role.ADMIN),
                resumeRepository.count(),
                jobDescriptionRepository.count(),
                resumeAnalysisRepository.count(),
                interviewSessionRepository.count(),
                interviewSessionRepository.countByStatus(InterviewStatus.COMPLETED),
                readinessAssessmentRepository.count(),
                jobApplicationRepository.count(),
                skillRepository.count(),
                recentUsers
        );
    }

    @Transactional(readOnly = true)
    public List<AdminUserDto> listUsers() {
        return userRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toAdminUserDto)
                .toList();
    }

    @Transactional
    public AdminUserDto updateUserStatus(Long actingAdminId, Long targetUserId, UpdateUserStatusRequest request) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (actingAdminId.equals(targetUserId) && !Boolean.TRUE.equals(request.active())) {
            throw new BadRequestException("Administrators cannot deactivate their own account");
        }

        boolean nextActive = Boolean.TRUE.equals(request.active());
        target.setActive(nextActive);
        if (!nextActive) {
            target.setRefreshTokenHash(null);
        }

        return toAdminUserDto(userRepository.save(target));
    }

    @Transactional
    public AdminUserDto updateUserRole(Long actingAdminId, Long targetUserId, UpdateUserRoleRequest request) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (actingAdminId.equals(targetUserId) && request.role() != Role.ADMIN) {
            throw new BadRequestException("Administrators cannot demote their own role");
        }

        target.setRole(request.role());
        return toAdminUserDto(userRepository.save(target));
    }

    @Transactional(readOnly = true)
    public List<AdminSkillDto> listCatalogSkills() {
        return skillRepository.findAllByOrderByNameAsc()
                .stream()
                .map(this::toAdminSkillDto)
                .toList();
    }

    @Transactional
    public AdminSkillDto createCatalogSkill(AdminSkillRequest request) {
        String cleanName = request.name().trim();
        String normalized = cleanName.toLowerCase();

        if (skillRepository.findByNormalizedName(normalized).isPresent()) {
            throw new DuplicateResourceException("Skill already exists in the catalog: " + cleanName);
        }

        Skill skill = Skill.builder()
                .name(cleanName)
                .normalizedName(normalized)
                .category(request.category())
                .build();

        return toAdminSkillDto(skillRepository.save(skill));
    }

    @Transactional
    public AdminSkillDto updateCatalogSkill(Long skillId, AdminSkillRequest request) {
        Skill skill = skillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Catalog skill not found"));

        String cleanName = request.name().trim();
        String normalized = cleanName.toLowerCase();

        skillRepository.findByNormalizedName(normalized)
                .filter(existing -> !existing.getId().equals(skillId))
                .ifPresent(existing -> {
                    throw new DuplicateResourceException("Another skill with this name already exists");
                });

        skill.setName(cleanName);
        skill.setNormalizedName(normalized);
        skill.setCategory(request.category());

        return toAdminSkillDto(skillRepository.save(skill));
    }

    @Transactional
    public void deleteCatalogSkill(Long skillId) {
        Skill skill = skillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Catalog skill not found"));

        userSkillRepository.deleteAllBySkillId(skillId);
        skillRepository.delete(skill);
    }

    private AdminUserDto toAdminUserDto(User user) {
        return new AdminUserDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.isAiConsentGranted(),
                user.getLastLoginAt(),
                user.getCreatedAt()
        );
    }

    private AdminSkillDto toAdminSkillDto(Skill skill) {
        return new AdminSkillDto(
                skill.getId(),
                skill.getName(),
                skill.getNormalizedName(),
                skill.getCategory(),
                userSkillRepository.countBySkillId(skill.getId()),
                skill.getCreatedAt(),
                skill.getUpdatedAt()
        );
    }
}
