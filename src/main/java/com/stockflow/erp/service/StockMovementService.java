package com.stockflow.erp.service;

import com.stockflow.erp.model.MovementType;
import com.stockflow.erp.model.Product;
import com.stockflow.erp.model.StockMovement;
import com.stockflow.erp.model.User;
import com.stockflow.erp.repository.ProductRepository;
import com.stockflow.erp.repository.StockMovementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StockMovementService {

    private final StockMovementRepository stockMovementRepository;
    private final ProductRepository productRepository;

    public StockMovementService(StockMovementRepository stockMovementRepository,
                                ProductRepository productRepository) {
        this.stockMovementRepository = stockMovementRepository;
        this.productRepository = productRepository;
    }

    public List<StockMovement> findAll() {
        return stockMovementRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<StockMovement> filter(Long productId, MovementType type) {
        if (productId != null && type != null) {
            return stockMovementRepository.findByProductIdAndMovementTypeOrderByCreatedAtDesc(productId, type);
        }
        if (productId != null) {
            return stockMovementRepository.findByProductIdOrderByCreatedAtDesc(productId);
        }
        if (type != null) {
            return stockMovementRepository.findByMovementTypeOrderByCreatedAtDesc(type);
        }
        return findAll();
    }

    @Transactional
    public StockMovement recordManualMovement(Long productId, MovementType type,
                                              int quantityDelta, String reason, User performedBy) {
        if (type != MovementType.RESTOCK && type != MovementType.ADJUSTMENT) {
            throw new IllegalArgumentException("Manual movements only support RESTOCK or ADJUSTMENT.");
        }
        if (quantityDelta == 0) {
            throw new IllegalArgumentException("Quantity change cannot be zero.");
        }
        if (type == MovementType.RESTOCK && quantityDelta < 0) {
            throw new IllegalArgumentException("Restock quantity must be positive.");
        }

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + productId));

        int updatedStock = product.getStockQuantity() + quantityDelta;
        if (updatedStock < 0) {
            throw new IllegalStateException(
                    "Stock cannot go below 0. Current stock for '" + product.getName() + "': " + product.getStockQuantity()
            );
        }

        product.setStockQuantity(updatedStock);
        productRepository.save(product);

        String cleanReason = (reason != null && !reason.isBlank()) ? reason.trim() : type.name();
        return stockMovementRepository.save(
                new StockMovement(product, performedBy, type, quantityDelta, cleanReason)
        );
    }
}