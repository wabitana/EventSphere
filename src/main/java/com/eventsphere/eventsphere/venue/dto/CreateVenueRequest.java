package com.eventsphere.eventsphere.venue.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateVenueRequest(
        @NotBlank(message = "Venue name is required")
        @Size(max = 200)
        String name,

        @NotBlank(message = "Address line is required")
        @Size(max = 300)
        String addressLine,

        @NotBlank(message = "City is required")
        @Size(max = 100)
        String city,

        @NotBlank(message = "Country is required")
        @Size(max = 100)
        String country,

        @Size(max = 30)
        String postalCode,

        @DecimalMin(value = "-90.0", message = "Latitude must be >= -90")
        @DecimalMax(value = "90.0", message = "Latitude must be <= 90")
        BigDecimal latitude,

        @DecimalMin(value = "-180.0", message = "Longitude must be >= -180")
        @DecimalMax(value = "180.0", message = "Longitude must be <= 180")
        BigDecimal longitude,

        @Min(value = 1, message = "Capacity must be at least 1")
        int capacity,

        @NotBlank(message = "Timezone is required")
        @Size(max = 64)
        String timezone
) {
}
