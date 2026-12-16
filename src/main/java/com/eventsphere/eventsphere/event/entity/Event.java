package com.eventsphere.eventsphere.event.entity;

import com.eventsphere.eventsphere.category.entity.Category;
import com.eventsphere.eventsphere.common.entity.BaseEntity;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.venue.entity.Venue;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Event aggregate root linking organizer, category, venue, UTC schedule, and moderation status.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "events")
public class Event extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organizer_id", nullable = false)
    private User organizer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venue_id", nullable = false)
    private Venue venue;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "slug", nullable = false, unique = true, length = 220)
    private String slug;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "cover_image_url", length = 500)
    private String coverImageUrl;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(name = "registration_deadline", nullable = false)
    private Instant registrationDeadline;

    @Column(name = "timezone", nullable = false, length = 64)
    private String timezone = "UTC";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private EventStatus status = EventStatus.DRAFT;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "featured", nullable = false)
    private boolean featured = false;

    @Column(name = "admin_approved", nullable = false)
    private boolean adminApproved = false;

    @Column(name = "total_capacity", nullable = false)
    private int totalCapacity;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "ETB";

    @Column(name = "published_at")
    private Instant publishedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "moderated_by")
    private User moderatedBy;

    @Column(name = "moderated_at")
    private Instant moderatedAt;

    @Column(name = "event_format", nullable = false, length = 20)
    private String eventFormat = "IN_PERSON";

    @Column(name = "stream_url", length = 500)
    private String streamUrl;

    @Column(name = "stream_platform", length = 60)
    private String streamPlatform;

    @Column(name = "event_language", nullable = false, length = 32)
    private String eventLanguage = "en";

    @Column(name = "age_restriction", nullable = false, length = 32)
    private String ageRestriction = "ALL_AGES";

    @Column(name = "dress_code", length = 80)
    private String dressCode;

    @Column(name = "tags", length = 500)
    private String tags;

    @Column(name = "refund_policy", columnDefinition = "TEXT")
    private String refundPolicy;

    @Column(name = "accessibility_notes", columnDefinition = "TEXT")
    private String accessibilityNotes;

    @Column(name = "views_count", nullable = false)
    private long viewsCount = 0L;
}
