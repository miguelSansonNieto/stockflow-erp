package com.stockflow.erp.controller;

import com.stockflow.erp.model.Product;
import com.stockflow.erp.repository.ProductRepository;
import com.stockflow.erp.repository.SaleRepository;
import com.stockflow.erp.repository.StockMovementRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class EndToEndUseCaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private StockMovementRepository stockMovementRepository;

    @Test
    void login_validSeededAdminCredentials_redirectsToDashboard() throws Exception {
        mockMvc.perform(post("/login")
                        .param("email", "admin@stockflow.com")
                        .param("password", "admin123")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void login_invalidPassword_redirectsToLoginWithError() throws Exception {
        mockMvc.perform(post("/login")
                        .param("email", "admin@stockflow.com")
                        .param("password", "wrongpassword")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"));
    }

    @Test
    @WithMockUser(username = "employee@stockflow.com", roles = "EMPLOYEE")
    void employeeAccessToAdminProductRoutes_returns403Forbidden() throws Exception {
        mockMvc.perform(get("/products/new"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/products/edit/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "employee@stockflow.com", roles = "EMPLOYEE")
    void authenticatedEmployee_canRenderCoreOperationalViews() throws Exception {
        mockMvc.perform(get("/dashboard")).andExpect(status().isOk());
        mockMvc.perform(get("/stock")).andExpect(status().isOk());
        mockMvc.perform(get("/sales")).andExpect(status().isOk());
        mockMvc.perform(get("/sales/new")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void postStockAdjust_validRestock_updatesInventoryAndLogsMovement() throws Exception {
        Product cable = productRepository.findBySkuIgnoreCase("ACC-006").orElseThrow();
        int initialStock = cable.getStockQuantity();
        long initialMovements = stockMovementRepository.count();

        mockMvc.perform(post("/stock/adjust")
                        .param("productId", String.valueOf(cable.getId()))
                        .param("type", "RESTOCK")
                        .param("quantityDelta", "5")
                        .param("reason", "Integration test delivery")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/stock"))
                .andExpect(flash().attributeExists("successMessage"));

        Product updated = productRepository.findById(cable.getId()).orElseThrow();
        assertEquals(initialStock + 5, updated.getStockQuantity());
        assertEquals(initialMovements + 1, stockMovementRepository.count());
    }

    @Test
    @WithMockUser(username = "admin@stockflow.com", roles = "ADMIN")
    void postStockAdjust_negativeResult_rejectsAndPreservesStock() throws Exception {
        Product keyboard = productRepository.findBySkuIgnoreCase("KEY-004").orElseThrow();
        int initialStock = keyboard.getStockQuantity();
        long initialMovements = stockMovementRepository.count();

        mockMvc.perform(post("/stock/adjust")
                        .param("productId", String.valueOf(keyboard.getId()))
                        .param("type", "ADJUSTMENT")
                        .param("quantityDelta", String.valueOf(-(initialStock + 10)))
                        .param("reason", "Invalid negative check")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/stock"))
                .andExpect(flash().attributeExists("errorMessage"));

        Product unchanged = productRepository.findById(keyboard.getId()).orElseThrow();
        assertEquals(initialStock, unchanged.getStockQuantity());
        assertEquals(initialMovements, stockMovementRepository.count());
    }

    @Test
    @WithMockUser(username = "employee@stockflow.com", roles = "EMPLOYEE")
    void postSaleCreate_validSale_deductsStockAndRedirectsToReceipt() throws Exception {
        Product mouse = productRepository.findBySkuIgnoreCase("MOU-003").orElseThrow();
        int initialStock = mouse.getStockQuantity();
        long initialSales = saleRepository.count();

        mockMvc.perform(post("/sales/create")
                        .param("customerName", "Integration Client")
                        .param("productId", String.valueOf(mouse.getId()))
                        .param("quantity", "2")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/sales/*"))
                .andExpect(flash().attributeExists("successMessage"));

        Product updated = productRepository.findById(mouse.getId()).orElseThrow();
        assertEquals(initialStock - 2, updated.getStockQuantity());
        assertEquals(initialSales + 1, saleRepository.count());
    }

    @Test
    @WithMockUser(username = "employee@stockflow.com", roles = "EMPLOYEE")
    void postSaleCreate_oversellingAcrossDuplicateLines_rollsBackAndShowsError() throws Exception {
        Product keyboard = productRepository.findBySkuIgnoreCase("KEY-004").orElseThrow();
        int initialStock = keyboard.getStockQuantity();
        long initialSales = saleRepository.count();

        mockMvc.perform(post("/sales/create")
                        .param("customerName", "Oversell Attempt")
                        .param("productId", String.valueOf(keyboard.getId()), String.valueOf(keyboard.getId()))
                        .param("quantity", String.valueOf(initialStock), "2")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/sales/new"))
                .andExpect(flash().attributeExists("errorMessage"));

        Product unchanged = productRepository.findById(keyboard.getId()).orElseThrow();
        assertEquals(initialStock, unchanged.getStockQuantity());
        assertEquals(initialSales, saleRepository.count());
    }
}