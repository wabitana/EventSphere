package com.eventsphere.eventsphere.auth.service;

import com.eventsphere.eventsphere.auth.dto.AuthTokensResponse;
import com.eventsphere.eventsphere.auth.dto.ForgotPasswordRequest;
import com.eventsphere.eventsphere.auth.dto.LoginRequest;
import com.eventsphere.eventsphere.auth.dto.RefreshTokenRequest;
import com.eventsphere.eventsphere.auth.dto.RegisterRequest;
import com.eventsphere.eventsphere.auth.dto.RegisterResponse;
import com.eventsphere.eventsphere.auth.dto.ResendVerificationRequest;
import com.eventsphere.eventsphere.auth.dto.ResetPasswordRequest;
import com.eventsphere.eventsphere.auth.entity.AuthActionToken;
import com.eventsphere.eventsphere.auth.entity.AuthActionTokenType;
import com.eventsphere.eventsphere.auth.entity.RefreshToken;
import com.eventsphere.eventsphere.auth.repository.AuthActionTokenRepository;
import com.eventsphere.eventsphere.auth.repository.RefreshTokenRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.TooManyRequestsException;
import com.eventsphere.eventsphere.common.exception.UnauthorizedException;
import com.eventsphere.eventsphere.common.repository.PlatformSettingRepository;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.user.entity.OrganizerApprovalStatus;
import com.eventsphere.eventsphere.user.entity.OrganizerProfile;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.mapper.UserMapper;
import com.eventsphere.eventsphere.user.repository.OrganizerProfileRepository;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Core authentication service implementing registration, email verification, BCrypt login,
 * JWT issuance, refresh token rotation with reuse detection, and password reset.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final OrganizerProfileRepository organizerProfileRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuthActionTokenRepository authActionTokenRepository;
    private final PlatformSettingRepository platformSettingRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenCryptoService tokenCryptoService;
    private final AuthRateLimiter rateLimiter;
    private final AuthEmailDispatcher emailDispatcher;
    private final AuthSecurityStateService securityStateService;
    private final UserMapper userMapper;
    private final AppProperties appProperties;

    public AuthService(
            UserRepository userRepository,
            OrganizerProfileRepository organizerProfileRepository,
            RefreshTokenRepository refreshTokenRepository,
            AuthActionTokenRepository authActionTokenRepository,
            PlatformSettingRepository platformSettingRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            TokenCryptoService tokenCryptoService,
            AuthRateLimiter rateLimiter,
            AuthEmailDispatcher emailDispatcher,
            AuthSecurityStateService securityStateService,
            UserMapper userMapper,
            AppProperties appProperties
    ) {
        this.userRepository = userRepository;
        this.organizerProfileRepository = organizerProfileRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.authActionTokenRepository = authActionTokenRepository;
        this.platformSettingRepository = platformSettingRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenCryptoService = tokenCryptoService;
        this.rateLimiter = rateLimiter;
        this.emailDispatcher = emailDispatcher;
        this.securityStateService = securityStateService;
        this.userMapper = userMapper;
        this.appProperties = appProperties;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request, String clientIp) {
        rateLimiter.checkAuthActionAllowed("register", clientIp);

        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        if (request.accountType() != UserRole.ATTENDEE && request.accountType() != UserRole.ORGANIZER) {
            throw new BadRequestException("Self-registration is only permitted for ATTENDEE or ORGANIZER accounts");
        }

        if (request.accountType() == UserRole.ORGANIZER
                && (request.organizationName() == null || request.organizationName().isBlank())) {
            throw new BadRequestException("Organization name is required for organizer accounts");
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        user.setRole(request.accountType());
        user.setStatus(UserStatus.PENDING_VERIFICATION);
        user.setEmailVerified(false);
        User savedUser = userRepository.save(user);

        if (request.accountType() == UserRole.ORGANIZER) {
            boolean autoApprove = platformSettingRepository.findBySettingKey("organizer.auto_approve")
                    .map(s -> "true".equalsIgnoreCase(s.getSettingValue()))
                    .orElse(false);

            OrganizerProfile profile = new OrganizerProfile();
            profile.setUser(savedUser);
            profile.setOrganizationName(request.organizationName().trim());
            profile.setBio(trimToNull(request.organizationBio()));
            profile.setWebsiteUrl(trimToNull(request.websiteUrl()));
            profile.setContactEmail(normalizedEmail);
            profile.setContactPhone(savedUser.getPhone());
            profile.setApprovalStatus(autoApprove ? OrganizerApprovalStatus.APPROVED : OrganizerApprovalStatus.PENDING);
            organizerProfileRepository.save(profile);
        }

        String rawVerificationToken = issueActionToken(
                savedUser,
                AuthActionTokenType.EMAIL_VERIFICATION,
                appProperties.getSecurity().getEmailVerificationTtlSeconds()
        );
        emailDispatcher.sendVerificationEmail(savedUser, rawVerificationToken);

        return new RegisterResponse(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getRole(),
                savedUser.getStatus(),
                true
        );
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        Instant now = Instant.now();
        String tokenHash = tokenCryptoService.sha256Hex(rawToken);
        AuthActionToken actionToken = authActionTokenRepository
                .findByTokenHashAndTokenType(tokenHash, AuthActionTokenType.EMAIL_VERIFICATION)
                .orElseThrow(() -> new BadRequestException("Invalid or expired verification token"));

        if (!actionToken.isUsable(now)) {
            throw new BadRequestException("Invalid or expired verification token");
        }

        actionToken.setUsedAt(now);
        authActionTokenRepository.save(actionToken);

        User user = actionToken.getUser();
        user.setEmailVerified(true);
        user.setEmailVerifiedAt(now);
        if (user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            user.setStatus(UserStatus.ACTIVE);
        }
        userRepository.save(user);
    }

    @Transactional
    public void resendVerification(ResendVerificationRequest request, String clientIp) {
        rateLimiter.checkAuthActionAllowed("resend-verification", clientIp);

        userRepository.findByEmailIgnoreCase(normalizeEmail(request.email()))
                .filter(user -> !user.isEmailVerified() && user.getStatus() != UserStatus.SUSPENDED)
                .ifPresent(user -> {
                    String rawToken = issueActionToken(
                            user,
                            AuthActionTokenType.EMAIL_VERIFICATION,
                            appProperties.getSecurity().getEmailVerificationTtlSeconds()
                    );
                    emailDispatcher.sendVerificationEmail(user, rawToken);
                });
    }

    @Transactional
    public AuthTokensResponse login(LoginRequest request, String clientIp, String userAgent) {
        String normalizedEmail = normalizeEmail(request.email());
        rateLimiter.checkLoginAllowed(clientIp, normalizedEmail);

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        Instant now = Instant.now();
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw new ForbiddenException("This account has been suspended");
        }
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw new TooManyRequestsException("Account temporarily locked due to repeated failed login attempts");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            securityStateService.recordFailedLogin(user.getId(), now);
            throw new UnauthorizedException("Invalid email or password");
        }

        if (!user.isEmailVerified() || user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            throw new ForbiddenException("Please verify your email address before signing in");
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(now);
        userRepository.save(user);

        return issueTokenPair(user, UUID.randomUUID(), clientIp, userAgent, now);
    }

    @Transactional
    public AuthTokensResponse refresh(RefreshTokenRequest request, String clientIp, String userAgent) {
        Instant now = Instant.now();
        String presentedHash = tokenCryptoService.sha256Hex(request.refreshToken());

        RefreshToken existing = refreshTokenRepository.findByTokenHash(presentedHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (existing.isRevoked()) {
            // Token reuse indicates theft or replay; revoke the entire family immediately.
            securityStateService.revokeRefreshTokenFamily(existing.getFamilyId(), now);
            throw new UnauthorizedException("Refresh token has already been used; session revoked");
        }

        if (existing.isExpired(now)) {
            throw new UnauthorizedException("Refresh token has expired");
        }

        User user = existing.getUser();
        if (user.getStatus() != UserStatus.ACTIVE || !user.isEmailVerified()
                || (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now))) {
            securityStateService.revokeRefreshTokenFamily(existing.getFamilyId(), now);
            throw new UnauthorizedException("Account is not eligible to refresh tokens");
        }

        String nextRawRefresh = tokenCryptoService.generateOpaqueToken();
        String nextHash = tokenCryptoService.sha256Hex(nextRawRefresh);

        existing.setRevokedAt(now);
        existing.setReplacedByTokenHash(nextHash);
        refreshTokenRepository.save(existing);

        RefreshToken nextToken = new RefreshToken();
        nextToken.setUser(user);
        nextToken.setFamilyId(existing.getFamilyId());
        nextToken.setTokenHash(nextHash);
        nextToken.setExpiresAt(now.plusSeconds(appProperties.getSecurity().getJwt().getRefreshExpirationSeconds()));
        nextToken.setIpAddress(truncate(clientIp, 64));
        nextToken.setUserAgent(truncate(userAgent, 500));
        refreshTokenRepository.save(nextToken);

        String accessToken = jwtService.generateAccessToken(user);
        return buildAuthResponse(accessToken, nextRawRefresh, user);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        String hash = tokenCryptoService.sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(hash).ifPresent(token ->
                refreshTokenRepository.revokeFamily(token.getFamilyId(), Instant.now()));
    }

    @Transactional
    public void logoutAll(UUID userId) {
        refreshTokenRepository.revokeAllForUser(userId, Instant.now());
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request, String clientIp) {
        rateLimiter.checkAuthActionAllowed("forgot-password", clientIp);

        userRepository.findByEmailIgnoreCase(normalizeEmail(request.email()))
                .filter(user -> user.getStatus() != UserStatus.SUSPENDED)
                .ifPresent(user -> {
                    String rawToken = issueActionToken(
                            user,
                            AuthActionTokenType.PASSWORD_RESET,
                            appProperties.getSecurity().getPasswordResetTtlSeconds()
                    );
                    emailDispatcher.sendPasswordResetEmail(user, rawToken);
                });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        Instant now = Instant.now();
        String tokenHash = tokenCryptoService.sha256Hex(request.token());
        AuthActionToken actionToken = authActionTokenRepository
                .findByTokenHashAndTokenType(tokenHash, AuthActionTokenType.PASSWORD_RESET)
                .orElseThrow(() -> new BadRequestException("Invalid or expired password reset token"));

        if (!actionToken.isUsable(now)) {
            throw new BadRequestException("Invalid or expired password reset token");
        }

        actionToken.setUsedAt(now);
        authActionTokenRepository.save(actionToken);

        User user = actionToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        refreshTokenRepository.revokeAllForUser(user.getId(), now);
    }

    private AuthTokensResponse issueTokenPair(
            User user,
            UUID familyId,
            String clientIp,
            String userAgent,
            Instant now
    ) {
        String rawRefresh = tokenCryptoService.generateOpaqueToken();
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setFamilyId(familyId);
        refreshToken.setTokenHash(tokenCryptoService.sha256Hex(rawRefresh));
        refreshToken.setExpiresAt(now.plusSeconds(appProperties.getSecurity().getJwt().getRefreshExpirationSeconds()));
        refreshToken.setIpAddress(truncate(clientIp, 64));
        refreshToken.setUserAgent(truncate(userAgent, 500));
        refreshTokenRepository.save(refreshToken);

        String accessToken = jwtService.generateAccessToken(user);
        return buildAuthResponse(accessToken, rawRefresh, user);
    }

    private AuthTokensResponse buildAuthResponse(String accessToken, String rawRefresh, User user) {
        OrganizerApprovalStatus organizerStatus = null;
        if (user.getRole() == UserRole.ORGANIZER) {
            organizerStatus = organizerProfileRepository.findByUserId(user.getId())
                    .map(OrganizerProfile::getApprovalStatus)
                    .orElse(null);
        }
        return new AuthTokensResponse(
                accessToken,
                rawRefresh,
                "Bearer",
                appProperties.getSecurity().getJwt().getAccessExpirationSeconds(),
                userMapper.toSummary(user, organizerStatus)
        );
    }

    private String issueActionToken(User user, AuthActionTokenType tokenType, long ttlSeconds) {
        Instant now = Instant.now();
        authActionTokenRepository.invalidateActiveTokens(user.getId(), tokenType, now);

        String rawToken = tokenCryptoService.generateOpaqueToken();
        AuthActionToken actionToken = new AuthActionToken();
        actionToken.setUser(user);
        actionToken.setTokenType(tokenType);
        actionToken.setTokenHash(tokenCryptoService.sha256Hex(rawToken));
        actionToken.setExpiresAt(now.plusSeconds(ttlSeconds));
        authActionTokenRepository.save(actionToken);
        return rawToken;
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
