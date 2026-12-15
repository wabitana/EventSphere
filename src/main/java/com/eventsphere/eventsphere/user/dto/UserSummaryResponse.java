package com.eventsphere.eventsphere.user.dto;

import com.eventsphere.eventsphere.user.entity.OrganizerApprovalStatus;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;

import java.time.Instant;
import java.util.UUID;

public record UserSummaryResponse(
        UUID id,
        String email,
        String fullName,
        String phone,
        UserRole role,
        UserStatus status,
        boolean emailVerified,
        OrganizerApprovalStatus organizerApprovalStatus,
        Instant createdAt
) {
}
