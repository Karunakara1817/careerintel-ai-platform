package com.careerintel.controller;

import com.careerintel.dto.ApiResponse;
import com.careerintel.dto.resume.ResumeDetailDto;
import com.careerintel.dto.resume.ResumeSummaryDto;
import com.careerintel.dto.resume.ResumeUpdateRequest;
import com.careerintel.security.UserPrincipal;
import com.careerintel.service.ResumeService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/resumes")
public class ResumeController {

    private final ResumeService resumeService;

    public ResumeController(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse> uploadResume(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "targetRole", required = false) String targetRole,
            @RequestParam(value = "makePrimary", required = false) Boolean makePrimary
    ) {
        ResumeDetailDto response = resumeService.uploadResume(
                principal.getId(),
                file,
                title,
                targetRole,
                makePrimary
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Resume uploaded and parsed successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse> listResumes(@AuthenticationPrincipal UserPrincipal principal) {
        List<ResumeSummaryDto> resumes = resumeService.listResumes(principal.getId());
        return ResponseEntity.ok(ApiResponse.ok("Resumes retrieved", resumes));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse> getResumeDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        ResumeDetailDto resume = resumeService.getResumeDetail(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Resume detail retrieved", resume));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse> updateResume(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody ResumeUpdateRequest request
    ) {
        ResumeDetailDto updated = resumeService.updateResumeMetadata(principal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("Resume updated", updated));
    }

    @PatchMapping("/{id}/primary")
    public ResponseEntity<ApiResponse> setPrimaryResume(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        ResumeDetailDto updated = resumeService.setPrimaryResume(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Primary resume updated", updated));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> downloadResume(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        ResumeService.DownloadedResume downloaded = resumeService.downloadResume(principal.getId(), id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(
                ContentDisposition.attachment()
                        .filename(downloaded.fileName(), StandardCharsets.UTF_8)
                        .build()
        );
        return new ResponseEntity<>(downloaded.content(), headers, HttpStatus.OK);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteResume(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        resumeService.deleteResume(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Resume deleted"));
    }
}
