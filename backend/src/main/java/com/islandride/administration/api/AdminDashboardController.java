package com.islandride.administration.api;

import com.islandride.administration.dto.AdminDashboardDtos.PlatformOverviewDto;
import com.islandride.administration.service.AdminDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/dashboard")
@Tag(name = "Admin Platform Metrics", description = "Real-time aggregated platform overview and operational KPIs")
public class AdminDashboardController {

    private final AdminDashboardService dashboardService;

    public AdminDashboardController(AdminDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN', 'FINANCE_ADMIN', 'SUPPORT_AGENT')")
    @Operation(summary = "Get aggregated real-time platform metrics, trends, and distribution KPIs")
    public ResponseEntity<PlatformOverviewDto> getPlatformMetrics() {
        return ResponseEntity.ok(dashboardService.getPlatformOverview());
    }
}

