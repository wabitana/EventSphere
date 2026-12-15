package com.eventsphere.eventsphere.category.mapper;

import com.eventsphere.eventsphere.category.dto.CategoryResponse;
import com.eventsphere.eventsphere.category.entity.Category;
import org.springframework.stereotype.Component;

@Component
public class CategoryMapper {

    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getDescription(),
                category.getIconName(),
                category.isActive()
        );
    }
}
