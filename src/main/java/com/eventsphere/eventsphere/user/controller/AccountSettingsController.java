package com.eventsphere.eventsphere.user.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.user.dto.AccountSettingsDto;
import com.eventsphere.eventsphere.user.dto.ActiveSessionResponse;
import com.eventsphere.eventsphere.user.dto.TwoFactorSetupResponse;
import com.eventsphere.eventsphere.user.service.AccountSettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/account")
@Tag(name = "Account Settings & 2FA", description = "Self-service account preferences, 2FA, active sessions, and data export")
public class AccountSettingsController {

    private final AccountSettingsService settingsService;

    public AccountSettingsController(AccountSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping("/settings")
    @Operation(summary = "Get all 24+ account, security, notification, and privacy settings")
    public ResponseEntity<ApiResponse<AccountSettingsDto>> getSettings() {
        return ResponseEntity.ok(ApiResponse.ok(settingsService.getSettings(SecurityUtils.currentUserId())));
    }

    @PutMapping("/settings")
    @Operation(summary = "Update all account, preference, notification, privacy, and organizer branding settings")
    public ResponseEntity<ApiResponse<AccountSettingsDto>> updateSettings(@Valid @RequestBody AccountSettingsDto request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Account settings saved",
                settingsService.updateSettings(SecurityUtils.currentUserId(), request)
        ));
    }

    @PostMapping("/2fa/totp-setup")
    @Operation(summary = "Generate Base32 TOTP secret and otpauth URI for Authenticator app pairing")
    public ResponseEntity<ApiResponse<TwoFactorSetupResponse>> setupTotp() {
        return ResponseEntity.ok(ApiResponse.ok(settingsService.initiateTotpSetup(SecurityUtils.currentUserId())));
    }

    @PostMapping("/2fa/enable")
    @Operation(summary = "Enable Two-Factor Authentication (EMAIL_OTP or TOTP)")
    public ResponseEntity<ApiResponse<AccountSettingsDto>> enableTwoFactor(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Two-Factor Authentication enabled",
                settingsService.enableTwoFactor(
                        SecurityUtils.currentUserId(),
                        body.getOrDefault("method", "EMAIL_OTP"),
                        body.get("code")
                )
        ));
    }

    @PostMapping("/2fa/disable")
    @Operation(summary = "Disable Two-Factor Authentication")
    public ResponseEntity<ApiResponse<AccountSettingsDto>> disableTwoFactor(@RequestBody(required = false) Map<String, String> body) {
        String currentPassword = body != null ? body.get("currentPassword") : null;
        return ResponseEntity.ok(ApiResponse.ok(
                "Two-Factor Authentication disabled",
                settingsService.disableTwoFactor(SecurityUtils.currentUserId(), currentPassword)
        ));
    }

    @GetMapping("/sessions")
    @Operation(summary = "List active authenticated sessions")
    public ResponseEntity<ApiResponse<List<ActiveSessionResponse>>> sessions() {
        return ResponseEntity.ok(ApiResponse.ok(settingsService.listActiveSessions(SecurityUtils.currentUserId())));
    }

    @DeleteMapping("/sessions/{sessionId}")
    @Operation(summary = "Revoke a specific active session")
    public ResponseEntity<ApiResponse<Void>> revokeSession(@PathVariable UUID sessionId) {
        settingsService.revokeSession(SecurityUtils.currentUserId(), sessionId);
        return ResponseEntity.ok(ApiResponse.ok("Session revoked", null));
    }

    @GetMapping("/export-data")
    @Operation(summary = "Export personal account, settings, and activity summary JSON")
    public ResponseEntity<ApiResponse<Map<String, Object>>> exportData() {
        return ResponseEntity.ok(ApiResponse.ok(settingsService.exportPersonalData(SecurityUtils.currentUserId())));
    }
}
