package com.eventsphere.eventsphere.enterprise.dto;

import jakarta.validation.constraints.Size;

public record UpdateEventEnterpriseRequest(
        @Size(max = 20) String eventFormat,
        @Size(max = 500) String streamUrl,
        @Size(max = 60) String streamPlatform,
        @Size(max = 32) String eventLanguage,
        @Size(max = 32) String ageRestriction,
        @Size(max = 80) String dressCode,
        @Size(max = 500) String tags,
        @Size(max = 4000) String refundPolicy,
        @Size(max = 4000) String accessibilityNotes
) {
}
