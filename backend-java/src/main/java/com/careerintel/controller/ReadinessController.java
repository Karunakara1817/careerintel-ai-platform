package com.careerintel.controller;

import com.careerintel.dto.ApiResponse;
import com.careerintel.dto.readiness.GenerateReadinessRequest;
import com.careerintel.dto.readiness.ReadinessAssessmentDto;
import com.careerintel.security.UserPrincipal;
import com.careerintel.service.ReadinessAssessmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/readiness")
public class ReadinessController {

    private final ReadinessAssessmentService readinessService;

    public ReadinessController(ReadinessAssessmentService readinessService) {
        this.readinessService = readinessService;
    }

    @PostMapping("/assess")
    public ResponseEntity<ApiResponse> generateAssessment(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody GenerateReadinessRequest request
    ) {
        ReadinessAssessmentDto assessment = readinessService.generateAssessment(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Readiness assessment generated", assessment));
    }

    @GetMapping
    public ResponseEntity<ApiResponse> listAssessments(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "jobDescriptionId", required = false) Long jobDescriptionId
    ) {
        List<ReadinessAssessmentDto> assessments = readinessService.listAssessments(
                principal.getId(),
                jobDescriptionId
        );
        return ResponseEntity.ok(ApiResponse.ok("Readiness assessments retrieved", assessments));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse> getAssessment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        ReadinessAssessmentDto assessment = readinessService.getAssessment(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Readiness assessment retrieved", assessment));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteAssessment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        readinessService.deleteAssessment(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Readiness assessment deleted"));
    }
}
