package com.stockflow.erp.controller;

import com.stockflow.erp.model.Category;
import com.stockflow.erp.model.Product;
import com.stockflow.erp.model.Role;
import com.stockflow.erp.model.Sale;
import com.stockflow.erp.model.User;
import com.stockflow.erp.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminCrudAndValidationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private StockMovementRepository stockMovementRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SaleRepository saleRepository;

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void rootUrl_authenticatedUser_redirectsToDashboard() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void loginPage_anonymousAndAuthenticated_behavesCorrectly() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"));

        mockMvc.perform(get("/login").with(user("admin@stockflow.com").roles("ADMIN")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void dashboard_authenticatedAdmin_populatesKpisAndRecentSales() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("dashboard"))
                .andExpect(model().attributeExists(
                        "currentUser", "activeProductsCount", "lowStockProducts",
                        "lowStockCount", "todaySalesCount", "todayRevenue",
                        "totalRevenue", "recentSales"
                ));
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void productSave_validNewProduct_createsProductAndLogsInitialRestock() throws Exception {
        Category computers = categoryRepository.findByNameIgnoreCase("Computers").orElseThrow();
        long initialMovements = stockMovementRepository.count();

        mockMvc.perform(post("/products/save")
                        .param("sku", "net-101")
                        .param("name", "Wi-Fi 6 Enterprise Router")
                        .param("description", "Dual-band gigabit router")
                        .param("category", String.valueOf(computers.getId()))
                        .param("unitPrice", "129.99")
                        .param("stockQuantity", "7")
                        .param("minStockThreshold", "3")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("successMessage"));

        Product created = productRepository.findBySkuIgnoreCase("NET-101").orElseThrow();
        assertEquals("NET-101", created.getSku());
        assertEquals(7, created.getStockQuantity());
        assertEquals(initialMovements + 1, stockMovementRepository.count());
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void productSave_invalidFormData_returnsFormWithValidationErrors() throws Exception {
        mockMvc.perform(post("/products/save")
                        .param("sku", "")
                        .param("name", "")
                        .param("unitPrice", "0.00")
                        .param("stockQuantity", "-1")
                        .param("minStockThreshold", "-2")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("products/form"))
                .andExpect(model().attributeHasFieldErrors(
                        "product", "sku", "name", "category", "unitPrice", "stockQuantity"
                ));
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void productSave_duplicateSku_returnsFormWithErrorMessage() throws Exception {
        Category computers = categoryRepository.findByNameIgnoreCase("Computers").orElseThrow();

        mockMvc.perform(post("/products/save")
                        .param("sku", "LAP-001")
                        .param("name", "Duplicate Laptop")
                        .param("category", String.valueOf(computers.getId()))
                        .param("unitPrice", "500.00")
                        .param("stockQuantity", "5")
                        .param("minStockThreshold", "2")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("products/form"))
                .andExpect(model().attributeExists("errorMessage"));
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void productDeactivateAndActivate_togglesSoftDeleteStatus() throws Exception {
        Product cable = productRepository.findBySkuIgnoreCase("ACC-006").orElseThrow();

        mockMvc.perform(post("/products/deactivate/" + cable.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("successMessage"));
        assertFalse(productRepository.findById(cable.getId()).orElseThrow().isActive());

        mockMvc.perform(post("/products/activate/" + cable.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("successMessage"));
        assertTrue(productRepository.findById(cable.getId()).orElseThrow().isActive());
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void productEdit_nonExistentId_redirectsToProductsWithError() throws Exception {
        mockMvc.perform(get("/products/edit/99999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void categorySaveAndDelete_emptyCategoryLifecycleSucceeds() throws Exception {
        mockMvc.perform(post("/categories/save")
                        .param("name", "Networking")
                        .param("description", "Routers and switches")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/categories"))
                .andExpect(flash().attributeExists("successMessage"));

        Category created = categoryRepository.findByNameIgnoreCase("Networking").orElseThrow();

        mockMvc.perform(post("/categories/delete/" + created.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/categories"))
                .andExpect(flash().attributeExists("successMessage"));

        assertFalse(categoryRepository.existsByNameIgnoreCase("Networking"));
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void categoryDelete_categoryWithProducts_redirectsWithError() throws Exception {
        Category computers = categoryRepository.findByNameIgnoreCase("Computers").orElseThrow();

        mockMvc.perform(post("/categories/delete/" + computers.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/categories"))
                .andExpect(flash().attributeExists("errorMessage"));

        assertTrue(categoryRepository.existsByNameIgnoreCase("Computers"));
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void categorySave_blankName_redirectsWithValidationError() throws Exception {
        mockMvc.perform(post("/categories/save")
                        .param("name", "   ")
                        .param("description", "Blank test")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/categories"))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void userCreate_validNewStaff_persistsUserWithEncodedPassword() throws Exception {
        mockMvc.perform(post("/users/create")
                        .param("fullName", "Elena Morales")
                        .param("email", "elena.test@stockflow.com")
                        .param("password", "secure123")
                        .param("role", "EMPLOYEE")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users"))
                .andExpect(flash().attributeExists("successMessage"));

        User saved = userRepository.findByEmail("elena.test@stockflow.com").orElseThrow();
        assertEquals(Role.EMPLOYEE, saved.getRole());
        assertNotEquals("secure123", saved.getPasswordHash());
        assertTrue(saved.getPasswordHash().startsWith("$2"));
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void userManagement_adminSelfDeactivationAndSelfDemotion_blockedWithError() throws Exception {
        User admin = userRepository.findByEmail("admin@stockflow.com").orElseThrow();

        mockMvc.perform(post("/users/toggle/" + admin.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users"))
                .andExpect(flash().attributeExists("errorMessage"));
        assertTrue(userRepository.findById(admin.getId()).orElseThrow().isActive());

        mockMvc.perform(post("/users/role/" + admin.getId())
                        .param("role", "EMPLOYEE")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users"))
                .andExpect(flash().attributeExists("errorMessage"));
        assertEquals(Role.ADMIN, userRepository.findById(admin.getId()).orElseThrow().getRole());
    }

    @Test
    @WithMockUser(username = "employee@stockflow.com", roles = "EMPLOYEE")
    void saleDetail_existingAndMissingSale_handlesBothCases() throws Exception {
        Sale existingSale = saleRepository.findAll().get(0);

        mockMvc.perform(get("/sales/" + existingSale.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("sales/detail"))
                .andExpect(model().attributeExists("sale"));

        mockMvc.perform(get("/sales/99999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/sales"))
                .andExpect(flash().attributeExists("errorMessage"));
    }
}