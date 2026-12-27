package com.careerintel.controller;

import com.careerintel.dto.ApiResponse;
import com.careerintel.dto.dashboard.DashboardSummaryDto;
import com.careerintel.security.UserPrincipal;
import com.careerintel.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse> getDashboardSummary(@AuthenticationPrincipal UserPrincipal principal) {
        DashboardSummaryDto summary = dashboardService.getSummary(principal.getId());
        return ResponseEntity.ok(ApiResponse.ok("Dashboard summary retrieved", summary));
    }
}
