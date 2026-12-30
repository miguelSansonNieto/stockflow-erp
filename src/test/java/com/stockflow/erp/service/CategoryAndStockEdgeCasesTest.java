package com.stockflow.erp.service;

import com.stockflow.erp.model.*;
import com.stockflow.erp.repository.CategoryRepository;
import com.stockflow.erp.repository.ProductRepository;
import com.stockflow.erp.repository.StockMovementRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryAndStockEdgeCasesTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private StockMovementRepository stockMovementRepository;

    @InjectMocks
    private CategoryService categoryService;

    @InjectMocks
    private StockMovementService stockMovementService;

    private User createAdmin() {
        User admin = new User("Admin Manager", "admin@stockflow.com", "hashed", Role.ADMIN);
        admin.setId(1L);
        return admin;
    }

    private Product createProduct(int stock) {
        Category cat = new Category("Peripherals", "Monitors and keyboards");
        cat.setId(1L);
        Product p = new Product("KEY-004", "Mechanical Keyboard TKL", "Keyboard", cat, new BigDecimal("79.00"), stock, 5);
        p.setId(4L);
        return p;
    }

    @Test
    void categorySave_duplicateNameIgnoringCase_throwsIllegalArgumentException() {
        Category existing = new Category("Computers", "Laptops");
        existing.setId(1L);

        Category duplicate = new Category("  computers  ", "Duplicate entry");

        when(categoryRepository.findByNameIgnoreCase("computers")).thenReturn(Optional.of(existing));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                categoryService.save(duplicate)
        );

        assertTrue(ex.getMessage().contains("already exists"));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void categoryDelete_whenNoProductsAssigned_deletesSuccessfully() {
        when(productRepository.countByCategoryId(9L)).thenReturn(0L);

        categoryService.delete(9L);

        verify(categoryRepository, times(1)).deleteById(9L);
    }

    @Test
    void recordManualMovement_validNegativeAdjustment_reducesStockAndDefaultsBlankReason() {
        User admin = createAdmin();
        Product keyboard = createProduct(6);

        when(productRepository.findById(4L)).thenReturn(Optional.of(keyboard));
        when(stockMovementRepository.save(any(StockMovement.class))).thenAnswer(inv -> inv.getArgument(0));

        StockMovement result = stockMovementService.recordManualMovement(
                4L, MovementType.ADJUSTMENT, -2, "   ", admin
        );

        assertEquals(4, keyboard.getStockQuantity());
        assertEquals(MovementType.ADJUSTMENT, result.getMovementType());
        assertEquals(-2, result.getQuantityDelta());
        assertEquals("ADJUSTMENT", result.getReason());
        verify(productRepository).save(keyboard);
    }

    @Test
    void recordManualMovement_zeroDelta_throwsIllegalArgumentException() {
        User admin = createAdmin();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                stockMovementService.recordManualMovement(4L, MovementType.ADJUSTMENT, 0, "Recount", admin)
        );

        assertTrue(ex.getMessage().contains("cannot be zero"));
        verify(productRepository, never()).save(any());
    }

    @Test
    void recordManualMovement_saleMovementType_throwsIllegalArgumentException() {
        User admin = createAdmin();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                stockMovementService.recordManualMovement(4L, MovementType.SALE, -1, "Manual sale", admin)
        );

        assertTrue(ex.getMessage().contains("only support RESTOCK or ADJUSTMENT"));
        verify(stockMovementRepository, never()).save(any());
    }

    @Test
    void filterMovements_delegatesToExpectedRepositoryQueryByParameters() {
        when(stockMovementRepository.findByProductIdAndMovementTypeOrderByCreatedAtDesc(4L, MovementType.SALE))
                .thenReturn(List.of());
        when(stockMovementRepository.findByProductIdOrderByCreatedAtDesc(4L))
                .thenReturn(List.of());
        when(stockMovementRepository.findByMovementTypeOrderByCreatedAtDesc(MovementType.RESTOCK))
                .thenReturn(List.of());
        when(stockMovementRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of());

        stockMovementService.filter(4L, MovementType.SALE);
        stockMovementService.filter(4L, null);
        stockMovementService.filter(null, MovementType.RESTOCK);
        stockMovementService.filter(null, null);

        verify(stockMovementRepository).findByProductIdAndMovementTypeOrderByCreatedAtDesc(4L, MovementType.SALE);
        verify(stockMovementRepository).findByProductIdOrderByCreatedAtDesc(4L);
        verify(stockMovementRepository).findByMovementTypeOrderByCreatedAtDesc(MovementType.RESTOCK);
        verify(stockMovementRepository).findAllByOrderByCreatedAtDesc();
    }
}