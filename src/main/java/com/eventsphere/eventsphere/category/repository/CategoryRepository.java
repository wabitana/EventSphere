package com.eventsphere.eventsphere.category.repository;

import com.eventsphere.eventsphere.category.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    Optional<Category> findBySlug(String slug);

    List<Category> findByActiveTrueOrderByNameAsc();

    boolean existsBySlug(String slug);

    boolean existsByNameIgnoreCase(String name);
}
