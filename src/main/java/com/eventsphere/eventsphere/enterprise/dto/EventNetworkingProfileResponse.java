package com.eventsphere.eventsphere.enterprise.dto;

import java.util.UUID;

public record EventNetworkingProfileResponse(
        UUID id,
        UUID eventId,
        UUID userId,
        String fullName,
        String role,
        String headline,
        String company,
        String linkedinUrl,
        String interests,
        String lookingFor
) {
}
