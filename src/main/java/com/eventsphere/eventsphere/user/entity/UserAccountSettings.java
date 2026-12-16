package com.eventsphere.eventsphere.user.entity;

import com.eventsphere.eventsphere.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "user_account_settings")
public class UserAccountSettings extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "bio", columnDefinition = "TEXT")
    private String bio;

    @Column(name = "job_title", length = 120)
    private String jobTitle;

    @Column(name = "company_name", length = 150)
    private String companyName;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "website_url", length = 500)
    private String websiteUrl;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "country", length = 100)
    private String country;

    @Column(name = "preferred_language", nullable = false, length = 16)
    private String preferredLanguage = "en";

    @Column(name = "preferred_timezone", nullable = false, length = 64)
    private String preferredTimezone = "Africa/Addis_Ababa";

    @Column(name = "preferred_currency", nullable = false, length = 8)
    private String preferredCurrency = "ETB";

    @Column(name = "date_format", nullable = false, length = 24)
    private String dateFormat = "MMM d, yyyy";

    @Column(name = "theme_preference", nullable = false, length = 16)
    private String themePreference = "light";

    @Column(name = "compact_ui", nullable = false)
    private boolean compactUi = false;

    @Column(name = "notify_on_login", nullable = false)
    private boolean notifyOnLogin = true;

    @Column(name = "security_alerts_enabled", nullable = false)
    private boolean securityAlertsEnabled = true;

    @Column(name = "email_notifications_enabled", nullable = false)
    private boolean emailNotificationsEnabled = true;

    @Column(name = "in_app_notifications_enabled", nullable = false)
    private boolean inAppNotificationsEnabled = true;

    @Column(name = "booking_emails_enabled", nullable = false)
    private boolean bookingEmailsEnabled = true;

    @Column(name = "reminder_emails_enabled", nullable = false)
    private boolean reminderEmailsEnabled = true;

    @Column(name = "reminder_hours_before", nullable = false)
    private int reminderHoursBefore = 24;

    @Column(name = "marketing_emails_enabled", nullable = false)
    private boolean marketingEmailsEnabled = false;

    @Column(name = "weekly_digest_enabled", nullable = false)
    private boolean weeklyDigestEnabled = true;

    @Column(name = "profile_visible_to_public", nullable = false)
    private boolean profileVisibleToPublic = true;

    @Column(name = "show_attendance_publicly", nullable = false)
    private boolean showAttendancePublicly = false;

    @Column(name = "ticket_delivery_format", nullable = false, length = 30)
    private String ticketDeliveryFormat = "QR_AND_PDF";

    @Column(name = "auto_add_to_calendar", nullable = false)
    private boolean autoAddToCalendar = false;

    @Column(name = "receipt_company_name", length = 150)
    private String receiptCompanyName;

    @Column(name = "receipt_tax_id", length = 64)
    private String receiptTaxId;
}
