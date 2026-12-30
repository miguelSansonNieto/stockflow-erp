package com.stockflow.erp.repository;

import com.stockflow.erp.model.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class RepositoryPersistenceTest {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private SaleItemRepository saleItemRepository;

    @Autowired
    private StockMovementRepository stockMovementRepository;

    @Autowired
    private EntityManager entityManager;

    private Category persistCategory(String name) {
        return categoryRepository.save(new Category(name, name + " category"));
    }

    private User persistUser(String email, Role role) {
        return userRepository.save(new User("Test User", email, "$2a$10$dummyhash", role));
    }

    @Test
    void findLowStockProducts_returnsOnlyActiveItemsAtOrBelowThresholdOrderedByStock() {
        Category peripherals = persistCategory("Peripherals");

        Product healthy = new Product("MOU-100", "Healthy Mouse", "Desc", peripherals, new BigDecimal("25.00"), 20, 5);
        Product low = new Product("KEY-101", "Low Keyboard", "Desc", peripherals, new BigDecimal("79.00"), 3, 5);
        Product out = new Product("HUB-102", "Out Hub", "Desc", peripherals, new BigDecimal("45.00"), 0, 5);
        Product inactiveOut = new Product("OLD-103", "Inactive Hub", "Desc", peripherals, new BigDecimal("19.00"), 0, 5);
        inactiveOut.setActive(false);

        productRepository.saveAll(List.of(healthy, low, out, inactiveOut));

        List<Product> alerts = productRepository.findLowStockProducts();

        assertEquals(2, alerts.size());
        assertEquals("HUB-102", alerts.get(0).getSku());
        assertEquals("KEY-101", alerts.get(1).getSku());
    }

    @Test
    void findAvailableForSale_excludesZeroStockAndInactiveProducts() {
        Category accessories = persistCategory("Accessories");

        Product zeta = new Product("ACC-201", "Zeta Cable", "Desc", accessories, new BigDecimal("12.00"), 10, 2);
        Product alpha = new Product("ACC-202", "Alpha Adapter", "Desc", accessories, new BigDecimal("35.00"), 4, 2);
        Product outOfStock = new Product("ACC-203", "Empty Hub", "Desc", accessories, new BigDecimal("45.00"), 0, 2);
        Product inactive = new Product("ACC-204", "Archived Dock", "Desc", accessories, new BigDecimal("99.00"), 8, 2);
        inactive.setActive(false);

        productRepository.saveAll(List.of(zeta, alpha, outOfStock, inactive));

        List<Product> available = productRepository.findByActiveTrueAndStockQuantityGreaterThanOrderByNameAsc(0);

        assertEquals(2, available.size());
        assertEquals("Alpha Adapter", available.get(0).getName());
        assertEquals("Zeta Cable", available.get(1).getName());
    }

    @Test
    void findBySkuIgnoreCaseAndCountByCategory_returnAccurateMatches() {
        Category computers = persistCategory("Computers");
        productRepository.save(new Product("LAP-500", "Workstation Laptop", "Desc", computers, new BigDecimal("1200.00"), 6, 2));

        Optional<Product> found = productRepository.findBySkuIgnoreCase("lap-500");

        assertTrue(found.isPresent());
        assertEquals("Workstation Laptop", found.get().getName());
        assertEquals(1L, productRepository.countByCategoryId(computers.getId()));
    }

    @Test
    void saleCascadePersistence_freezesHistoricalUnitPriceAfterCatalogPriceUpdate() {
        Category computers = persistCategory("Computers");
        User employee = persistUser("seller@stockflow.com", Role.EMPLOYEE);
        Product laptop = productRepository.save(
                new Product("LAP-900", "ProBook 15", "Desc", computers, new BigDecimal("899.99"), 10, 3)
        );

        Sale sale = new Sale(employee, "NordicTech Client");
        SaleItem item = new SaleItem(laptop, 2, laptop.getUnitPrice());
        sale.addItem(item);
        sale.setTotalAmount(item.getSubtotal());
        Sale savedSale = saleRepository.save(sale);

        laptop.setUnitPrice(new BigDecimal("999.99"));
        productRepository.save(laptop);

        entityManager.flush();
        entityManager.clear();

        Sale reloadedSale = saleRepository.findById(savedSale.getId()).orElseThrow();
        Product reloadedProduct = productRepository.findById(laptop.getId()).orElseThrow();

        assertEquals(1, reloadedSale.getItems().size());
        assertEquals(0, new BigDecimal("899.99").compareTo(reloadedSale.getItems().get(0).getUnitPriceAtSale()));
        assertEquals(0, new BigDecimal("1799.98").compareTo(reloadedSale.getTotalAmount()));
        assertEquals(0, new BigDecimal("999.99").compareTo(reloadedProduct.getUnitPrice()));
        assertTrue(saleItemRepository.existsByProductId(laptop.getId()));
    }

    @Test
    void stockMovementRepository_filtersByProductAndMovementType() {
        Category accessories = persistCategory("Accessories");
        User admin = persistUser("audit@stockflow.com", Role.ADMIN);
        Product hub = productRepository.save(new Product("ACC-301", "USB Hub", "Desc", accessories, new BigDecimal("40.00"), 10, 3));
        Product cable = productRepository.save(new Product("ACC-302", "HDMI Cable", "Desc", accessories, new BigDecimal("15.00"), 20, 5));

        stockMovementRepository.save(new StockMovement(hub, admin, MovementType.RESTOCK, 10, "Initial delivery"));
        stockMovementRepository.save(new StockMovement(hub, admin, MovementType.SALE, -2, "Sale #1"));
        stockMovementRepository.save(new StockMovement(cable, admin, MovementType.RESTOCK, 20, "Initial delivery"));

        List<StockMovement> hubSales = stockMovementRepository
                .findByProductIdAndMovementTypeOrderByCreatedAtDesc(hub.getId(), MovementType.SALE);
        List<StockMovement> allRestocks = stockMovementRepository
                .findByMovementTypeOrderByCreatedAtDesc(MovementType.RESTOCK);

        assertEquals(1, hubSales.size());
        assertEquals(-2, hubSales.get(0).getQuantityDelta());
        assertEquals(2, allRestocks.size());
    }
}