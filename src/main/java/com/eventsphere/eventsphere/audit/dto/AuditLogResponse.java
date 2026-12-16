package com.eventsphere.eventsphere.audit.dto;

import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        UUID actorId,
        String actorEmail,
        String actorRole,
        String action,
        String resourceType,
        String resourceId,
        String summary,
        String ipAddress,
        Instant createdAt
) {
}
