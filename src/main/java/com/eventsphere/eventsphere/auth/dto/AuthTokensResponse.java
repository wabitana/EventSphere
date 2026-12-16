package com.eventsphere.eventsphere.auth.dto;

import com.eventsphere.eventsphere.user.dto.UserSummaryResponse;

public record AuthTokensResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInSeconds,
        UserSummaryResponse user,
        boolean twoFactorRequired,
        String challengeToken,
        String twoFactorMethod
) {
    public AuthTokensResponse(
            String accessToken,
            String refreshToken,
            String tokenType,
            long expiresInSeconds,
            UserSummaryResponse user
    ) {
        this(accessToken, refreshToken, tokenType, expiresInSeconds, user, false, null, null);
    }
}
