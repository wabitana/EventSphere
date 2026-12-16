package com.eventsphere.eventsphere.user.dto;

import java.time.Instant;
import java.util.UUID;

public record ActiveSessionResponse(
        UUID id,
        UUID familyId,
        String ipAddress,
        String userAgent,
        Instant createdAt,
        Instant expiresAt
) {
}
