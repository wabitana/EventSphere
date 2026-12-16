package com.eventsphere.eventsphere.user.dto;

public record TwoFactorSetupResponse(
        boolean twoFactorEnabled,
        String method,
        String secret,
        String otpauthUri
) {
}
