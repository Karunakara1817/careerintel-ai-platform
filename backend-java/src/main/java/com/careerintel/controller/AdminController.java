package com.careerintel.controller;

import com.careerintel.dto.ApiResponse;
import com.careerintel.dto.admin.AdminSkillDto;
import com.careerintel.dto.admin.AdminSkillRequest;
import com.careerintel.dto.admin.AdminUserDto;
import com.careerintel.dto.admin.PlatformMetricsDto;
import com.careerintel.dto.admin.UpdateUserRoleRequest;
import com.careerintel.dto.admin.UpdateUserStatusRequest;
import com.careerintel.security.UserPrincipal;
import com.careerintel.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse> getPlatformMetrics() {
        PlatformMetricsDto metrics = adminService.getPlatformMetrics();
        return ResponseEntity.ok(ApiResponse.ok("Platform metrics retrieved", metrics));
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponse> listUsers() {
        List<AdminUserDto> users = adminService.listUsers();
        return ResponseEntity.ok(ApiResponse.ok("Users retrieved", users));
    }

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<ApiResponse> updateUserStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request
    ) {
        AdminUserDto updated = adminService.updateUserStatus(principal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("User status updated", updated));
    }

    @PatchMapping("/users/{id}/role")
    public ResponseEntity<ApiResponse> updateUserRole(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRoleRequest request
    ) {
        AdminUserDto updated = adminService.updateUserRole(principal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("User role updated", updated));
    }

    @GetMapping("/skills")
    public ResponseEntity<ApiResponse> listCatalogSkills() {
        List<AdminSkillDto> skills = adminService.listCatalogSkills();
        return ResponseEntity.ok(ApiResponse.ok("Catalog skills retrieved", skills));
    }

    @PostMapping("/skills")
    public ResponseEntity<ApiResponse> createCatalogSkill(@Valid @RequestBody AdminSkillRequest request) {
        AdminSkillDto created = adminService.createCatalogSkill(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Catalog skill created", created));
    }

    @PutMapping("/skills/{id}")
    public ResponseEntity<ApiResponse> updateCatalogSkill(
            @PathVariable Long id,
            @Valid @RequestBody AdminSkillRequest request
    ) {
        AdminSkillDto updated = adminService.updateCatalogSkill(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Catalog skill updated", updated));
    }

    @DeleteMapping("/skills/{id}")
    public ResponseEntity<ApiResponse> deleteCatalogSkill(@PathVariable Long id) {
        adminService.deleteCatalogSkill(id);
        return ResponseEntity.ok(ApiResponse.ok("Catalog skill deleted"));
    }
}
