package com.eventsphere.eventsphere.auth.service;

import com.eventsphere.eventsphere.auth.dto.AuthTokensResponse;
import com.eventsphere.eventsphere.auth.dto.LoginRequest;
import com.eventsphere.eventsphere.auth.dto.RefreshTokenRequest;
import com.eventsphere.eventsphere.auth.dto.RegisterRequest;
import com.eventsphere.eventsphere.auth.dto.RegisterResponse;
import com.eventsphere.eventsphere.auth.dto.ResetPasswordRequest;
import com.eventsphere.eventsphere.auth.entity.AuthActionToken;
import com.eventsphere.eventsphere.auth.entity.AuthActionTokenType;
import com.eventsphere.eventsphere.auth.entity.RefreshToken;
import com.eventsphere.eventsphere.auth.repository.AuthActionTokenRepository;
import com.eventsphere.eventsphere.auth.repository.RefreshTokenRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private OrganizerProfileRepository organizerProfileRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private AuthActionTokenRepository authActionTokenRepository;
    @Mock
    private PlatformSettingRepository platformSettingRepository;
    @Mock
    private AuthEmailDispatcher emailDispatcher;
    @Mock
    private AuthSecurityStateService securityStateService;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private TokenCryptoService tokenCryptoService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties();
        props.getSecurity().getJwt().setSecret(
                Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes())
        );
        passwordEncoder = new BCryptPasswordEncoder(4);
        jwtService = new JwtService(props);
        tokenCryptoService = new TokenCryptoService();
        AuthRateLimiter rateLimiter = new AuthRateLimiter(props);

        authService = new AuthService(
                userRepository,
                organizerProfileRepository,
                refreshTokenRepository,
                authActionTokenRepository,
                platformSettingRepository,
                passwordEncoder,
                jwtService,
                tokenCryptoService,
                rateLimiter,
                emailDispatcher,
                securityStateService,
                new UserMapper(),
                props
        );
    }

    @Test
    void rejectsSelfRegistrationWithPrivilegedRole() {
        RegisterRequest adminAttempt = new RegisterRequest(
                "attacker@test.com",
                "StrongPass123!",
                "Attacker",
                null,
                UserRole.SUPER_ADMIN,
                null,
                null,
                null
        );

        when(userRepository.existsByEmailIgnoreCase("attacker@test.com")).thenReturn(false);

        assertThatThrownBy(() -> authService.register(adminAttempt, "127.0.0.1"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void registersOrganizerWithPendingProfileAndHashedVerificationToken() {
        RegisterRequest request = new RegisterRequest(
                "Org@Test.com",
                "StrongPass123!",
                "Abebe Org",
                "+251911000111",
                UserRole.ORGANIZER,
                "Addis Events",
                "Conferences",
                "https://addisevents.example.com"
        );

        when(userRepository.existsByEmailIgnoreCase("org@test.com")).thenReturn(false);
        when(platformSettingRepository.findBySettingKey("organizer.auto_approve")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        RegisterResponse response = authService.register(request, "127.0.0.1");

        assertThat(response.email()).isEqualTo("org@test.com");
        assertThat(response.role()).isEqualTo(UserRole.ORGANIZER);
        assertThat(response.status()).isEqualTo(UserStatus.PENDING_VERIFICATION);

        ArgumentCaptor<OrganizerProfile> profileCaptor = ArgumentCaptor.forClass(OrganizerProfile.class);
        verify(organizerProfileRepository).save(profileCaptor.capture());
        assertThat(profileCaptor.getValue().getApprovalStatus()).isEqualTo(OrganizerApprovalStatus.PENDING);

        ArgumentCaptor<AuthActionToken> tokenCaptor = ArgumentCaptor.forClass(AuthActionToken.class);
        verify(authActionTokenRepository).save(tokenCaptor.capture());
        assertThat(tokenCaptor.getValue().getTokenHash()).hasSize(64);
    }

    @Test
    void loginRejectsUnverifiedAccountAndRecordsFailedPasswordAttempt() {
        User unverified = activeUser(UserRole.ATTENDEE);
        unverified.setEmailVerified(false);
        unverified.setStatus(UserStatus.PENDING_VERIFICATION);

        when(userRepository.findByEmailIgnoreCase("user@test.com")).thenReturn(Optional.of(unverified));

        assertThatThrownBy(() -> authService.login(new LoginRequest("user@test.com", "StrongPass123!"), "127.0.0.1", "JUnit"))
                .isInstanceOf(ForbiddenException.class);

        assertThatThrownBy(() -> authService.login(new LoginRequest("user@test.com", "WrongPass"), "127.0.0.1", "JUnit"))
                .isInstanceOf(UnauthorizedException.class);

        verify(securityStateService).recordFailedLogin(any(UUID.class), any(Instant.class));
    }

    @Test
    void refreshRotatesTokenAndRevokesWholeFamilyOnReuse() {
        User user = activeUser(UserRole.ATTENDEE);
        UUID familyId = UUID.randomUUID();
        String rawRefresh = "raw-refresh-token-1";
        String hash = tokenCryptoService.sha256Hex(rawRefresh);

        RefreshToken stored = new RefreshToken();
        stored.setId(UUID.randomUUID());
        stored.setUser(user);
        stored.setFamilyId(familyId);
        stored.setTokenHash(hash);
        stored.setExpiresAt(Instant.now().plusSeconds(3600));

        when(refreshTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(stored));

        AuthTokensResponse rotated = authService.refresh(new RefreshTokenRequest(rawRefresh), "127.0.0.1", "JUnit");
        assertThat(rotated.accessToken()).isNotBlank();
        assertThat(rotated.refreshToken()).isNotEqualTo(rawRefresh);
        assertThat(stored.getRevokedAt()).isNotNull();

        // Presenting the already-rotated token again must trigger family revocation.
        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(rawRefresh), "127.0.0.1", "JUnit"))
                .isInstanceOf(UnauthorizedException.class);
        verify(securityStateService).revokeRefreshTokenFamily(any(UUID.class), any(Instant.class));
    }

    @Test
    void resetPasswordConsumesTokenAndRevokesAllRefreshTokens() {
        User user = activeUser(UserRole.ATTENDEE);
        String rawReset = "reset-secret-token";
        AuthActionToken token = new AuthActionToken();
        token.setUser(user);
        token.setTokenType(AuthActionTokenType.PASSWORD_RESET);
        token.setTokenHash(tokenCryptoService.sha256Hex(rawReset));
        token.setExpiresAt(Instant.now().plusSeconds(600));

        when(authActionTokenRepository.findByTokenHashAndTokenType(
                token.getTokenHash(), AuthActionTokenType.PASSWORD_RESET
        )).thenReturn(Optional.of(token));

        authService.resetPassword(new ResetPasswordRequest(rawReset, "NewStrongPass456!"));

        assertThat(token.getUsedAt()).isNotNull();
        assertThat(passwordEncoder.matches("NewStrongPass456!", user.getPasswordHash())).isTrue();
        verify(refreshTokenRepository).revokeAllForUser(any(UUID.class), any(Instant.class));
    }

    private User activeUser(UserRole role) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@test.com");
        user.setFullName("Test User");
        user.setPasswordHash(passwordEncoder.encode("StrongPass123!"));
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(true);
        return user;
    }
}
