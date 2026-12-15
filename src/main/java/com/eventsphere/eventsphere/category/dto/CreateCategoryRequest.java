package com.eventsphere.eventsphere.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCategoryRequest(
        @NotBlank(message = "Category name is required")
        @Size(min = 2, max = 100)
        String name,

        @Size(max = 120)
        String slug,

        @Size(max = 500)
        String description,

        @Size(max = 60)
        String iconName
) {
}
