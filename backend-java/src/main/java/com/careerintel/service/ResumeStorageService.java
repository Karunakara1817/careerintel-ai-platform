package com.careerintel.service;

import com.careerintel.exception.BadRequestException;
import com.careerintel.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

@Service
public class ResumeStorageService {

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024L * 1024L;

    private final Path rootStorageDir;

    public ResumeStorageService(@Value("${app.storage.resume-dir}") String resumeDir) {
        this.rootStorageDir = Paths.get(resumeDir).toAbsolutePath().normalize();
    }

    public ValidatedUpload validatePdfUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Resume PDF file is required");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BadRequestException("Resume file size cannot exceed 5MB");
        }

        String rawFileName = file.getOriginalFilename();
        String sanitizedOriginalName = sanitizeFileName(rawFileName);
        if (!sanitizedOriginalName.toLowerCase().endsWith(".pdf")) {
            throw new BadRequestException("Only PDF resume files are supported");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Unable to read uploaded resume file");
        }

        if (!hasPdfSignature(bytes)) {
            throw new BadRequestException("Uploaded file is not a valid PDF document");
        }

        String contentType = file.getContentType();
        if (contentType == null || contentType.isBlank()) {
            contentType = "application/pdf";
        }

        return new ValidatedUpload(sanitizedOriginalName, bytes, file.getSize(), contentType);
    }

    public StoredFileLocation savePdfBytes(Long userId, byte[] bytes) {
        String storedFileName = UUID.randomUUID() + ".pdf";
        Path userDir = rootStorageDir.resolve("user-" + userId).normalize();
        Path targetPath = userDir.resolve(storedFileName).normalize();

        if (!targetPath.startsWith(rootStorageDir)) {
            throw new BadRequestException("Invalid storage path");
        }

        try {
            Files.createDirectories(userDir);
            Files.write(targetPath, bytes, StandardOpenOption.CREATE_NEW);
            return new StoredFileLocation(storedFileName, targetPath.toString());
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store resume file on disk", ex);
        }
    }

    public byte[] loadPdfBytes(String filePath) {
        Path path = Paths.get(filePath).toAbsolutePath().normalize();
        if (!path.startsWith(rootStorageDir) || !Files.exists(path)) {
            throw new ResourceNotFoundException("Stored resume file not found");
        }
        try {
            return Files.readAllBytes(path);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read stored resume file", ex);
        }
    }

    public void deleteIfExists(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            return;
        }
        Path path = Paths.get(filePath).toAbsolutePath().normalize();
        if (!path.startsWith(rootStorageDir)) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    private boolean hasPdfSignature(byte[] bytes) {
        return bytes != null
                && bytes.length >= 4
                && bytes[0] == '%'
                && bytes[1] == 'P'
                && bytes[2] == 'D'
                && bytes[3] == 'F';
    }

    private String sanitizeFileName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "resume.pdf";
        }
        String fileNameOnly = Paths.get(rawName).getFileName().toString();
        String cleaned = fileNameOnly.replaceAll("[^a-zA-Z0-9._-]", "_");
        return cleaned.isBlank() ? "resume.pdf" : cleaned;
    }

    public record ValidatedUpload(
            String originalFileName,
            byte[] bytes,
            long fileSizeBytes,
            String contentType
    ) {}

    public record StoredFileLocation(
            String storedFileName,
            String filePath
    ) {}
}
