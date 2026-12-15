package com.eventsphere.eventsphere.user.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.user.dto.OrganizerProfileResponse;
import com.eventsphere.eventsphere.user.dto.RejectOrganizerRequest;
import com.eventsphere.eventsphere.user.dto.UpdateUserStatusRequest;
import com.eventsphere.eventsphere.user.dto.UserSummaryResponse;
import com.eventsphere.eventsphere.user.entity.OrganizerApprovalStatus;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Super Admin user management and organizer approval endpoints.
 */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Admin Users", description = "Super Admin user administration and organizer approvals")
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/users")
    @Operation(summary = "List platform users with optional role filter")
    public ResponseEntity<ApiResponse<PagedResponse<UserSummaryResponse>>> listUsers(
            @RequestParam(required = false) UserRole role,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(userService.listUsers(role, pageable)));
    }

    @PatchMapping("/users/{id}/status")
    @Operation(summary = "Activate or suspend a user account")
    public ResponseEntity<ApiResponse<UserSummaryResponse>> updateUserStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateUserStatusRequest request
    ) {
        UserSummaryResponse updated = userService.updateUserStatus(
                SecurityUtils.currentUserId(),
                id,
                request.status()
        );
        return ResponseEntity.ok(ApiResponse.ok("User status updated", updated));
    }

    @GetMapping("/organizers")
    @Operation(summary = "List organizer profiles for moderation")
    public ResponseEntity<ApiResponse<PagedResponse<OrganizerProfileResponse>>> listOrganizers(
            @RequestParam(required = false) OrganizerApprovalStatus status,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(userService.listOrganizerProfiles(status, pageable)));
    }

    @PostMapping("/organizers/{profileId}/approve")
    @Operation(summary = "Approve an organizer application")
    public ResponseEntity<ApiResponse<OrganizerProfileResponse>> approveOrganizer(@PathVariable UUID profileId) {
        OrganizerProfileResponse approved = userService.approveOrganizer(SecurityUtils.currentUserId(), profileId);
        return ResponseEntity.ok(ApiResponse.ok("Organizer approved", approved));
    }

    @PostMapping("/organizers/{profileId}/reject")
    @Operation(summary = "Reject an organizer application")
    public ResponseEntity<ApiResponse<OrganizerProfileResponse>> rejectOrganizer(
            @PathVariable UUID profileId,
            @Valid @RequestBody RejectOrganizerRequest request
    ) {
        OrganizerProfileResponse rejected = userService.rejectOrganizer(
                SecurityUtils.currentUserId(),
                profileId,
                request.reason()
        );
        return ResponseEntity.ok(ApiResponse.ok("Organizer rejected", rejected));
    }
}
