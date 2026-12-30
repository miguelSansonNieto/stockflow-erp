package com.stockflow.erp.service;

import com.stockflow.erp.model.*;
import com.stockflow.erp.repository.ProductRepository;
import com.stockflow.erp.repository.StockMovementRepository;
import com.stockflow.erp.repository.UserRepository;
import com.stockflow.erp.security.CustomUserDetailsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductAndUserServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private StockMovementRepository stockMovementRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private ProductService productService;

    @InjectMocks
    private UserService userService;

    @InjectMocks
    private CustomUserDetailsService customUserDetailsService;

    private Category createCategory(Long id, String name) {
        Category cat = new Category(name, name + " description");
        cat.setId(id);
        return cat;
    }

    private User createAdmin() {
        User admin = new User("Admin Manager", "admin@stockflow.com", "hashed", Role.ADMIN);
        admin.setId(1L);
        return admin;
    }

    @Test
    void saveProduct_newProductWithInitialStock_normalizesSkuAndLogsRestock() {
        User admin = createAdmin();
        Category computers = createCategory(1L, "Computers");
        Product formProduct = new Product(
                "  lap-010  ", "  Ultrabook Pro  ", "Business laptop",
                computers, new BigDecimal("999.00"), 8, 3
        );

        when(productRepository.findBySkuIgnoreCase("LAP-010")).thenReturn(Optional.empty());
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        Product saved = productService.saveProduct(formProduct, admin);

        assertEquals("LAP-010", saved.getSku());
        assertEquals("Ultrabook Pro", saved.getName());
        assertTrue(saved.isActive());
        verify(stockMovementRepository, times(1)).save(any(StockMovement.class));
    }

    @Test
    void saveProduct_duplicateSku_throwsIllegalArgumentException() {
        User admin = createAdmin();
        Category computers = createCategory(1L, "Computers");

        Product existing = new Product(
                "LAP-001", "ProBook 15", "Existing laptop",
                computers, new BigDecimal("899.99"), 12, 4
        );
        existing.setId(1L);

        Product duplicate = new Product(
                "lap-001", "Another Laptop", "Duplicate SKU",
                computers, new BigDecimal("750.00"), 5, 2
        );

        when(productRepository.findBySkuIgnoreCase("LAP-001")).thenReturn(Optional.of(existing));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                productService.saveProduct(duplicate, admin)
        );

        assertTrue(ex.getMessage().contains("already exists"));
        verify(productRepository, never()).save(any());
    }

    @Test
    void saveProduct_editExistingProduct_preservesCurrentStockQuantity() {
        User admin = createAdmin();
        Category computers = createCategory(1L, "Computers");

        Product existing = new Product(
                "LAP-001", "ProBook 15", "Old description",
                computers, new BigDecimal("899.99"), 12, 4
        );
        existing.setId(5L);

        Product editForm = new Product(
                "lap-001", "ProBook 15 Updated", "New description",
                computers, new BigDecimal("949.99"), 999, 6
        );
        editForm.setId(5L);

        when(productRepository.findBySkuIgnoreCase("LAP-001")).thenReturn(Optional.of(existing));
        when(productRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        Product updated = productService.saveProduct(editForm, admin);

        assertEquals(12, updated.getStockQuantity());
        assertEquals(0, new BigDecimal("949.99").compareTo(updated.getUnitPrice()));
        assertEquals("ProBook 15 Updated", updated.getName());
        assertEquals(6, updated.getMinStockThreshold());
        verify(stockMovementRepository, never()).save(any());
    }

    @Test
    void searchProducts_filtersByKeywordAndCategory() {
        Category computers = createCategory(1L, "Computers");
        Category peripherals = createCategory(2L, "Peripherals");

        Product laptop = new Product("LAP-001", "ProBook Laptop", "Desc", computers, new BigDecimal("899.99"), 10, 4);
        Product mouse = new Product("MOU-003", "Ergo Mouse", "Desc", peripherals, new BigDecimal("39.90"), 20, 5);
        Product keyboard = new Product("KEY-004", "Mechanical Keyboard", "Desc", peripherals, new BigDecimal("79.00"), 3, 5);

        when(productRepository.findByActiveTrueOrderByNameAsc()).thenReturn(List.of(laptop, mouse, keyboard));

        List<Product> results = productService.search("key", 2L, false);

        assertEquals(1, results.size());
        assertEquals("KEY-004", results.get(0).getSku());
    }

    @Test
    void setActive_softDeletesProductWithoutDeletingRecord() {
        Category accessories = createCategory(3L, "Accessories");
        Product cable = new Product("ACC-006", "HDMI Cable", "2m", accessories, new BigDecimal("14.99"), 30, 10);
        cable.setId(6L);

        when(productRepository.findById(6L)).thenReturn(Optional.of(cable));

        productService.setActive(6L, false);

        assertFalse(cable.isActive());
        verify(productRepository).save(cable);
    }

    @Test
    void createUser_validData_normalizesEmailAndEncodesPassword() {
        when(userRepository.existsByEmail("ana.lopez@stockflow.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("$2a$10$encodedHash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User created = userService.createUser("  Ana Lopez  ", "  Ana.Lopez@StockFlow.com ", "secret123", Role.EMPLOYEE);

        assertEquals("Ana Lopez", created.getFullName());
        assertEquals("ana.lopez@stockflow.com", created.getEmail());
        assertEquals("$2a$10$encodedHash", created.getPasswordHash());
        assertEquals(Role.EMPLOYEE, created.getRole());
        assertTrue(created.isActive());
    }

    @Test
    void createUser_duplicateEmailOrShortPassword_throwsIllegalArgumentException() {
        when(userRepository.existsByEmail("admin@stockflow.com")).thenReturn(true);
        IllegalArgumentException dupEx = assertThrows(IllegalArgumentException.class, () ->
                userService.createUser("Dup", "admin@stockflow.com", "validPass1", Role.EMPLOYEE)
        );
        assertTrue(dupEx.getMessage().contains("already exists"));

        when(userRepository.existsByEmail("short@stockflow.com")).thenReturn(false);
        IllegalArgumentException shortEx = assertThrows(IllegalArgumentException.class, () ->
                userService.createUser("Short", "short@stockflow.com", "12345", Role.EMPLOYEE)
        );
        assertTrue(shortEx.getMessage().contains("at least 6 characters"));
    }

    @Test
    void updateRole_adminSelfDemotion_throwsIllegalStateException() {
        User admin = createAdmin();
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                userService.updateRole(1L, Role.EMPLOYEE, "admin@stockflow.com")
        );

        assertTrue(ex.getMessage().contains("cannot remove your own ADMIN role"));
        assertEquals(Role.ADMIN, admin.getRole());
        verify(userRepository, never()).save(any());
    }

    @Test
    void loadUserByUsername_activeAndDisabledUsers_returnsExpectedUserDetails() {
        User activeUser = new User("Store Employee", "employee@stockflow.com", "$2a$hash", Role.EMPLOYEE);
        activeUser.setActive(true);

        User disabledUser = new User("Blocked User", "blocked@stockflow.com", "$2a$hash", Role.EMPLOYEE);
        disabledUser.setActive(false);

        when(userRepository.findByEmail("employee@stockflow.com")).thenReturn(Optional.of(activeUser));
        when(userRepository.findByEmail("blocked@stockflow.com")).thenReturn(Optional.of(disabledUser));

        UserDetails activeDetails = customUserDetailsService.loadUserByUsername("employee@stockflow.com");
        UserDetails disabledDetails = customUserDetailsService.loadUserByUsername("blocked@stockflow.com");

        assertTrue(activeDetails.isEnabled());
        assertTrue(activeDetails.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_EMPLOYEE")));
        assertFalse(disabledDetails.isEnabled());
    }

    @Test
    void loadUserByUsername_unknownEmail_throwsUsernameNotFoundException() {
        when(userRepository.findByEmail("ghost@stockflow.com")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () ->
                customUserDetailsService.loadUserByUsername("ghost@stockflow.com")
        );
    }
}