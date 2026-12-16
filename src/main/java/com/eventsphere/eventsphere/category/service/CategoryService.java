package com.eventsphere.eventsphere.category.service;

import com.eventsphere.eventsphere.category.dto.CategoryResponse;
import com.eventsphere.eventsphere.category.dto.CreateCategoryRequest;
import com.eventsphere.eventsphere.category.dto.UpdateCategoryRequest;
import com.eventsphere.eventsphere.category.entity.Category;
import com.eventsphere.eventsphere.category.mapper.CategoryMapper;
import com.eventsphere.eventsphere.category.repository.CategoryRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.common.util.SlugUtils;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;

    public CategoryService(CategoryRepository categoryRepository, CategoryMapper categoryMapper) {
        this.categoryRepository = categoryRepository;
        this.categoryMapper = categoryMapper;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listActiveCategories() {
        return categoryRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(categoryMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listAllCategories() {
        return categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "name")).stream()
                .map(categoryMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse getCategory(UUID id) {
        Category category = findCategory(id);
        return categoryMapper.toResponse(category);
    }

    @Transactional
    public CategoryResponse createCategory(CreateCategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Category name already exists");
        }

        String rawSlug = (request.slug() == null || request.slug().isBlank()) ? name : request.slug();
        String slug = SlugUtils.toSlug(rawSlug);
        if (slug.isEmpty()) {
            throw new BadRequestException("Unable to derive a valid category slug");
        }
        if (categoryRepository.existsBySlug(slug)) {
            throw new ConflictException("Category slug already exists");
        }

        Category category = new Category();
        category.setName(name);
        category.setSlug(slug);
        category.setDescription(trimToNull(request.description()));
        category.setIconName(trimToNull(request.iconName()));
        category.setActive(true);

        return categoryMapper.toResponse(categoryRepository.save(category));
    }

    @Transactional
    public CategoryResponse updateCategory(UUID id, UpdateCategoryRequest request) {
        Category category = findCategory(id);
        String name = request.name().trim();
        if (!category.getName().equalsIgnoreCase(name) && categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Category name already exists");
        }

        category.setName(name);
        category.setDescription(trimToNull(request.description()));
        category.setIconName(trimToNull(request.iconName()));
        return categoryMapper.toResponse(categoryRepository.save(category));
    }

    @Transactional
    public CategoryResponse updateCategoryStatus(UUID id, boolean active) {
        Category category = findCategory(id);
        category.setActive(active);
        return categoryMapper.toResponse(categoryRepository.save(category));
    }

    @Transactional
    public void deleteCategory(UUID id) {
        Category category = findCategory(id);
        try {
            categoryRepository.delete(category);
            categoryRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new ConflictException("Cannot delete category because events are currently assigned to it; disable it instead.");
        }
    }

    public Category findCategory(UUID id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
