package com.eventsphere.eventsphere.user.dto;

import com.eventsphere.eventsphere.user.entity.UserRole;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AccountSettingsDto(
        @NotBlank(message = "Full name is required")
        @Size(max = 150)
        String fullName,
        String email,
        UserRole role,
        @Size(max = 32)
        String phone,
        @Size(max = 2000)
        String bio,
        @Size(max = 120)
        String jobTitle,
        @Size(max = 150)
        String companyName,
        @Size(max = 500)
        String avatarUrl,
        @Size(max = 500)
        String websiteUrl,
        @Size(max = 100)
        String city,
        @Size(max = 100)
        String country,
        @Size(max = 16)
        String preferredLanguage,
        @Size(max = 64)
        String preferredTimezone,
        @Size(max = 8)
        String preferredCurrency,
        @Size(max = 24)
        String dateFormat,
        @Size(max = 16)
        String themePreference,
        boolean compactUi,
        boolean notifyOnLogin,
        boolean securityAlertsEnabled,
        boolean emailNotificationsEnabled,
        boolean inAppNotificationsEnabled,
        boolean bookingEmailsEnabled,
        boolean reminderEmailsEnabled,
        @Min(1) @Max(168)
        int reminderHoursBefore,
        boolean marketingEmailsEnabled,
        boolean weeklyDigestEnabled,
        boolean profileVisibleToPublic,
        boolean showAttendancePublicly,
        @Size(max = 30)
        String ticketDeliveryFormat,
        boolean autoAddToCalendar,
        @Size(max = 150)
        String receiptCompanyName,
        @Size(max = 64)
        String receiptTaxId,
        boolean twoFactorEnabled,
        String twoFactorMethod,
        @Size(max = 200)
        String organizationName,
        @Size(max = 2000)
        String organizationBio,
        @Size(max = 255)
        String organizationContactEmail,
        @Size(max = 32)
        String organizationContactPhone
) {
}
