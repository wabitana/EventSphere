package com.eventsphere.eventsphere.ticket.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record TransferTicketRequest(
        @NotBlank(message = "Recipient email is required")
        @Email(message = "Enter a valid recipient email")
        String recipientEmail
) {
}
