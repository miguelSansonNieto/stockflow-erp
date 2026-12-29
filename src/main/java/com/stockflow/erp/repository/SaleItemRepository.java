package com.stockflow.erp.repository;

import com.stockflow.erp.model.SaleItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SaleItemRepository extends JpaRepository<SaleItem, Long> {
    boolean existsByProductId(Long productId);
}