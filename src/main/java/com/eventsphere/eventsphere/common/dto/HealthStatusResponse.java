package com.eventsphere.eventsphere.common.dto;

import java.time.Instant;

/**
 * Health check response summarizing service and Neon PostgreSQL database reachability.
 */
public record HealthStatusResponse(
        String status,
        String database,
        Instant timestamp
) {
}
