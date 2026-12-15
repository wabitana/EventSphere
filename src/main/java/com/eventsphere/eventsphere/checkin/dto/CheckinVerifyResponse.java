package com.eventsphere.eventsphere.checkin.dto;

import com.eventsphere.eventsphere.checkin.entity.CheckinResult;

import java.time.Instant;

public record CheckinVerifyResponse(
        boolean valid,
        CheckinResult result,
        String ticketSerial,
        String ticketTypeName,
        String attendeeName,
        Instant checkedInAt,
        String message
) {
}
