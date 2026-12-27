package com.careerintel.controller;

import com.careerintel.dto.ApiResponse;
import com.careerintel.dto.interview.InterviewQuestionDto;
import com.careerintel.dto.interview.InterviewSessionDetailDto;
import com.careerintel.dto.interview.InterviewSessionSummaryDto;
import com.careerintel.dto.interview.StartInterviewRequest;
import com.careerintel.dto.interview.SubmitAnswerRequest;
import com.careerintel.security.UserPrincipal;
import com.careerintel.service.InterviewService;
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
@RequestMapping("/api/v1/interviews")
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @PostMapping("/start")
    public ResponseEntity<ApiResponse> startSession(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody StartInterviewRequest request
    ) {
        InterviewSessionDetailDto session = interviewService.startSession(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Mock interview session started", session));
    }

    @GetMapping
    public ResponseEntity<ApiResponse> listSessions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "jobDescriptionId", required = false) Long jobDescriptionId
    ) {
        List<InterviewSessionSummaryDto> sessions = interviewService.listSessions(
                principal.getId(),
                jobDescriptionId
        );
        return ResponseEntity.ok(ApiResponse.ok("Interview sessions retrieved", sessions));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse> getSessionDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        InterviewSessionDetailDto session = interviewService.getSessionDetail(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Interview session retrieved", session));
    }

    @PostMapping("/{id}/answer")
    public ResponseEntity<ApiResponse> submitAnswer(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody SubmitAnswerRequest request
    ) {
        InterviewQuestionDto evaluated = interviewService.submitAnswer(principal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("Answer evaluated successfully", evaluated));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse> completeSession(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        InterviewSessionDetailDto completed = interviewService.completeSession(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Mock interview session completed", completed));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteSession(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        interviewService.deleteSession(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Interview session deleted"));
    }
}
