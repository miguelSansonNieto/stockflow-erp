package com.stockflow.erp.service;

import com.stockflow.erp.model.MovementType;
import com.stockflow.erp.model.Product;
import com.stockflow.erp.model.StockMovement;
import com.stockflow.erp.model.User;
import com.stockflow.erp.repository.ProductRepository;
import com.stockflow.erp.repository.StockMovementRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final StockMovementRepository stockMovementRepository;

    public ProductService(ProductRepository productRepository,
                          StockMovementRepository stockMovementRepository) {
        this.productRepository = productRepository;
        this.stockMovementRepository = stockMovementRepository;
    }

    public List<Product> findAll() {
        return productRepository.findAll(Sort.by(Sort.Direction.ASC, "name"));
    }

    public List<Product> findAllActive() {
        return productRepository.findByActiveTrueOrderByNameAsc();
    }

    public List<Product> findAvailableForSale() {
        return productRepository.findByActiveTrueAndStockQuantityGreaterThanOrderByNameAsc(0);
    }

    public List<Product> findLowStock() {
        return productRepository.findLowStockProducts();
    }

    public long countActive() {
        return productRepository.countByActiveTrue();
    }

    public Product findById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + id));
    }

    public List<Product> search(String keyword, Long categoryId, boolean includeInactive) {
        List<Product> products = includeInactive ? findAll() : findAllActive();

        return products.stream()
                .filter(p -> {
                    if (categoryId != null && !p.getCategory().getId().equals(categoryId)) {
                        return false;
                    }
                    if (keyword != null && !keyword.trim().isEmpty()) {
                        String q = keyword.trim().toLowerCase();
                        return p.getName().toLowerCase().contains(q)
                                || p.getSku().toLowerCase().contains(q);
                    }
                    return true;
                })
                .toList();
    }

    @Transactional
    public Product saveProduct(Product formProduct, User performedBy) {
        String cleanSku = formProduct.getSku().trim().toUpperCase();
        Optional<Product> existingBySku = productRepository.findBySkuIgnoreCase(cleanSku);
        if (existingBySku.isPresent() && !existingBySku.get().getId().equals(formProduct.getId())) {
            throw new IllegalArgumentException("A product with SKU '" + cleanSku + "' already exists.");
        }

        if (formProduct.getId() == null) {
            formProduct.setSku(cleanSku);
            formProduct.setName(formProduct.getName().trim());
            formProduct.setActive(true);
            Product saved = productRepository.save(formProduct);

            if (saved.getStockQuantity() != null && saved.getStockQuantity() > 0) {
                stockMovementRepository.save(new StockMovement(
                        saved, performedBy, MovementType.RESTOCK,
                        saved.getStockQuantity(), "Initial stock on product creation"
                ));
            }
            return saved;
        } else {
            Product existing = findById(formProduct.getId());
            existing.setSku(cleanSku);
            existing.setName(formProduct.getName().trim());
            existing.setDescription(formProduct.getDescription());
            existing.setCategory(formProduct.getCategory());
            existing.setUnitPrice(formProduct.getUnitPrice());
            existing.setMinStockThreshold(formProduct.getMinStockThreshold());
            return productRepository.save(existing);
        }
    }

    @Transactional
    public void setActive(Long id, boolean active) {
        Product product = findById(id);
        product.setActive(active);
        productRepository.save(product);
    }
}
