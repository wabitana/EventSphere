package com.eventsphere.eventsphere.user.dto;

import com.eventsphere.eventsphere.user.entity.UserStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateUserStatusRequest(
        @NotNull(message = "Status is required")
        UserStatus status
) {
}
