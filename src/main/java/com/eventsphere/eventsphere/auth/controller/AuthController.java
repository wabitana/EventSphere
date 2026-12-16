package com.eventsphere.eventsphere.auth.controller;

import com.eventsphere.eventsphere.auth.dto.AuthTokensResponse;
import com.eventsphere.eventsphere.auth.dto.ForgotPasswordRequest;
import com.eventsphere.eventsphere.auth.dto.LoginRequest;
import com.eventsphere.eventsphere.auth.dto.LogoutRequest;
import com.eventsphere.eventsphere.auth.dto.RefreshTokenRequest;
import com.eventsphere.eventsphere.auth.dto.RegisterRequest;
import com.eventsphere.eventsphere.auth.dto.RegisterResponse;
import com.eventsphere.eventsphere.auth.dto.ResendVerificationRequest;
import com.eventsphere.eventsphere.auth.dto.ResetPasswordRequest;
import com.eventsphere.eventsphere.auth.dto.VerifyEmailRequest;
import com.eventsphere.eventsphere.auth.dto.VerifyTwoFactorRequest;
import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.auth.service.AuthService;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public and authenticated authentication lifecycle endpoints.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Registration, email verification, login, JWT refresh, and password recovery")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new attendee or organizer account")
    public ResponseEntity<ApiResponse<RegisterResponse>> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest
    ) {
        RegisterResponse response = authService.register(request, httpRequest.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Registration successful. Please verify your email address.", response));
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Verify an email address using a verification token")
    public ResponseEntity<ApiResponse<Void>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        authService.verifyEmail(request.token());
        return ResponseEntity.ok(ApiResponse.ok("Email verified successfully", null));
    }

    @PostMapping("/resend-verification")
    @Operation(summary = "Resend email verification link")
    public ResponseEntity<ApiResponse<Void>> resendVerification(
            @Valid @RequestBody ResendVerificationRequest request,
            HttpServletRequest httpRequest
    ) {
        authService.resendVerification(request, httpRequest.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.ok("If the account exists and is unverified, a verification email has been sent.", null));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate and obtain JWT access and refresh tokens")
    public ResponseEntity<ApiResponse<AuthTokensResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthTokensResponse tokens = authService.login(
                request,
                httpRequest.getRemoteAddr(),
                httpRequest.getHeader(HttpHeaders.USER_AGENT)
        );
        return ResponseEntity.ok(ApiResponse.ok("Signed in successfully", tokens));
    }

    @PostMapping("/verify-2fa")
    @Operation(summary = "Complete two-factor authentication login challenge")
    public ResponseEntity<ApiResponse<AuthTokensResponse>> verifyTwoFactor(
            @Valid @RequestBody VerifyTwoFactorRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthTokensResponse tokens = authService.verifyTwoFactor(
                request,
                httpRequest.getRemoteAddr(),
                httpRequest.getHeader(HttpHeaders.USER_AGENT)
        );
        return ResponseEntity.ok(ApiResponse.ok("Two-factor authentication verified", tokens));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate refresh token and issue a fresh JWT access token")
    public ResponseEntity<ApiResponse<AuthTokensResponse>> refresh(
            @Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthTokensResponse tokens = authService.refresh(
                request,
                httpRequest.getRemoteAddr(),
                httpRequest.getHeader(HttpHeaders.USER_AGENT)
        );
        return ResponseEntity.ok(ApiResponse.ok("Token refreshed", tokens));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke the active refresh token family")
    public ResponseEntity<ApiResponse<Void>> logout(@Valid @RequestBody LogoutRequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.ok(ApiResponse.ok("Logged out successfully", null));
    }

    @PostMapping("/logout-all")
    @Operation(summary = "Revoke all refresh sessions for the authenticated user")
    public ResponseEntity<ApiResponse<Void>> logoutAll() {
        authService.logoutAll(SecurityUtils.currentUserId());
        return ResponseEntity.ok(ApiResponse.ok("All sessions revoked", null));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Request a password reset email")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        authService.forgotPassword(request, httpRequest.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.ok("If an account exists for that email, a password reset link has been sent.", null));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset account password using a single-use reset token")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.ok("Password reset successfully", null));
    }
}
