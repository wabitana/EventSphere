package com.eventsphere.eventsphere.user.dto;

import com.eventsphere.eventsphere.user.entity.UserStatus;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record AdminBulkStatusRequest(
        @NotEmpty(message = "Select at least one user")
        List<UUID> userIds,

        @NotNull(message = "Status is required")
        UserStatus status
) {
}
