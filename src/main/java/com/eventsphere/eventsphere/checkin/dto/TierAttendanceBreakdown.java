package com.eventsphere.eventsphere.checkin.dto;

public record TierAttendanceBreakdown(
        String ticketTypeName,
        long totalIssued,
        long checkedInCount,
        long validRemainingCount,
        double attendanceRatePercent
) {
}
