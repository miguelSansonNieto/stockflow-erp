package com.stockflow.erp.service;

import com.stockflow.erp.model.*;
import com.stockflow.erp.repository.ProductRepository;
import com.stockflow.erp.repository.SaleRepository;
import com.stockflow.erp.repository.StockMovementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SaleService {

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository stockMovementRepository;

    public SaleService(SaleRepository saleRepository,
                       ProductRepository productRepository,
                       StockMovementRepository stockMovementRepository) {
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.stockMovementRepository = stockMovementRepository;
    }

    public List<Sale> findAll() {
        return saleRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<Sale> findRecent() {
        return saleRepository.findTop5ByOrderByCreatedAtDesc();
    }

    public Sale findById(Long id) {
        return saleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Sale not found with ID: " + id));
    }

    public List<Sale> findTodaySales() {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = LocalDate.now().atTime(LocalTime.MAX);
        return saleRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(startOfDay, endOfDay);
    }

    public BigDecimal calculateTodayRevenue() {
        return findTodaySales().stream()
                .map(Sale::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal calculateTotalRevenue() {
        return findAll().stream()
                .map(Sale::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Transactional
    public Sale recordSale(String customerName, List<Long> productIds,
                           List<Integer> quantities, User performedBy) {
        if (productIds == null || quantities == null || productIds.isEmpty()
                || productIds.size() != quantities.size()) {
            throw new IllegalArgumentException("Please select at least one product and a valid quantity.");
        }

        // Agrupa cantidades si el mismo producto se seleccionó más de una vez
        Map<Long, Integer> requestedByProduct = new LinkedHashMap<>();
        for (int i = 0; i < productIds.size(); i++) {
            Long productId = productIds.get(i);
            Integer qty = quantities.get(i);
            if (productId == null || qty == null || qty <= 0) {
                continue;
            }
            requestedByProduct.merge(productId, qty, Integer::sum);
        }

        if (requestedByProduct.isEmpty()) {
            throw new IllegalArgumentException("At least one product with quantity greater than 0 is required.");
        }

        String cleanCustomer = (customerName != null && !customerName.isBlank())
                ? customerName.trim()
                : "Walk-in Customer";

        Sale sale = new Sale(performedBy, cleanCustomer);
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (Map.Entry<Long, Integer> entry : requestedByProduct.entrySet()) {
            Product product = productRepository.findById(entry.getKey())
                    .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + entry.getKey()));
            int qty = entry.getValue();

            if (!product.isActive()) {
                throw new IllegalStateException("Product '" + product.getName() + "' is inactive and cannot be sold.");
            }
            if (product.getStockQuantity() < qty) {
                throw new IllegalStateException(
                        "Insufficient stock for '" + product.getName() + "'. Available: " + product.getStockQuantity()
                );
            }

            product.setStockQuantity(product.getStockQuantity() - qty);
            productRepository.save(product);

            SaleItem item = new SaleItem(product, qty, product.getUnitPrice());
            sale.addItem(item);
            totalAmount = totalAmount.add(item.getSubtotal());
        }

        sale.setTotalAmount(totalAmount);
        Sale savedSale = saleRepository.save(sale);

        for (SaleItem item : savedSale.getItems()) {
            stockMovementRepository.save(new StockMovement(
                    item.getProduct(),
                    performedBy,
                    MovementType.SALE,
                    -item.getQuantity(),
                    "Sale #" + savedSale.getId()
            ));
        }

        return savedSale;
    }
}