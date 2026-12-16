package com.eventsphere.eventsphere.contact.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ContactSubmissionRequest(
        @NotBlank(message = "Your name is required")
        @Size(max = 150)
        String name,

        @NotBlank(message = "Email address is required")
        @Email(message = "Enter a valid email address")
        @Size(max = 255)
        String email,

        @NotBlank(message = "Subject is required")
        @Size(max = 200)
        String subject,

        @Size(max = 60)
        String category,

        @NotBlank(message = "Message is required")
        @Size(max = 5000)
        String message
) {
}
