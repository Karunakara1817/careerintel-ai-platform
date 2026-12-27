package com.careerintel.controller;

import com.careerintel.dto.ApiResponse;
import com.careerintel.dto.analysis.ResumeAnalysisDto;
import com.careerintel.dto.analysis.RunAnalysisRequest;
import com.careerintel.security.UserPrincipal;
import com.careerintel.service.ResumeAnalysisService;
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
@RequestMapping("/api/v1/analyses")
public class ResumeAnalysisController {

    private final ResumeAnalysisService resumeAnalysisService;

    public ResumeAnalysisController(ResumeAnalysisService resumeAnalysisService) {
        this.resumeAnalysisService = resumeAnalysisService;
    }

    @PostMapping("/run")
    public ResponseEntity<ApiResponse> runAnalysis(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RunAnalysisRequest request
    ) {
        ResumeAnalysisDto analysis = resumeAnalysisService.runAnalysis(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Resume analysis completed", analysis));
    }

    @GetMapping
    public ResponseEntity<ApiResponse> listAnalyses(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "jobDescriptionId", required = false) Long jobDescriptionId,
            @RequestParam(value = "resumeId", required = false) Long resumeId
    ) {
        List<ResumeAnalysisDto> analyses = resumeAnalysisService.listAnalyses(
                principal.getId(),
                jobDescriptionId,
                resumeId
        );
        return ResponseEntity.ok(ApiResponse.ok("Resume analyses retrieved", analyses));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse> getAnalysis(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        ResumeAnalysisDto analysis = resumeAnalysisService.getAnalysis(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Resume analysis retrieved", analysis));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteAnalysis(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        resumeAnalysisService.deleteAnalysis(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Resume analysis deleted"));
    }
}
