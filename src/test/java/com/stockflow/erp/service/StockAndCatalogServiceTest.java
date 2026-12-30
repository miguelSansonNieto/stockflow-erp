package com.stockflow.erp.service;

import com.stockflow.erp.model.*;
import com.stockflow.erp.repository.CategoryRepository;
import com.stockflow.erp.repository.ProductRepository;
import com.stockflow.erp.repository.StockMovementRepository;
import com.stockflow.erp.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StockAndCatalogServiceTest {

    @Mock
    private StockMovementRepository stockMovementRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private StockMovementService stockMovementService;

    @InjectMocks
    private CategoryService categoryService;

    @InjectMocks
    private UserService userService;

    private Product sampleProduct(int stock, int minThreshold) {
        Category cat = new Category("Accessories", "Accessories");
        cat.setId(1L);
        Product p = new Product("ACC-005", "USB-C Hub", "Hub", cat, new BigDecimal("45.00"), stock, minThreshold);
        p.setId(1L);
        return p;
    }

    @Test
    void recordManualMovement_restock_increasesStockAndLogsMovement() {
        User admin = new User("Admin Manager", "admin@stockflow.com", "hashed", Role.ADMIN);
        Product product = sampleProduct(0, 5);

        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(stockMovementRepository.save(any(StockMovement.class))).thenAnswer(inv -> inv.getArgument(0));

        StockMovement movement = stockMovementService.recordManualMovement(
                1L, MovementType.RESTOCK, 5, "Supplier delivery", admin
        );

        assertEquals(5, product.getStockQuantity());
        assertEquals(MovementType.RESTOCK, movement.getMovementType());
        assertEquals(5, movement.getQuantityDelta());
        assertEquals("Supplier delivery", movement.getReason());
        verify(productRepository).save(product);
    }

    @Test
    void recordManualMovement_negativeAdjustmentBelowZero_throwsIllegalStateException() {
        User admin = new User("Admin Manager", "admin@stockflow.com", "hashed", Role.ADMIN);
        Product product = sampleProduct(2, 5);

        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                stockMovementService.recordManualMovement(1L, MovementType.ADJUSTMENT, -5, "Damage", admin)
        );

        assertTrue(ex.getMessage().contains("Stock cannot go below 0"));
        assertEquals(2, product.getStockQuantity());
        verify(stockMovementRepository, never()).save(any());
    }

    @Test
    void recordManualMovement_negativeRestock_throwsIllegalArgumentException() {
        User admin = new User("Admin Manager", "admin@stockflow.com", "hashed", Role.ADMIN);

        assertThrows(IllegalArgumentException.class, () ->
                stockMovementService.recordManualMovement(1L, MovementType.RESTOCK, -3, "Invalid", admin)
        );
    }

    @Test
    void productGetStockStatus_returnsCorrectStatusBadges() {
        assertEquals("OUT_OF_STOCK", sampleProduct(0, 5).getStockStatus());
        assertEquals("LOW_STOCK", sampleProduct(5, 5).getStockStatus());
        assertEquals("LOW_STOCK", sampleProduct(3, 5).getStockStatus());
        assertEquals("IN_STOCK", sampleProduct(12, 5).getStockStatus());
    }

    @Test
    void categoryDelete_withAssignedProducts_throwsIllegalStateException() {
        when(productRepository.countByCategoryId(1L)).thenReturn(3L);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                categoryService.delete(1L)
        );

        assertTrue(ex.getMessage().contains("still has products assigned"));
        verify(categoryRepository, never()).deleteById(any());
    }

    @Test
    void userToggleActive_selfDeactivation_throwsIllegalStateException() {
        User admin = new User("Admin Manager", "admin@stockflow.com", "hashed", Role.ADMIN);
        admin.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                userService.toggleActive(1L, "admin@stockflow.com")
        );

        assertTrue(ex.getMessage().contains("cannot deactivate your own account"));
        assertTrue(admin.isActive());
    }
}