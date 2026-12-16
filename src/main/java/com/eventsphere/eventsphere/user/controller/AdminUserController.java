package com.eventsphere.eventsphere.user.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.user.dto.AdminBulkStatusRequest;
import com.eventsphere.eventsphere.user.dto.AdminCreateUserRequest;
import com.eventsphere.eventsphere.user.dto.AdminResetPasswordRequest;
import com.eventsphere.eventsphere.user.dto.AdminUpdateUserRequest;
import com.eventsphere.eventsphere.user.dto.OrganizerProfileResponse;
import com.eventsphere.eventsphere.user.dto.RejectOrganizerRequest;
import com.eventsphere.eventsphere.user.dto.UpdateUserStatusRequest;
import com.eventsphere.eventsphere.user.dto.UserSummaryResponse;
import com.eventsphere.eventsphere.user.entity.OrganizerApprovalStatus;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.Map;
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
    @Operation(summary = "List/search platform users with optional role and status filters")
    public ResponseEntity<ApiResponse<PagedResponse<UserSummaryResponse>>> listUsers(
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(userService.searchUsersForAdmin(role, status, search, pageable)));
    }

    @PostMapping("/users")
    @Operation(summary = "Create a new user account directly as Super Admin")
    public ResponseEntity<ApiResponse<UserSummaryResponse>> createUser(@Valid @RequestBody AdminCreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("User created", userService.createUserAsAdmin(request)));
    }

    @PutMapping("/users/{id}")
    @Operation(summary = "Update user profile, role, status, and verification state")
    public ResponseEntity<ApiResponse<UserSummaryResponse>> updateUser(
            @PathVariable UUID id,
            @Valid @RequestBody AdminUpdateUserRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "User updated",
                userService.updateUserAsAdmin(SecurityUtils.currentUserId(), id, request)
        ));
    }

    @DeleteMapping("/users/{id}")
    @Operation(summary = "Delete a user account as Super Admin")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable UUID id) {
        userService.deleteUserAsAdmin(SecurityUtils.currentUserId(), id);
        return ResponseEntity.ok(ApiResponse.ok("User deleted", null));
    }

    @PostMapping("/users/{id}/reset-password")
    @Operation(summary = "Reset a user's password directly as Super Admin")
    public ResponseEntity<ApiResponse<Void>> resetUserPassword(
            @PathVariable UUID id,
            @Valid @RequestBody AdminResetPasswordRequest request
    ) {
        userService.resetUserPasswordAsAdmin(id, request.newPassword());
        return ResponseEntity.ok(ApiResponse.ok("User password reset", null));
    }

    @PostMapping("/users/{id}/verify-unlock")
    @Operation(summary = "Force-verify email and unlock a user account")
    public ResponseEntity<ApiResponse<UserSummaryResponse>> verifyAndUnlock(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "User verified and unlocked",
                userService.verifyAndUnlockUserAsAdmin(id)
        ));
    }

    @PostMapping("/users/bulk-status")
    @Operation(summary = "Bulk activate or suspend multiple users")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> bulkStatus(@Valid @RequestBody AdminBulkStatusRequest request) {
        int count = userService.bulkUpdateStatusAsAdmin(
                SecurityUtils.currentUserId(), request.userIds(), request.status()
        );
        return ResponseEntity.ok(ApiResponse.ok("Bulk user status updated", Map.of("updatedCount", count)));
    }

    @GetMapping(value = "/users/export", produces = "text/csv")
    @Operation(summary = "Export all users to CSV")
    public ResponseEntity<byte[]> exportUsersCsv() {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("eventsphere-users.csv").build().toString()
                )
                .body(userService.exportUsersCsv().getBytes(StandardCharsets.UTF_8));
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
