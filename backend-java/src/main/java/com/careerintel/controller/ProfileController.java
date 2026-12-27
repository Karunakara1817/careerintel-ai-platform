package com.careerintel.controller;

import com.careerintel.dto.ApiResponse;
import com.careerintel.dto.auth.UserSummaryDto;
import com.careerintel.dto.profile.AiConsentRequest;
import com.careerintel.dto.profile.EducationDto;
import com.careerintel.dto.profile.EducationRequest;
import com.careerintel.dto.profile.ExperienceDto;
import com.careerintel.dto.profile.ExperienceRequest;
import com.careerintel.dto.profile.FullProfileResponse;
import com.careerintel.dto.profile.ProfileResponse;
import com.careerintel.dto.profile.ProfileUpdateRequest;
import com.careerintel.dto.profile.ProjectDto;
import com.careerintel.dto.profile.ProjectRequest;
import com.careerintel.dto.profile.UserSkillDto;
import com.careerintel.dto.profile.UserSkillRequest;
import com.careerintel.security.UserPrincipal;
import com.careerintel.service.ProfileService;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse> getFullProfile(@AuthenticationPrincipal UserPrincipal principal) {
        FullProfileResponse response = profileService.getFullProfile(principal.getId());
        return ResponseEntity.ok(ApiResponse.ok("Profile retrieved", response));
    }

    @PutMapping
    public ResponseEntity<ApiResponse> upsertProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ProfileUpdateRequest request
    ) {
        ProfileResponse response = profileService.upsertProfile(principal.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Profile saved", response));
    }

    @PatchMapping("/ai-consent")
    public ResponseEntity<ApiResponse> updateAiConsent(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AiConsentRequest request
    ) {
        UserSummaryDto user = profileService.updateAiConsent(principal.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok("AI consent updated", user));
    }

    @PostMapping("/education")
    public ResponseEntity<ApiResponse> addEducation(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody EducationRequest request
    ) {
        EducationDto response = profileService.addEducation(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Education added", response));
    }

    @PutMapping("/education/{id}")
    public ResponseEntity<ApiResponse> updateEducation(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody EducationRequest request
    ) {
        EducationDto response = profileService.updateEducation(principal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("Education updated", response));
    }

    @DeleteMapping("/education/{id}")
    public ResponseEntity<ApiResponse> deleteEducation(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        profileService.deleteEducation(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Education deleted"));
    }

    @PostMapping("/skills")
    public ResponseEntity<ApiResponse> addOrUpdateSkill(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UserSkillRequest request
    ) {
        UserSkillDto response = profileService.addOrUpdateSkill(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Skill saved", response));
    }

    @DeleteMapping("/skills/{id}")
    public ResponseEntity<ApiResponse> deleteSkill(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        profileService.deleteSkill(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Skill removed"));
    }

    @PostMapping("/projects")
    public ResponseEntity<ApiResponse> addProject(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ProjectRequest request
    ) {
        ProjectDto response = profileService.addProject(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Project added", response));
    }

    @PutMapping("/projects/{id}")
    public ResponseEntity<ApiResponse> updateProject(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody ProjectRequest request
    ) {
        ProjectDto response = profileService.updateProject(principal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("Project updated", response));
    }

    @DeleteMapping("/projects/{id}")
    public ResponseEntity<ApiResponse> deleteProject(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        profileService.deleteProject(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Project deleted"));
    }

    @PostMapping("/experiences")
    public ResponseEntity<ApiResponse> addExperience(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ExperienceRequest request
    ) {
        ExperienceDto response = profileService.addExperience(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Experience added", response));
    }

    @PutMapping("/experiences/{id}")
    public ResponseEntity<ApiResponse> updateExperience(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody ExperienceRequest request
    ) {
        ExperienceDto response = profileService.updateExperience(principal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("Experience updated", response));
    }

    @DeleteMapping("/experiences/{id}")
    public ResponseEntity<ApiResponse> deleteExperience(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        profileService.deleteExperience(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Experience deleted"));
    }
}
