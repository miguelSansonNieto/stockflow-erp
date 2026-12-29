package com.stockflow.erp.service;

import com.stockflow.erp.model.Category;
import com.stockflow.erp.repository.CategoryRepository;
import com.stockflow.erp.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    public List<Category> findAll() {
        return categoryRepository.findAllByOrderByNameAsc();
    }

    public Category findById(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Category not found with ID: " + id));
    }

    public long countProducts(Long categoryId) {
        return productRepository.countByCategoryId(categoryId);
    }

    @Transactional
    public Category save(Category category) {
        String cleanName = category.getName().trim();
        Optional<Category> existing = categoryRepository.findByNameIgnoreCase(cleanName);
        if (existing.isPresent() && !existing.get().getId().equals(category.getId())) {
            throw new IllegalArgumentException("A category with that name already exists.");
        }
        category.setName(cleanName);
        return categoryRepository.save(category);
    }

    @Transactional
    public void delete(Long id) {
        if (productRepository.countByCategoryId(id) > 0) {
            throw new IllegalStateException("Cannot delete category because it still has products assigned.");
        }
        categoryRepository.deleteById(id);
    }
}