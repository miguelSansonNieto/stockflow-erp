package com.stockflow.erp.service;

import com.stockflow.erp.model.*;
import com.stockflow.erp.repository.ProductRepository;
import com.stockflow.erp.repository.SaleRepository;
import com.stockflow.erp.repository.StockMovementRepository;
import com.stockflow.erp.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RevenueAndPrecisionServiceTest {

    @Mock
    private SaleRepository saleRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private StockMovementRepository stockMovementRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private SaleService saleService;

    @InjectMocks
    private ProductService productService;

    @InjectMocks
    private UserService userService;

    private User createEmployee() {
        User employee = new User("Store Employee", "employee@stockflow.com", "hashed", Role.EMPLOYEE);
        employee.setId(2L);
        return employee;
    }

    private Sale createSaleWithTotal(User user, String amount) {
        Sale sale = new Sale(user, "Test Customer");
        sale.setTotalAmount(new BigDecimal(amount));
        return sale;
    }

    @Test
    void calculateTotalRevenue_sumsMultipleSalesWithExactBigDecimalPrecision() {
        User employee = createEmployee();
        Sale s1 = createSaleWithTotal(employee, "19.99");
        Sale s2 = createSaleWithTotal(employee, "0.10");
        Sale s3 = createSaleWithTotal(employee, "0.20");

        when(saleRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(s1, s2, s3));

        BigDecimal total = saleService.calculateTotalRevenue();

        assertEquals(0, new BigDecimal("20.29").compareTo(total));
    }

    @Test
    void calculateTodayRevenue_whenNoSalesToday_returnsZero() {
        when(saleRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(
                any(LocalDateTime.class), any(LocalDateTime.class)
        )).thenReturn(List.of());

        BigDecimal todayRevenue = saleService.calculateTodayRevenue();

        assertEquals(0, BigDecimal.ZERO.compareTo(todayRevenue));
    }

    @Test
    void calculateTodayRevenue_sumsOnlyTodaySales() {
        User employee = createEmployee();
        Sale s1 = createSaleWithTotal(employee, "149.95");
        Sale s2 = createSaleWithTotal(employee, "50.05");

        when(saleRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(
                any(LocalDateTime.class), any(LocalDateTime.class)
        )).thenReturn(List.of(s1, s2));

        BigDecimal todayRevenue = saleService.calculateTodayRevenue();

        assertEquals(0, new BigDecimal("200.00").compareTo(todayRevenue));
    }

    @Test
    void recordSale_duplicateValidProductLines_mergesQuantitiesAndCalculatesSubtotal() {
        User employee = createEmployee();
        Category accessories = new Category("Accessories", "Cables and adapters");
        accessories.setId(3L);
        Product cable = new Product("ACC-006", "HDMI Cable", "2m", accessories, new BigDecimal("19.99"), 10, 2);
        cable.setId(6L);

        when(productRepository.findById(6L)).thenReturn(Optional.of(cable));
        when(saleRepository.save(any(Sale.class))).thenAnswer(inv -> {
            Sale s = inv.getArgument(0);
            s.setId(25L);
            return s;
        });

        Sale result = saleService.recordSale("Merged Client", List.of(6L, 6L), List.of(2, 3), employee);

        assertEquals(1, result.getItems().size());
        assertEquals(5, result.getItems().get(0).getQuantity());
        assertEquals(0, new BigDecimal("99.95").compareTo(result.getTotalAmount()));
        assertEquals(5, cable.getStockQuantity());
        verify(stockMovementRepository, times(1)).save(any(StockMovement.class));
    }

    @Test
    void recordSale_allZeroOrNegativeQuantities_throwsIllegalArgumentException() {
        User employee = createEmployee();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                saleService.recordSale("Client", List.of(1L, 2L), List.of(0, -1), employee)
        );

        assertTrue(ex.getMessage().contains("quantity greater than 0"));
        verify(saleRepository, never()).save(any());
    }

    @Test
    void recordSale_mismatchedProductAndQuantityLists_throwsIllegalArgumentException() {
        User employee = createEmployee();

        assertThrows(IllegalArgumentException.class, () ->
                saleService.recordSale("Client", List.of(1L, 2L), List.of(1), employee)
        );
    }

    @Test
    void searchProducts_includeInactiveTrue_returnsActiveAndArchivedProducts() {
        Category cat = new Category("Accessories", "Desc");
        cat.setId(1L);
        Product active = new Product("ACC-001", "Active Cable", "Desc", cat, new BigDecimal("10.00"), 5, 2);
        Product inactive = new Product("ACC-002", "Archived Cable", "Desc", cat, new BigDecimal("12.00"), 0, 2);
        inactive.setActive(false);

        when(productRepository.findAll(any(Sort.class))).thenReturn(List.of(active, inactive));

        List<Product> results = productService.search("cable", null, true);

        assertEquals(2, results.size());
        verify(productRepository).findAll(any(Sort.class));
        verify(productRepository, never()).findByActiveTrueOrderByNameAsc();
    }

    @Test
    void saveProduct_newProductWithZeroInitialStock_doesNotLogStockMovement() {
        User admin = new User("Admin Manager", "admin@stockflow.com", "hashed", Role.ADMIN);
        Category cat = new Category("Accessories", "Desc");
        cat.setId(1L);
        Product emptyNew = new Product("acc-099", "Preorder Dock", "Desc", cat, new BigDecimal("89.00"), 0, 3);

        when(productRepository.findBySkuIgnoreCase("ACC-099")).thenReturn(Optional.empty());
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        Product saved = productService.saveProduct(emptyNew, admin);

        assertEquals("ACC-099", saved.getSku());
        verify(stockMovementRepository, never()).save(any());
    }

    @Test
    void userToggleActive_otherUserAccount_flipsActiveStatusAndSaves() {
        User employee = createEmployee();
        when(userRepository.findById(2L)).thenReturn(Optional.of(employee));

        userService.toggleActive(2L, "admin@stockflow.com");

        assertFalse(employee.isActive());
        verify(userRepository).save(employee);
    }

    @Test
    void userUpdateRole_promotesEmployeeToAdmin_updatesRoleAndSaves() {
        User employee = createEmployee();
        when(userRepository.findById(2L)).thenReturn(Optional.of(employee));

        userService.updateRole(2L, Role.ADMIN, "admin@stockflow.com");

        assertEquals(Role.ADMIN, employee.getRole());
        verify(userRepository).save(employee);
    }
}