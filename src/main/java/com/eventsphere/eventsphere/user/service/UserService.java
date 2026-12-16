package com.eventsphere.eventsphere.user.service;

import com.eventsphere.eventsphere.auth.repository.RefreshTokenRepository;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.common.exception.UnauthorizedException;
import com.eventsphere.eventsphere.user.dto.AdminCreateUserRequest;
import com.eventsphere.eventsphere.user.dto.AdminUpdateUserRequest;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * User self-service profile operations and Super Admin user/organizer moderation.
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final OrganizerProfileRepository organizerProfileRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public UserService(
            UserRepository userRepository,
            OrganizerProfileRepository organizerProfileRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            UserMapper userMapper
    ) {
        this.userRepository = userRepository;
        this.organizerProfileRepository = organizerProfileRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
    }

    @Transactional(readOnly = true)
    public UserSummaryResponse getCurrentProfile(UUID userId) {
        User user = loadUser(userId);
        return toSummaryWithOrganizerStatus(user);
    }

    @Transactional
    public UserSummaryResponse updateCurrentProfile(UUID userId, UpdateProfileRequest request) {
        User user = loadUser(userId);
        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        User saved = userRepository.save(user);
        return toSummaryWithOrganizerStatus(saved);
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = loadUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        refreshTokenRepository.revokeAllForUser(userId, Instant.now());
    }

    @Transactional(readOnly = true)
    public PagedResponse<UserSummaryResponse> listUsers(UserRole roleFilter, Pageable pageable) {
        return searchUsersForAdmin(roleFilter, null, null, pageable);
    }

    @Transactional(readOnly = true)
    public PagedResponse<UserSummaryResponse> searchUsersForAdmin(
            UserRole roleFilter,
            UserStatus statusFilter,
            String search,
            Pageable pageable
    ) {
        String normalizedSearch = search == null ? "" : search.trim();
        if (statusFilter == null && normalizedSearch.isEmpty()) {
            Page<User> page = roleFilter == null
                    ? userRepository.findAll(pageable)
                    : userRepository.findByRole(roleFilter, pageable);
            return PagedResponse.from(page.map(this::toSummaryWithOrganizerStatus));
        }
        Page<User> page = userRepository.searchAdminUsers(roleFilter, statusFilter, normalizedSearch, pageable);
        return PagedResponse.from(page.map(this::toSummaryWithOrganizerStatus));
    }

    @Transactional
    public UserSummaryResponse createUserAsAdmin(AdminCreateUserRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }
        Instant now = Instant.now();
        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPhone(trimToNull(request.phone()));
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setStatus(request.activeAndVerified() ? UserStatus.ACTIVE : UserStatus.PENDING_VERIFICATION);
        user.setEmailVerified(request.activeAndVerified());
        user.setEmailVerifiedAt(request.activeAndVerified() ? now : null);
        User saved = userRepository.save(user);

        if (saved.getRole() == UserRole.ORGANIZER) {
            OrganizerProfile profile = new OrganizerProfile();
            profile.setUser(saved);
            profile.setOrganizationName(
                    (request.organizationName() != null && !request.organizationName().isBlank())
                            ? request.organizationName().trim()
                            : saved.getFullName() + " Events"
            );
            profile.setContactEmail(saved.getEmail());
            profile.setContactPhone(saved.getPhone());
            profile.setApprovalStatus(request.activeAndVerified() ? OrganizerApprovalStatus.APPROVED : OrganizerApprovalStatus.PENDING);
            organizerProfileRepository.save(profile);
        }

        return toSummaryWithOrganizerStatus(saved);
    }

    @Transactional
    public UserSummaryResponse updateUserAsAdmin(UUID adminUserId, UUID targetUserId, AdminUpdateUserRequest request) {
        User target = loadUser(targetUserId);
        String newEmail = request.email().trim().toLowerCase();
        if (!target.getEmail().equalsIgnoreCase(newEmail) && userRepository.existsByEmailIgnoreCase(newEmail)) {
            throw new ConflictException("Another account already uses this email");
        }
        if (adminUserId.equals(targetUserId) && (request.role() != UserRole.SUPER_ADMIN || request.status() != UserStatus.ACTIVE)) {
            throw new BadRequestException("Administrators cannot demote or suspend their own account");
        }
        if (target.getRole() == UserRole.SUPER_ADMIN && request.role() != UserRole.SUPER_ADMIN
                && userRepository.countByRole(UserRole.SUPER_ADMIN) <= 1) {
            throw new BadRequestException("Cannot remove the last SUPER_ADMIN role");
        }

        target.setFullName(request.fullName().trim());
        target.setEmail(newEmail);
        target.setPhone(trimToNull(request.phone()));
        target.setRole(request.role());
        target.setStatus(request.status());
        target.setEmailVerified(request.emailVerified());
        if (request.emailVerified() && target.getEmailVerifiedAt() == null) {
            target.setEmailVerifiedAt(Instant.now());
        }
        if (request.status() == UserStatus.SUSPENDED) {
            refreshTokenRepository.revokeAllForUser(targetUserId, Instant.now());
        } else {
            target.setFailedLoginAttempts(0);
            target.setLockedUntil(null);
        }
        return toSummaryWithOrganizerStatus(userRepository.save(target));
    }

    @Transactional
    public void deleteUserAsAdmin(UUID adminUserId, UUID targetUserId) {
        if (adminUserId.equals(targetUserId)) {
            throw new BadRequestException("Administrators cannot delete their own account");
        }
        User target = loadUser(targetUserId);
        if (target.getRole() == UserRole.SUPER_ADMIN && userRepository.countByRole(UserRole.SUPER_ADMIN) <= 1) {
            throw new BadRequestException("Cannot delete the last SUPER_ADMIN account");
        }
        refreshTokenRepository.revokeAllForUser(targetUserId, Instant.now());
        userRepository.delete(target);
    }

    @Transactional
    public void resetUserPasswordAsAdmin(UUID targetUserId, String newPassword) {
        User target = loadUser(targetUserId);
        target.setPasswordHash(passwordEncoder.encode(newPassword));
        target.setFailedLoginAttempts(0);
        target.setLockedUntil(null);
        userRepository.save(target);
        refreshTokenRepository.revokeAllForUser(targetUserId, Instant.now());
    }

    @Transactional
    public UserSummaryResponse verifyAndUnlockUserAsAdmin(UUID targetUserId) {
        User target = loadUser(targetUserId);
        target.setEmailVerified(true);
        if (target.getEmailVerifiedAt() == null) {
            target.setEmailVerifiedAt(Instant.now());
        }
        target.setStatus(UserStatus.ACTIVE);
        target.setFailedLoginAttempts(0);
        target.setLockedUntil(null);
        return toSummaryWithOrganizerStatus(userRepository.save(target));
    }

    @Transactional
    public int bulkUpdateStatusAsAdmin(UUID adminUserId, java.util.List<UUID> userIds, UserStatus status) {
        if (status != UserStatus.ACTIVE && status != UserStatus.SUSPENDED) {
            throw new BadRequestException("Bulk status only supports ACTIVE or SUSPENDED");
        }
        int updated = 0;
        for (UUID uid : userIds) {
            if (adminUserId.equals(uid)) continue;
            userRepository.findById(uid).ifPresent(u -> {
                u.setStatus(status);
                if (status == UserStatus.ACTIVE) {
                    u.setFailedLoginAttempts(0);
                    u.setLockedUntil(null);
                } else {
                    refreshTokenRepository.revokeAllForUser(u.getId(), Instant.now());
                }
                userRepository.save(u);
            });
            updated++;
        }
        return updated;
    }

    @Transactional(readOnly = true)
    public String exportUsersCsv() {
        StringBuilder csv = new StringBuilder("ID,Full Name,Email,Phone,Role,Status,Email Verified,2FA Enabled,Created At\n");
        for (User u : userRepository.findAll()) {
            csv.append(u.getId()).append(',')
                    .append(csvEscape(u.getFullName())).append(',')
                    .append(csvEscape(u.getEmail())).append(',')
                    .append(csvEscape(u.getPhone())).append(',')
                    .append(u.getRole().name()).append(',')
                    .append(u.getStatus().name()).append(',')
                    .append(u.isEmailVerified()).append(',')
                    .append(u.isTwoFactorEnabled()).append(',')
                    .append(u.getCreatedAt() != null ? u.getCreatedAt().toString() : "")
                    .append('\n');
        }
        return csv.toString();
    }

    private String csvEscape(String val) {
        if (val == null) return "\"\"";
        return "\"" + val.replace("\"", "\"\"") + "\"";
    }

    @Transactional
    public UserSummaryResponse updateUserStatus(UUID adminUserId, UUID targetUserId, UserStatus newStatus) {
        if (adminUserId.equals(targetUserId)) {
            throw new BadRequestException("Administrators cannot modify their own account status");
        }
        if (newStatus != UserStatus.ACTIVE && newStatus != UserStatus.SUSPENDED) {
            throw new BadRequestException("Admin status updates only support ACTIVE or SUSPENDED");
        }

        User target = loadUser(targetUserId);
        target.setStatus(newStatus);
        if (newStatus == UserStatus.ACTIVE) {
            target.setFailedLoginAttempts(0);
            target.setLockedUntil(null);
        } else {
            refreshTokenRepository.revokeAllForUser(targetUserId, Instant.now());
        }

        return toSummaryWithOrganizerStatus(userRepository.save(target));
    }

    @Transactional(readOnly = true)
    public PagedResponse<OrganizerProfileResponse> listOrganizerProfiles(
            OrganizerApprovalStatus statusFilter,
            Pageable pageable
    ) {
        Page<OrganizerProfile> page = statusFilter == null
                ? organizerProfileRepository.findAll(pageable)
                : organizerProfileRepository.findByApprovalStatus(statusFilter, pageable);
        return PagedResponse.from(page.map(userMapper::toOrganizerProfileResponse));
    }

    @Transactional
    public OrganizerProfileResponse approveOrganizer(UUID adminUserId, UUID profileId) {
        OrganizerProfile profile = loadOrganizerProfile(profileId);
        User admin = loadUser(adminUserId);

        profile.setApprovalStatus(OrganizerApprovalStatus.APPROVED);
        profile.setReviewedBy(admin);
        profile.setReviewedAt(Instant.now());
        profile.setRejectionReason(null);

        return userMapper.toOrganizerProfileResponse(organizerProfileRepository.save(profile));
    }

    @Transactional
    public OrganizerProfileResponse rejectOrganizer(UUID adminUserId, UUID profileId, String reason) {
        OrganizerProfile profile = loadOrganizerProfile(profileId);
        User admin = loadUser(adminUserId);

        profile.setApprovalStatus(OrganizerApprovalStatus.REJECTED);
        profile.setReviewedBy(admin);
        profile.setReviewedAt(Instant.now());
        profile.setRejectionReason(reason.trim());

        return userMapper.toOrganizerProfileResponse(organizerProfileRepository.save(profile));
    }

    private User loadUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private OrganizerProfile loadOrganizerProfile(UUID profileId) {
        return organizerProfileRepository.findById(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Organizer profile not found"));
    }

    private UserSummaryResponse toSummaryWithOrganizerStatus(User user) {
        OrganizerApprovalStatus approvalStatus = null;
        if (user.getRole() == UserRole.ORGANIZER) {
            approvalStatus = organizerProfileRepository.findByUserId(user.getId())
                    .map(OrganizerProfile::getApprovalStatus)
                    .orElse(null);
        }
        return userMapper.toSummary(user, approvalStatus);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
