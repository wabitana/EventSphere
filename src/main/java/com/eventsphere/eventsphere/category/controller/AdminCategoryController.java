package com.eventsphere.eventsphere.category.controller;

import com.eventsphere.eventsphere.category.dto.CategoryResponse;
import com.eventsphere.eventsphere.category.dto.CreateCategoryRequest;
import com.eventsphere.eventsphere.category.dto.UpdateCategoryRequest;
import com.eventsphere.eventsphere.category.dto.UpdateCategoryStatusRequest;
import com.eventsphere.eventsphere.category.service.CategoryService;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/categories")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Admin Categories", description = "Super Admin category management")
public class AdminCategoryController {

    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @Operation(summary = "List all categories including inactive")
    public ResponseEntity<ApiResponse<List<CategoryResponse>>> listAll() {
        return ResponseEntity.ok(ApiResponse.ok(categoryService.listAllCategories()));
    }

    @PostMapping
    @Operation(summary = "Create a new event category")
    public ResponseEntity<ApiResponse<CategoryResponse>> create(@Valid @RequestBody CreateCategoryRequest request) {
        CategoryResponse created = categoryService.createCategory(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Category created", created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing category")
    public ResponseEntity<ApiResponse<CategoryResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateCategoryRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Category updated", categoryService.updateCategory(id, request)));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Activate or deactivate a category")
    public ResponseEntity<ApiResponse<CategoryResponse>> updateStatus(
            @PathVariable UUID id,
            @RequestBody UpdateCategoryStatusRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Category status updated",
                categoryService.updateCategoryStatus(id, request.active())
        ));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an unused category")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        categoryService.deleteCategory(id);
        return ResponseEntity.ok(ApiResponse.ok("Category deleted", null));
    }
}
