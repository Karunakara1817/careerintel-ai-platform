package com.careerintel.controller;

import com.careerintel.dto.ApiResponse;
import com.careerintel.dto.application.ApplicationStatusUpdateRequest;
import com.careerintel.dto.application.JobApplicationDto;
import com.careerintel.dto.application.JobApplicationRequest;
import com.careerintel.entity.ApplicationStatus;
import com.careerintel.security.UserPrincipal;
import com.careerintel.service.JobApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1/applications")
public class JobApplicationController {

    private final JobApplicationService jobApplicationService;

    public JobApplicationController(JobApplicationService jobApplicationService) {
        this.jobApplicationService = jobApplicationService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse> createApplication(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody JobApplicationRequest request
    ) {
        JobApplicationDto created = jobApplicationService.createApplication(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Job application created", created));
    }

    @GetMapping
    public ResponseEntity<ApiResponse> listApplications(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "status", required = false) ApplicationStatus status
    ) {
        List<JobApplicationDto> applications = jobApplicationService.listApplications(principal.getId(), status);
        return ResponseEntity.ok(ApiResponse.ok("Job applications retrieved", applications));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse> getApplication(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        JobApplicationDto application = jobApplicationService.getApplication(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Job application retrieved", application));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse> updateApplication(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody JobApplicationRequest request
    ) {
        JobApplicationDto updated = jobApplicationService.updateApplication(principal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("Job application updated", updated));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse> updateStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody ApplicationStatusUpdateRequest request
    ) {
        JobApplicationDto updated = jobApplicationService.updateStatus(principal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("Application status updated", updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteApplication(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        jobApplicationService.deleteApplication(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Job application deleted"));
    }
}
