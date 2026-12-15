package com.eventsphere.eventsphere.auth.dto;

import com.eventsphere.eventsphere.user.dto.UserSummaryResponse;

public record AuthTokensResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInSeconds,
        UserSummaryResponse user
) {
}
