package com.stockflow.erp.repository;

import com.stockflow.erp.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findBySkuIgnoreCase(String sku);
    boolean existsBySkuIgnoreCase(String sku);
    List<Product> findByActiveTrueOrderByNameAsc();
    List<Product> findByActiveTrueAndStockQuantityGreaterThanOrderByNameAsc(Integer minStock);
    long countByCategoryId(Long categoryId);
    long countByActiveTrue();

    @Query("SELECT p FROM Product p WHERE p.active = true AND p.stockQuantity <= p.minStockThreshold ORDER BY p.stockQuantity ASC, p.name ASC")
    List<Product> findLowStockProducts();
}