package com.eventsphere.eventsphere.user.service;

import com.eventsphere.eventsphere.auth.entity.RefreshToken;
import com.eventsphere.eventsphere.auth.repository.RefreshTokenRepository;
import com.eventsphere.eventsphere.auth.service.TotpService;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.common.exception.UnauthorizedException;
import com.eventsphere.eventsphere.ticket.repository.IssuedTicketRepository;
import com.eventsphere.eventsphere.user.dto.AccountSettingsDto;
import com.eventsphere.eventsphere.user.dto.ActiveSessionResponse;
import com.eventsphere.eventsphere.user.dto.TwoFactorSetupResponse;
import com.eventsphere.eventsphere.user.entity.OrganizerProfile;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserAccountSettings;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.OrganizerProfileRepository;
import com.eventsphere.eventsphere.user.repository.UserAccountSettingsRepository;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Self-service account preferences, 2FA management, active session inspection, and personal data export
 * shared uniformly across Super Admin, Organizer, Attendee, and Event Staff portals.
 */
@Service
public class AccountSettingsService {

    private final UserRepository userRepository;
    private final UserAccountSettingsRepository settingsRepository;
    private final OrganizerProfileRepository organizerProfileRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final BookingRepository bookingRepository;
    private final IssuedTicketRepository issuedTicketRepository;
    private final TotpService totpService;
    private final PasswordEncoder passwordEncoder;

    public AccountSettingsService(
            UserRepository userRepository,
            UserAccountSettingsRepository settingsRepository,
            OrganizerProfileRepository organizerProfileRepository,
            RefreshTokenRepository refreshTokenRepository,
            BookingRepository bookingRepository,
            IssuedTicketRepository issuedTicketRepository,
            TotpService totpService,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.settingsRepository = settingsRepository;
        this.organizerProfileRepository = organizerProfileRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.bookingRepository = bookingRepository;
        this.issuedTicketRepository = issuedTicketRepository;
        this.totpService = totpService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AccountSettingsDto getSettings(UUID userId) {
        User user = loadUser(userId);
        UserAccountSettings settings = loadOrCreateSettings(user);
        OrganizerProfile orgProfile = user.getRole() == UserRole.ORGANIZER
                ? organizerProfileRepository.findByUserId(userId).orElse(null)
                : null;
        return toDto(user, settings, orgProfile);
    }

    @Transactional
    public AccountSettingsDto updateSettings(UUID userId, AccountSettingsDto req) {
        User user = loadUser(userId);
        user.setFullName(req.fullName().trim());
        user.setPhone(trimToNull(req.phone()));
        userRepository.save(user);

        UserAccountSettings s = loadOrCreateSettings(user);
        s.setBio(trimToNull(req.bio()));
        s.setJobTitle(trimToNull(req.jobTitle()));
        s.setCompanyName(trimToNull(req.companyName()));
        s.setAvatarUrl(trimToNull(req.avatarUrl()));
        s.setWebsiteUrl(trimToNull(req.websiteUrl()));
        s.setCity(trimToNull(req.city()));
        s.setCountry(trimToNull(req.country()));
        s.setPreferredLanguage(defaultStr(req.preferredLanguage(), "en"));
        s.setPreferredTimezone(defaultStr(req.preferredTimezone(), "Africa/Addis_Ababa"));
        s.setPreferredCurrency(defaultStr(req.preferredCurrency(), "ETB"));
        s.setDateFormat(defaultStr(req.dateFormat(), "MMM d, yyyy"));
        s.setThemePreference(defaultStr(req.themePreference(), "light"));
        s.setCompactUi(req.compactUi());
        s.setNotifyOnLogin(req.notifyOnLogin());
        s.setSecurityAlertsEnabled(req.securityAlertsEnabled());
        s.setEmailNotificationsEnabled(req.emailNotificationsEnabled());
        s.setInAppNotificationsEnabled(req.inAppNotificationsEnabled());
        s.setBookingEmailsEnabled(req.bookingEmailsEnabled());
        s.setReminderEmailsEnabled(req.reminderEmailsEnabled());
        s.setReminderHoursBefore(Math.max(1, Math.min(168, req.reminderHoursBefore())));
        s.setMarketingEmailsEnabled(req.marketingEmailsEnabled());
        s.setWeeklyDigestEnabled(req.weeklyDigestEnabled());
        s.setProfileVisibleToPublic(req.profileVisibleToPublic());
        s.setShowAttendancePublicly(req.showAttendancePublicly());
        s.setTicketDeliveryFormat(defaultStr(req.ticketDeliveryFormat(), "QR_AND_PDF"));
        s.setAutoAddToCalendar(req.autoAddToCalendar());
        s.setReceiptCompanyName(trimToNull(req.receiptCompanyName()));
        s.setReceiptTaxId(trimToNull(req.receiptTaxId()));
        UserAccountSettings saved = settingsRepository.save(s);

        OrganizerProfile orgProfile = null;
        if (user.getRole() == UserRole.ORGANIZER) {
            orgProfile = organizerProfileRepository.findByUserId(userId).orElse(null);
            if (orgProfile != null && req.organizationName() != null && !req.organizationName().isBlank()) {
                orgProfile.setOrganizationName(req.organizationName().trim());
                orgProfile.setBio(trimToNull(req.organizationBio()));
                orgProfile.setWebsiteUrl(trimToNull(req.websiteUrl()));
                orgProfile.setContactEmail(trimToNull(req.organizationContactEmail()));
                orgProfile.setContactPhone(trimToNull(req.organizationContactPhone()));
                orgProfile = organizerProfileRepository.save(orgProfile);
            }
        }

        return toDto(user, saved, orgProfile);
    }

    @Transactional
    public TwoFactorSetupResponse initiateTotpSetup(UUID userId) {
        User user = loadUser(userId);
        String secret = user.getTwoFactorSecret();
        if (secret == null || secret.isBlank()) {
            secret = totpService.generateBase32Secret();
            user.setTwoFactorSecret(secret);
            userRepository.save(user);
        }
        String uri = totpService.buildOtpAuthUri("EventSphere", user.getEmail(), secret);
        return new TwoFactorSetupResponse(user.isTwoFactorEnabled(), "TOTP", secret, uri);
    }

    @Transactional
    public AccountSettingsDto enableTwoFactor(UUID userId, String method, String code) {
        User user = loadUser(userId);
        String normalizedMethod = (method != null && "TOTP".equalsIgnoreCase(method.trim())) ? "TOTP" : "EMAIL_OTP";
        if ("TOTP".equals(normalizedMethod)) {
            if (user.getTwoFactorSecret() == null || user.getTwoFactorSecret().isBlank()) {
                throw new BadRequestException("Generate a TOTP setup key first before enabling Authenticator 2FA");
            }
            if (!totpService.verifyCode(user.getTwoFactorSecret(), code)) {
                throw new BadRequestException("Invalid 6-digit Authenticator verification code");
            }
        }
        user.setTwoFactorMethod(normalizedMethod);
        user.setTwoFactorEnabled(true);
        userRepository.save(user);
        return getSettings(userId);
    }

    @Transactional
    public AccountSettingsDto disableTwoFactor(UUID userId, String currentPassword) {
        User user = loadUser(userId);
        if (currentPassword != null && !currentPassword.isBlank()
                && !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new UnauthorizedException("Current password is incorrect");
        }
        user.setTwoFactorEnabled(false);
        userRepository.save(user);
        return getSettings(userId);
    }

    @Transactional(readOnly = true)
    public List<ActiveSessionResponse> listActiveSessions(UUID userId) {
        return refreshTokenRepository
                .findByUserIdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(userId, Instant.now())
                .stream()
                .map(rt -> new ActiveSessionResponse(
                        rt.getId(),
                        rt.getFamilyId(),
                        rt.getIpAddress(),
                        rt.getUserAgent(),
                        rt.getCreatedAt(),
                        rt.getExpiresAt()
                ))
                .toList();
    }

    @Transactional
    public void revokeSession(UUID userId, UUID sessionId) {
        RefreshToken token = refreshTokenRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session not found"));
        if (!token.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You do not own this session");
        }
        refreshTokenRepository.revokeFamily(token.getFamilyId(), Instant.now());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> exportPersonalData(UUID userId) {
        User user = loadUser(userId);
        AccountSettingsDto settings = getSettings(userId);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("exportedAt", Instant.now().toString());
        payload.put("account", Map.of(
                "id", user.getId(),
                "email", user.getEmail(),
                "fullName", user.getFullName(),
                "role", user.getRole(),
                "status", user.getStatus(),
                "twoFactorEnabled", user.isTwoFactorEnabled()
        ));
        payload.put("settings", settings);
        payload.put("bookingsCount", bookingRepository.findByAttendeeIdOrderByCreatedAtDesc(userId, PageRequest.of(0, 1)).getTotalElements());
        payload.put("ticketsCount", issuedTicketRepository.findByAttendeeIdOrderByIssuedAtDesc(userId, PageRequest.of(0, 1)).getTotalElements());
        return payload;
    }

    private UserAccountSettings loadOrCreateSettings(User user) {
        return settingsRepository.findByUserId(user.getId()).orElseGet(() -> {
            UserAccountSettings s = new UserAccountSettings();
            s.setUser(user);
            return settingsRepository.save(s);
        });
    }

    private AccountSettingsDto toDto(User user, UserAccountSettings s, OrganizerProfile org) {
        return new AccountSettingsDto(
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getPhone(),
                s.getBio(),
                s.getJobTitle(),
                s.getCompanyName(),
                s.getAvatarUrl(),
                s.getWebsiteUrl(),
                s.getCity(),
                s.getCountry(),
                s.getPreferredLanguage(),
                s.getPreferredTimezone(),
                s.getPreferredCurrency(),
                s.getDateFormat(),
                s.getThemePreference(),
                s.isCompactUi(),
                s.isNotifyOnLogin(),
                s.isSecurityAlertsEnabled(),
                s.isEmailNotificationsEnabled(),
                s.isInAppNotificationsEnabled(),
                s.isBookingEmailsEnabled(),
                s.isReminderEmailsEnabled(),
                s.getReminderHoursBefore(),
                s.isMarketingEmailsEnabled(),
                s.isWeeklyDigestEnabled(),
                s.isProfileVisibleToPublic(),
                s.isShowAttendancePublicly(),
                s.getTicketDeliveryFormat(),
                s.isAutoAddToCalendar(),
                s.getReceiptCompanyName(),
                s.getReceiptTaxId(),
                user.isTwoFactorEnabled(),
                user.getTwoFactorMethod(),
                org != null ? org.getOrganizationName() : null,
                org != null ? org.getBio() : null,
                org != null ? org.getContactEmail() : null,
                org != null ? org.getContactPhone() : null
        );
    }

    private User loadUser(UUID userId) {
        return userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private String trimToNull(String val) {
        if (val == null) return null;
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String defaultStr(String val, String fallback) {
        if (val == null || val.isBlank()) return fallback;
        return val.trim();
    }
}
