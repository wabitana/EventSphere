package com.eventsphere.eventsphere.enterprise.dto;

import java.util.List;
import java.util.UUID;

public record EventEnterpriseDetailResponse(
        UUID eventId,
        String eventFormat,
        String streamPlatform,
        String streamUrl,
        boolean hasStreamAccess,
        String eventLanguage,
        String ageRestriction,
        String dressCode,
        List<String> tags,
        String refundPolicy,
        String accessibilityNotes,
        long viewsCount,
        List<EventSponsorResponse> sponsors,
        List<EventPollResponse> polls,
        List<EventResourceResponse> resources,
        List<EventNetworkingProfileResponse> networkingProfiles
) {
}
