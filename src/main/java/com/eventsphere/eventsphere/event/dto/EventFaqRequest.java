package com.eventsphere.eventsphere.event.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EventFaqRequest(
        @NotBlank(message = "Question is required")
        @Size(max = 500)
        String question,

        @NotBlank(message = "Answer is required")
        @Size(max = 4000)
        String answer,

        int sortOrder
) {
}
