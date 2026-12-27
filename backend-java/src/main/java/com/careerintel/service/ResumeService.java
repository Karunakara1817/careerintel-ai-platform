package com.careerintel.service;

import com.careerintel.dto.resume.ResumeDetailDto;
import com.careerintel.dto.resume.ResumeParsedData;
import com.careerintel.dto.resume.ResumeSummaryDto;
import com.careerintel.dto.resume.ResumeUpdateRequest;
import com.careerintel.entity.Resume;
import com.careerintel.entity.User;
import com.careerintel.exception.ResourceNotFoundException;
import com.careerintel.repository.ResumeRepository;
import com.careerintel.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Service
public class ResumeService {

    private static final String FEEDBACK_DELIMITER = " || ";

    private final ResumeRepository resumeRepository;
    private final UserRepository userRepository;
    private final ResumeStorageService resumeStorageService;
    private final ResumeParserService resumeParserService;

    public ResumeService(
            ResumeRepository resumeRepository,
            UserRepository userRepository,
            ResumeStorageService resumeStorageService,
            ResumeParserService resumeParserService
    ) {
        this.resumeRepository = resumeRepository;
        this.userRepository = userRepository;
        this.resumeStorageService = resumeStorageService;
        this.resumeParserService = resumeParserService;
    }

    @Transactional
    public ResumeDetailDto uploadResume(
            Long userId,
            MultipartFile file,
            String title,
            String targetRole,
            Boolean makePrimary
    ) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        ResumeStorageService.ValidatedUpload validated = resumeStorageService.validatePdfUpload(file);
        ResumeParsedData parsed = resumeParserService.parsePdf(validated.bytes());
        ResumeStorageService.StoredFileLocation stored = resumeStorageService.savePdfBytes(userId, validated.bytes());

        try {
            int nextVersion = resumeRepository.findTopByUserIdOrderByVersionNumberDesc(userId)
                    .map(latest -> latest.getVersionNumber() + 1)
                    .orElse(1);

            boolean hasExistingResumes = resumeRepository.countByUserId(userId) > 0;
            boolean shouldBePrimary = !hasExistingResumes || Boolean.TRUE.equals(makePrimary);

            if (shouldBePrimary && hasExistingResumes) {
                resumeRepository.clearPrimaryForUser(userId);
            }

            String resolvedTitle = resolveTitle(title, validated.originalFileName(), nextVersion);

            Resume resume = Resume.builder()
                    .user(user)
                    .title(resolvedTitle)
                    .targetRole(trimOrNull(targetRole))
                    .versionNumber(nextVersion)
                    .originalFileName(validated.originalFileName())
                    .storedFileName(stored.storedFileName())
                    .filePath(stored.filePath())
                    .fileSizeBytes(validated.fileSizeBytes())
                    .contentType(validated.contentType())
                    .pageCount(parsed.pageCount())
                    .wordCount(parsed.wordCount())
                    .rawText(parsed.rawText())
                    .extractedSkills(joinComma(parsed.extractedSkills()))
                    .detectedSections(joinComma(parsed.detectedSections()))
                    .detectedEmail(parsed.detectedEmail())
                    .detectedPhone(parsed.detectedPhone())
                    .detectedGithubUrl(parsed.detectedGithubUrl())
                    .detectedLinkedinUrl(parsed.detectedLinkedinUrl())
                    .qualityScore(parsed.qualityScore())
                    .qualityFeedback(String.join(FEEDBACK_DELIMITER, parsed.qualityFeedback()))
                    .primaryResume(shouldBePrimary)
                    .build();

            Resume saved = resumeRepository.save(resume);
            return toDetailDto(saved);
        } catch (RuntimeException ex) {
            resumeStorageService.deleteIfExists(stored.filePath());
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public List<ResumeSummaryDto> listResumes(Long userId) {
        return resumeRepository.findAllByUserIdOrderByVersionNumberDesc(userId)
                .stream()
                .map(this::toSummaryDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public ResumeDetailDto getResumeDetail(Long userId, Long resumeId) {
        Resume resume = getOwnedResume(userId, resumeId);
        return toDetailDto(resume);
    }

    @Transactional
    public ResumeDetailDto updateResumeMetadata(Long userId, Long resumeId, ResumeUpdateRequest request) {
        Resume resume = getOwnedResume(userId, resumeId);
        resume.setTitle(request.title().trim());
        resume.setTargetRole(trimOrNull(request.targetRole()));
        return toDetailDto(resumeRepository.save(resume));
    }

    @Transactional
    public ResumeDetailDto setPrimaryResume(Long userId, Long resumeId) {
        Resume resume = getOwnedResume(userId, resumeId);
        resumeRepository.clearPrimaryForUser(userId);
        resume.setPrimaryResume(true);
        return toDetailDto(resumeRepository.save(resume));
    }

    @Transactional(readOnly = true)
    public DownloadedResume downloadResume(Long userId, Long resumeId) {
        Resume resume = getOwnedResume(userId, resumeId);
        byte[] content = resumeStorageService.loadPdfBytes(resume.getFilePath());
        return new DownloadedResume(resume.getOriginalFileName(), resume.getContentType(), content);
    }

    @Transactional
    public void deleteResume(Long userId, Long resumeId) {
        Resume resume = getOwnedResume(userId, resumeId);
        boolean wasPrimary = resume.isPrimaryResume();
        String storedPath = resume.getFilePath();

        resumeRepository.delete(resume);
        resumeRepository.flush();
        resumeStorageService.deleteIfExists(storedPath);

        if (wasPrimary) {
            Optional<Resume> latestRemaining = resumeRepository.findTopByUserIdOrderByVersionNumberDesc(userId);
            latestRemaining.ifPresent(nextPrimary -> {
                nextPrimary.setPrimaryResume(true);
                resumeRepository.save(nextPrimary);
            });
        }
    }

    private Resume getOwnedResume(Long userId, Long resumeId) {
        return resumeRepository.findByIdAndUserId(resumeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version not found"));
    }

    private String resolveTitle(String title, String originalFileName, int versionNumber) {
        String trimmed = trimOrNull(title);
        if (trimmed != null) {
            return trimmed;
        }
        String withoutExtension = originalFileName.replaceFirst("(?i)\\.pdf$", "");
        return withoutExtension + " (v" + versionNumber + ")";
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String joinComma(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        return String.join(", ", values);
    }

    private List<String> splitComma(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    private List<String> splitFeedback(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split("\\|\\|"))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    private ResumeSummaryDto toSummaryDto(Resume resume) {
        return new ResumeSummaryDto(
                resume.getId(),
                resume.getTitle(),
                resume.getTargetRole(),
                resume.getVersionNumber(),
                resume.getOriginalFileName(),
                resume.getFileSizeBytes(),
                resume.getPageCount(),
                resume.getWordCount(),
                splitComma(resume.getExtractedSkills()),
                splitComma(resume.getDetectedSections()),
                resume.getQualityScore(),
                resume.isPrimaryResume(),
                resume.getCreatedAt(),
                resume.getUpdatedAt()
        );
    }

    private ResumeDetailDto toDetailDto(Resume resume) {
        return new ResumeDetailDto(
                resume.getId(),
                resume.getTitle(),
                resume.getTargetRole(),
                resume.getVersionNumber(),
                resume.getOriginalFileName(),
                resume.getFileSizeBytes(),
                resume.getPageCount(),
                resume.getWordCount(),
                resume.getRawText(),
                splitComma(resume.getExtractedSkills()),
                splitComma(resume.getDetectedSections()),
                resume.getDetectedEmail(),
                resume.getDetectedPhone(),
                resume.getDetectedGithubUrl(),
                resume.getDetectedLinkedinUrl(),
                resume.getQualityScore(),
                splitFeedback(resume.getQualityFeedback()),
                resume.isPrimaryResume(),
                resume.getCreatedAt(),
                resume.getUpdatedAt()
        );
    }

    public record DownloadedResume(
            String fileName,
            String contentType,
            byte[] content
    ) {}
}
