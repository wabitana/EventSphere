package com.eventsphere.eventsphere.user.service;

import com.eventsphere.eventsphere.auth.repository.RefreshTokenRepository;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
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
        Page<User> page = roleFilter == null
                ? userRepository.findAll(pageable)
                : userRepository.findByRole(roleFilter, pageable);

        return PagedResponse.from(page.map(this::toSummaryWithOrganizerStatus));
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
