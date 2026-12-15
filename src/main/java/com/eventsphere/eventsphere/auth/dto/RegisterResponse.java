package com.eventsphere.eventsphere.auth.dto;

import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;

import java.util.UUID;

public record RegisterResponse(
        UUID userId,
        String email,
        UserRole role,
        UserStatus status,
        boolean emailVerificationRequired
) {
}
