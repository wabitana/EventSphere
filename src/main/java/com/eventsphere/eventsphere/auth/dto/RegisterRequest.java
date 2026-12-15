package com.eventsphere.eventsphere.auth.dto;

import com.eventsphere.eventsphere.user.entity.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Public registration request; self-registration is restricted to {@code ATTENDEE} or {@code ORGANIZER}.
 */
public record RegisterRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Valid email address is required")
        @Size(max = 255)
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        String password,

        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 150, message = "Full name must be between 2 and 150 characters")
        String fullName,

        @Size(max = 32, message = "Phone number must not exceed 32 characters")
        String phone,

        @NotNull(message = "Account type is required")
        UserRole accountType,

        @Size(max = 200)
        String organizationName,

        @Size(max = 2000)
        String organizationBio,

        @Size(max = 500)
        String websiteUrl
) {
}
