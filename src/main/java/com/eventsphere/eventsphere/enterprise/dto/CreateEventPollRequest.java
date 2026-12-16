package com.eventsphere.eventsphere.enterprise.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateEventPollRequest(
        @NotBlank(message = "Poll question is required")
        @Size(max = 300) String question,

        @NotEmpty(message = "At least two options are required")
        @Size(min = 2, max = 10, message = "Provide 2 to 10 poll options")
        List<@NotBlank @Size(max = 200) String> options
) {
}
