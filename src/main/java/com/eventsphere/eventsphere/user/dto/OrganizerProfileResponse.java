package com.eventsphere.eventsphere.user.dto;

import com.eventsphere.eventsphere.user.entity.OrganizerApprovalStatus;

import java.time.Instant;
import java.util.UUID;

public record OrganizerProfileResponse(
        UUID id,
        UUID userId,
        String userEmail,
        String userFullName,
        String organizationName,
        String bio,
        String websiteUrl,
        String contactEmail,
        String contactPhone,
        OrganizerApprovalStatus approvalStatus,
        String rejectionReason,
        Instant reviewedAt,
        Instant createdAt
) {
}
