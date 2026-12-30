package com.stockflow.erp.service;

import com.stockflow.erp.model.*;
import com.stockflow.erp.repository.ProductRepository;
import com.stockflow.erp.repository.SaleRepository;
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
class SaleServiceTest {

    @Mock
    private SaleRepository saleRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private StockMovementRepository stockMovementRepository;

    @InjectMocks
    private SaleService saleService;

    private User createEmployee() {
        User user = new User("Store Employee", "employee@stockflow.com", "hashed", Role.EMPLOYEE);
        user.setId(2L);
        return user;
    }

    private Product createProduct(Long id, String sku, String name, String price, int stock, boolean active) {
        Category cat = new Category("Peripherals", "Monitors, keyboards, and mice");
        cat.setId(1L);
        Product p = new Product(sku, name, "Test product", cat, new BigDecimal(price), stock, 5);
        p.setId(id);
        p.setActive(active);
        return p;
    }

    @Test
    void recordSale_validMultiLineSale_deductsStockCalculatesTotalAndLogsMovements() {
        User employee = createEmployee();
        Product hub = createProduct(1L, "ACC-005", "USB-C 7-in-1 Hub", "45.00", 5, true);
        Product mouse = createProduct(2L, "MOU-009", "Vertical Ergonomic Mouse", "40.00", 10, true);

        when(productRepository.findById(1L)).thenReturn(Optional.of(hub));
        when(productRepository.findById(2L)).thenReturn(Optional.of(mouse));
        when(saleRepository.save(any(Sale.class))).thenAnswer(inv -> {
            Sale s = inv.getArgument(0);
            s.setId(10L);
            return s;
        });

        Sale result = saleService.recordSale(
                "Tech Solutions S.L.",
                List.of(1L, 2L),
                List.of(2, 1),
                employee
        );

        assertEquals(0, new BigDecimal("130.00").compareTo(result.getTotalAmount()));
        assertEquals("Tech Solutions S.L.", result.getCustomerName());
        assertEquals(2, result.getItems().size());
        assertEquals(3, hub.getStockQuantity());
        assertEquals(9, mouse.getStockQuantity());
        verify(stockMovementRepository, times(2)).save(any(StockMovement.class));
    }

    @Test
    void recordSale_duplicateProductLinesExceedingStock_throwsInsufficientStock() {
        User employee = createEmployee();
        Product keyboard = createProduct(1L, "KEY-004", "Mechanical Keyboard TKL", "79.00", 3, true);

        when(productRepository.findById(1L)).thenReturn(Optional.of(keyboard));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                saleService.recordSale("Client", List.of(1L, 1L), List.of(2, 2), employee)
        );

        assertTrue(ex.getMessage().contains("Insufficient stock"));
        assertEquals(3, keyboard.getStockQuantity());
        verify(saleRepository, never()).save(any());
        verify(stockMovementRepository, never()).save(any());
    }

    @Test
    void recordSale_inactiveProduct_throwsIllegalStateException() {
        User employee = createEmployee();
        Product archived = createProduct(1L, "OLD-001", "Legacy Cable", "10.00", 5, false);

        when(productRepository.findById(1L)).thenReturn(Optional.of(archived));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                saleService.recordSale("Client", List.of(1L), List.of(1), employee)
        );

        assertTrue(ex.getMessage().contains("inactive"));
        verify(saleRepository, never()).save(any());
    }

    @Test
    void recordSale_blankCustomerName_defaultsToWalkInCustomer() {
        User employee = createEmployee();
        Product cable = createProduct(1L, "ACC-006", "HDMI Cable", "14.99", 10, true);

        when(productRepository.findById(1L)).thenReturn(Optional.of(cable));
        when(saleRepository.save(any(Sale.class))).thenAnswer(inv -> {
            Sale s = inv.getArgument(0);
            s.setId(11L);
            return s;
        });

        Sale result = saleService.recordSale("   ", List.of(1L), List.of(1), employee);

        assertEquals("Walk-in Customer", result.getCustomerName());
        assertEquals(9, cable.getStockQuantity());
    }

    @Test
    void recordSale_emptyProductList_throwsIllegalArgumentException() {
        User employee = createEmployee();

        assertThrows(IllegalArgumentException.class, () ->
                saleService.recordSale("Client", List.of(), List.of(), employee)
        );
    }
}