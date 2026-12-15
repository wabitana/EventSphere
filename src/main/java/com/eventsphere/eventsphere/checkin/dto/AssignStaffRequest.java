package com.eventsphere.eventsphere.checkin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssignStaffRequest(
        @NotBlank(message = "Staff email is required")
        @Email(message = "Valid email is required")
        String email,

        @Size(max = 150)
        String fullName,

        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        String password
) {
}
