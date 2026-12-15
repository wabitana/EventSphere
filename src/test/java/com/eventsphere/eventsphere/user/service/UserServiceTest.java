package com.eventsphere.eventsphere.user.service;

import com.eventsphere.eventsphere.auth.repository.RefreshTokenRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.UnauthorizedException;
import com.eventsphere.eventsphere.user.dto.ChangePasswordRequest;
import com.eventsphere.eventsphere.user.dto.OrganizerProfileResponse;
import com.eventsphere.eventsphere.user.dto.UpdateProfileRequest;
import com.eventsphere.eventsphere.user.dto.UserSummaryResponse;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private OrganizerProfileRepository organizerProfileRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private PasswordEncoder passwordEncoder;
    private UserService userService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        userService = new UserService(
                userRepository,
                organizerProfileRepository,
                refreshTokenRepository,
                passwordEncoder,
                new UserMapper()
        );
    }

    @Test
    void updatesProfileWithoutChangingRoleOrStatus() {
        UUID userId = UUID.randomUUID();
        User user = createUser(userId, UserRole.ATTENDEE, UserStatus.ACTIVE);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserSummaryResponse updated = userService.updateCurrentProfile(
                userId, new UpdateProfileRequest("  Updated Name ", " +251911223344 ")
        );

        assertThat(updated.fullName()).isEqualTo("Updated Name");
        assertThat(updated.phone()).isEqualTo("+251911223344");
        assertThat(updated.role()).isEqualTo(UserRole.ATTENDEE);
    }

    @Test
    void changePasswordVerifiesCurrentPasswordAndRevokesRefreshTokens() {
        UUID userId = UUID.randomUUID();
        User user = createUser(userId, UserRole.ATTENDEE, UserStatus.ACTIVE);
        user.setPasswordHash(passwordEncoder.encode("OldPass123!"));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userService.changePassword(userId, new ChangePasswordRequest("WrongPass", "NewPass123!")))
                .isInstanceOf(UnauthorizedException.class);

        userService.changePassword(userId, new ChangePasswordRequest("OldPass123!", "NewPass123!"));
        assertThat(passwordEncoder.matches("NewPass123!", user.getPasswordHash())).isTrue();
        verify(refreshTokenRepository).revokeAllForUser(eq(userId), any(Instant.class));
    }

    @Test
    void adminCannotSuspendSelfAndSuspendingOthersRevokesTokens() {
        UUID adminId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User target = createUser(targetId, UserRole.ATTENDEE, UserStatus.ACTIVE);

        assertThatThrownBy(() -> userService.updateUserStatus(adminId, adminId, UserStatus.SUSPENDED))
                .isInstanceOf(BadRequestException.class);

        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserSummaryResponse suspended = userService.updateUserStatus(adminId, targetId, UserStatus.SUSPENDED);
        assertThat(suspended.status()).isEqualTo(UserStatus.SUSPENDED);
        verify(refreshTokenRepository).revokeAllForUser(eq(targetId), any(Instant.class));
    }

    @Test
    void adminApprovesOrganizerProfile() {
        UUID adminId = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();
        User admin = createUser(adminId, UserRole.SUPER_ADMIN, UserStatus.ACTIVE);
        User organizer = createUser(UUID.randomUUID(), UserRole.ORGANIZER, UserStatus.ACTIVE);

        OrganizerProfile profile = new OrganizerProfile();
        profile.setId(profileId);
        profile.setUser(organizer);
        profile.setOrganizationName("Ethio Tech");
        profile.setApprovalStatus(OrganizerApprovalStatus.PENDING);

        when(organizerProfileRepository.findById(profileId)).thenReturn(Optional.of(profile));
        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));
        when(organizerProfileRepository.save(any(OrganizerProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        OrganizerProfileResponse response = userService.approveOrganizer(adminId, profileId);
        assertThat(response.approvalStatus()).isEqualTo(OrganizerApprovalStatus.APPROVED);
        assertThat(response.reviewedAt()).isNotNull();
    }

    private User createUser(UUID id, UserRole role, UserStatus status) {
        User u = new User();
        u.setId(id);
        u.setEmail(role.name().toLowerCase() + "@test.com");
        u.setFullName("Test User");
        u.setPasswordHash("hash");
        u.setRole(role);
        u.setStatus(status);
        u.setEmailVerified(true);
        return u;
    }
}
