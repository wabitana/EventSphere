package com.eventsphere.eventsphere.category.controller;

import com.eventsphere.eventsphere.category.dto.CategoryResponse;
import com.eventsphere.eventsphere.category.service.CategoryService;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/categories")
@Tag(name = "Categories", description = "Public event category discovery")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @Operation(summary = "List active event categories")
    public ResponseEntity<ApiResponse<List<CategoryResponse>>> listActiveCategories() {
        return ResponseEntity.ok(ApiResponse.ok(categoryService.listActiveCategories()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get category details by ID")
    public ResponseEntity<ApiResponse<CategoryResponse>> getCategory(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(categoryService.getCategory(id)));
    }
}
