package com.eventsphere.eventsphere.notification.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.notification.dto.NotificationResponse;
import com.eventsphere.eventsphere.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "User notification feed and read status")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/me")
    @Operation(summary = "List authenticated user's notifications")
    public ResponseEntity<ApiResponse<PagedResponse<NotificationResponse>>> myNotifications(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                notificationService.listMyNotifications(SecurityUtils.currentUserId(), pageable)
        ));
    }

    @GetMapping("/me/unread-count")
    @Operation(summary = "Get unread notification count")
    public ResponseEntity<ApiResponse<Map<String, Long>>> unreadCount() {
        long count = notificationService.countUnread(SecurityUtils.currentUserId());
        return ResponseEntity.ok(ApiResponse.ok(Map.of("unreadCount", count)));
    }

    @PostMapping("/{id}/read")
    @Operation(summary = "Mark a notification as read")
    public ResponseEntity<ApiResponse<NotificationResponse>> markRead(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Marked as read",
                notificationService.markAsRead(SecurityUtils.currentUserId(), id)
        ));
    }

    @PostMapping("/me/read-all")
    @Operation(summary = "Mark all user notifications as read")
    public ResponseEntity<ApiResponse<Void>> markAllRead() {
        notificationService.markAllAsRead(SecurityUtils.currentUserId());
        return ResponseEntity.ok(ApiResponse.ok("All notifications marked as read", null));
    }
}
