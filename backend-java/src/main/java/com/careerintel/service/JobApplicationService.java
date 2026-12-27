package com.careerintel.service;

import com.careerintel.dto.application.ApplicationStatusUpdateRequest;
import com.careerintel.dto.application.JobApplicationDto;
import com.careerintel.dto.application.JobApplicationRequest;
import com.careerintel.entity.ApplicationStatus;
import com.careerintel.entity.JobApplication;
import com.careerintel.entity.JobDescription;
import com.careerintel.entity.ReadinessAssessment;
import com.careerintel.entity.Resume;
import com.careerintel.entity.User;
import com.careerintel.exception.BadRequestException;
import com.careerintel.exception.ResourceNotFoundException;
import com.careerintel.repository.JobApplicationRepository;
import com.careerintel.repository.JobDescriptionRepository;
import com.careerintel.repository.ReadinessAssessmentRepository;
import com.careerintel.repository.ResumeRepository;
import com.careerintel.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class JobApplicationService {

    private final JobApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final JobDescriptionRepository jobDescriptionRepository;
    private final ResumeRepository resumeRepository;
    private final ReadinessAssessmentRepository readinessRepository;

    public JobApplicationService(
            JobApplicationRepository applicationRepository,
            UserRepository userRepository,
            JobDescriptionRepository jobDescriptionRepository,
            ResumeRepository resumeRepository,
            ReadinessAssessmentRepository readinessRepository
    ) {
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
        this.jobDescriptionRepository = jobDescriptionRepository;
        this.resumeRepository = resumeRepository;
        this.readinessRepository = readinessRepository;
    }

    @Transactional
    public JobApplicationDto createApplication(Long userId, JobApplicationRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        JobDescription jd = resolveOptionalJobDescription(userId, request.jobDescriptionId());
        Resume resume = resolveOptionalResume(userId, request.resumeId());
        ReadinessAssessment readiness = resolveOptionalReadiness(
                userId,
                request.readinessAssessmentId(),
                jd != null ? jd.getId() : null
        );

        String companyName = resolveRequiredField(request.companyName(), jd != null ? jd.getCompanyName() : null, "Company name");
        String roleTitle = resolveRequiredField(request.roleTitle(), jd != null ? jd.getRoleTitle() : null, "Role title");
        String location = firstNonBlank(request.location(), jd != null ? jd.getLocation() : null);
        String jobUrl = firstNonBlank(request.jobUrl(), jd != null ? jd.getSourceUrl() : null);

        ApplicationStatus status = request.status() != null ? request.status() : ApplicationStatus.SAVED;
        LocalDate appliedDate = resolveAppliedDate(status, request.appliedDate(), null);

        JobApplication application = JobApplication.builder()
                .user(user)
                .jobDescription(jd)
                .resume(resume)
                .readinessAssessment(readiness)
                .companyName(companyName)
                .roleTitle(roleTitle)
                .location(location)
                .jobUrl(jobUrl)
                .status(status)
                .appliedDate(appliedDate)
                .nextFollowUpDate(request.nextFollowUpDate())
                .salaryExpectation(trimOrNull(request.salaryExpectation()))
                .notes(trimOrNull(request.notes()))
                .build();

        return toDto(applicationRepository.save(application));
    }

    @Transactional(readOnly = true)
    public List<JobApplicationDto> listApplications(Long userId, ApplicationStatus status) {
        List<JobApplication> records = status != null
                ? applicationRepository.findAllByUserIdAndStatusOrderByUpdatedAtDesc(userId, status)
                : applicationRepository.findAllByUserIdOrderByUpdatedAtDesc(userId);
        return records.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public JobApplicationDto getApplication(Long userId, Long applicationId) {
        JobApplication application = getOwnedApplication(userId, applicationId);
        return toDto(application);
    }

    @Transactional
    public JobApplicationDto updateApplication(Long userId, Long applicationId, JobApplicationRequest request) {
        JobApplication application = getOwnedApplication(userId, applicationId);

        JobDescription jd = request.jobDescriptionId() != null
                ? resolveOptionalJobDescription(userId, request.jobDescriptionId())
                : application.getJobDescription();

        Resume resume = request.resumeId() != null
                ? resolveOptionalResume(userId, request.resumeId())
                : application.getResume();

        ReadinessAssessment readiness = request.readinessAssessmentId() != null
                ? resolveOptionalReadiness(userId, request.readinessAssessmentId(), jd != null ? jd.getId() : null)
                : application.getReadinessAssessment();

        String companyName = resolveRequiredField(
                request.companyName(),
                jd != null ? jd.getCompanyName() : application.getCompanyName(),
                "Company name"
        );
        String roleTitle = resolveRequiredField(
                request.roleTitle(),
                jd != null ? jd.getRoleTitle() : application.getRoleTitle(),
                "Role title"
        );

        ApplicationStatus nextStatus = request.status() != null ? request.status() : application.getStatus();
        LocalDate appliedDate = resolveAppliedDate(nextStatus, request.appliedDate(), application.getAppliedDate());

        application.setJobDescription(jd);
        application.setResume(resume);
        application.setReadinessAssessment(readiness);
        application.setCompanyName(companyName);
        application.setRoleTitle(roleTitle);
        application.setLocation(firstNonBlank(request.location(), application.getLocation()));
        application.setJobUrl(firstNonBlank(request.jobUrl(), application.getJobUrl()));
        application.setStatus(nextStatus);
        application.setAppliedDate(appliedDate);
        application.setNextFollowUpDate(request.nextFollowUpDate());
        application.setSalaryExpectation(trimOrNull(request.salaryExpectation()));
        application.setNotes(trimOrNull(request.notes()));

        return toDto(applicationRepository.save(application));
    }

    @Transactional
    public JobApplicationDto updateStatus(Long userId, Long applicationId, ApplicationStatusUpdateRequest request) {
        JobApplication application = getOwnedApplication(userId, applicationId);
        application.setStatus(request.status());
        application.setAppliedDate(resolveAppliedDate(request.status(), null, application.getAppliedDate()));

        if (request.nextFollowUpDate() != null) {
            application.setNextFollowUpDate(request.nextFollowUpDate());
        }
        if (request.notes() != null) {
            application.setNotes(trimOrNull(request.notes()));
        }

        return toDto(applicationRepository.save(application));
    }

    @Transactional
    public void deleteApplication(Long userId, Long applicationId) {
        JobApplication application = getOwnedApplication(userId, applicationId);
        applicationRepository.delete(application);
    }

    private JobApplication getOwnedApplication(Long userId, Long applicationId) {
        return applicationRepository.findByIdAndUserId(applicationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found"));
    }

    private JobDescription resolveOptionalJobDescription(Long userId, Long jobDescriptionId) {
        if (jobDescriptionId == null) {
            return null;
        }
        return jobDescriptionRepository.findByIdAndUserId(jobDescriptionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Job description not found"));
    }

    private Resume resolveOptionalResume(Long userId, Long resumeId) {
        if (resumeId != null) {
            return resumeRepository.findByIdAndUserId(resumeId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Resume version not found"));
        }
        return resumeRepository.findByUserIdAndPrimaryResumeTrue(userId).orElse(null);
    }

    private ReadinessAssessment resolveOptionalReadiness(Long userId, Long assessmentId, Long jobDescriptionId) {
        if (assessmentId != null) {
            return readinessRepository.findByIdAndUserId(assessmentId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Readiness assessment not found"));
        }
        if (jobDescriptionId != null) {
            return readinessRepository
                    .findAllByUserIdAndJobDescriptionIdOrderByCreatedAtDesc(userId, jobDescriptionId)
                    .stream()
                    .findFirst()
                    .orElse(null);
        }
        return null;
    }

    private String resolveRequiredField(String provided, String fallback, String label) {
        String resolved = firstNonBlank(provided, fallback);
        if (resolved == null) {
            throw new BadRequestException(label + " is required when no jobDescriptionId is linked");
        }
        return resolved;
    }

    private LocalDate resolveAppliedDate(ApplicationStatus status, LocalDate requestedDate, LocalDate existingDate) {
        if (requestedDate != null) {
            return requestedDate;
        }
        if (existingDate != null) {
            return existingDate;
        }
        if (status != ApplicationStatus.SAVED) {
            return LocalDate.now();
        }
        return null;
    }

    private String firstNonBlank(String primary, String secondary) {
        String trimmedPrimary = trimOrNull(primary);
        if (trimmedPrimary != null) {
            return trimmedPrimary;
        }
        return trimOrNull(secondary);
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private JobApplicationDto toDto(JobApplication application) {
        return new JobApplicationDto(
                application.getId(),
                application.getJobDescription() != null ? application.getJobDescription().getId() : null,
                application.getResume() != null ? application.getResume().getId() : null,
                application.getResume() != null ? application.getResume().getTitle() : null,
                application.getResume() != null ? application.getResume().getVersionNumber() : null,
                application.getReadinessAssessment() != null ? application.getReadinessAssessment().getId() : null,
                application.getReadinessAssessment() != null ? application.getReadinessAssessment().getOverallReadinessScore() : null,
                application.getReadinessAssessment() != null ? application.getReadinessAssessment().getReadinessTier() : null,
                application.getCompanyName(),
                application.getRoleTitle(),
                application.getLocation(),
                application.getJobUrl(),
                application.getStatus(),
                application.getAppliedDate(),
                application.getNextFollowUpDate(),
                application.getSalaryExpectation(),
                application.getNotes(),
                application.getCreatedAt(),
                application.getUpdatedAt()
        );
    }
}
