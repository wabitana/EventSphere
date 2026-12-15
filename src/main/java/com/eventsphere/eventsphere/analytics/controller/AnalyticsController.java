package com.eventsphere.eventsphere.analytics.controller;

import com.eventsphere.eventsphere.analytics.dto.AdminAnalyticsResponse;
import com.eventsphere.eventsphere.analytics.dto.OrganizerAnalyticsResponse;
import com.eventsphere.eventsphere.analytics.service.AnalyticsService;
import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Analytics", description = "Organizer and Super Admin SQL-backed analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/organizer")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Get sales, fee, refund, and attendance analytics for the authenticated organizer")
    public ResponseEntity<ApiResponse<OrganizerAnalyticsResponse>> organizerAnalytics() {
        return ResponseEntity.ok(ApiResponse.ok(
                analyticsService.getOrganizerAnalytics(SecurityUtils.currentUserId())
        ));
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Get platform-wide analytics for Super Admin")
    public ResponseEntity<ApiResponse<AdminAnalyticsResponse>> adminAnalytics() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getAdminAnalytics()));
    }
}
