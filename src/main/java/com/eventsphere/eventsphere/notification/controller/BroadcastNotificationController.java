package com.eventsphere.eventsphere.notification.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.notification.dto.BroadcastResponse;
import com.eventsphere.eventsphere.notification.dto.SendBroadcastRequest;
import com.eventsphere.eventsphere.notification.service.BroadcastNotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Broadcast Notifications", description = "Admin and Organizer individual & batch email/notification dispatch")
public class BroadcastNotificationController {

    private final BroadcastNotificationService broadcastService;

    public BroadcastNotificationController(BroadcastNotificationService broadcastService) {
        this.broadcastService = broadcastService;
    }

    @PostMapping("/admin/notifications/send")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Send individual, selected-batch, or role-wide notifications & emails as Super Admin")
    public ResponseEntity<ApiResponse<BroadcastResponse>> adminSend(@Valid @RequestBody SendBroadcastRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Notifications & emails dispatched",
                broadcastService.sendAsAdmin(SecurityUtils.currentUserId(), request)
        ));
    }

    @GetMapping("/admin/notifications/history")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "View platform-wide email/notification broadcast history")
    public ResponseEntity<ApiResponse<PagedResponse<BroadcastResponse>>> adminHistory(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(broadcastService.listAdminHistory(pageable)));
    }

    @PostMapping("/organizer/notifications/send")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Send individual or batch event attendee/waitlist/staff notifications & emails")
    public ResponseEntity<ApiResponse<BroadcastResponse>> organizerSend(@Valid @RequestBody SendBroadcastRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Event notifications & emails dispatched",
                broadcastService.sendAsOrganizer(SecurityUtils.currentUserId(), request)
        ));
    }

    @GetMapping("/organizer/notifications/history")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "View organizer's sent email/notification broadcast history")
    public ResponseEntity<ApiResponse<PagedResponse<BroadcastResponse>>> organizerHistory(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                broadcastService.listOrganizerHistory(SecurityUtils.currentUserId(), pageable)
        ));
    }
}
