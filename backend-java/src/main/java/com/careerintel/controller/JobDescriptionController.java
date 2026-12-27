package com.careerintel.controller;

import com.careerintel.dto.ApiResponse;
import com.careerintel.dto.job.JobDescriptionDto;
import com.careerintel.dto.job.JobDescriptionRequest;
import com.careerintel.security.UserPrincipal;
import com.careerintel.service.JobDescriptionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/jobs")
public class JobDescriptionController {

    private final JobDescriptionService jobDescriptionService;

    public JobDescriptionController(JobDescriptionService jobDescriptionService) {
        this.jobDescriptionService = jobDescriptionService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse> createJobDescription(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody JobDescriptionRequest request
    ) {
        JobDescriptionDto created = jobDescriptionService.createJobDescription(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Job description created", created));
    }

    @GetMapping
    public ResponseEntity<ApiResponse> listJobDescriptions(@AuthenticationPrincipal UserPrincipal principal) {
        List<JobDescriptionDto> jobs = jobDescriptionService.listJobDescriptions(principal.getId());
        return ResponseEntity.ok(ApiResponse.ok("Job descriptions retrieved", jobs));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse> getJobDescription(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        JobDescriptionDto job = jobDescriptionService.getJobDescription(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Job description retrieved", job));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse> updateJobDescription(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody JobDescriptionRequest request
    ) {
        JobDescriptionDto updated = jobDescriptionService.updateJobDescription(principal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("Job description updated", updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteJobDescription(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        jobDescriptionService.deleteJobDescription(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Job description deleted"));
    }
}
