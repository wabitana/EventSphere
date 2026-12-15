package com.eventsphere.eventsphere.checkin.dto;

import java.util.UUID;

public record AttendanceStatsResponse(
        UUID eventId,
        long totalIssued,
        long checkedInCount,
        long remainingValid,
        double checkInRatePercent
) {
}
