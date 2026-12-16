package com.eventsphere.eventsphere.checkin.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AttendanceSheetResponse(
        UUID eventId,
        String eventTitle,
        String eventSlug,
        String eventTimezone,
        Instant generatedAt,
        AttendanceStatsResponse summary,
        List<TierAttendanceBreakdown> tierBreakdown,
        List<AttendanceRecordResponse> records
) {
}
