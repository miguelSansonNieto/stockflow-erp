package com.stockflow.erp.repository;

import com.stockflow.erp.model.MovementType;
import com.stockflow.erp.model.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
    List<StockMovement> findAllByOrderByCreatedAtDesc();
    List<StockMovement> findByProductIdOrderByCreatedAtDesc(Long productId);
    List<StockMovement> findByMovementTypeOrderByCreatedAtDesc(MovementType movementType);
    List<StockMovement> findByProductIdAndMovementTypeOrderByCreatedAtDesc(Long productId, MovementType movementType);
}