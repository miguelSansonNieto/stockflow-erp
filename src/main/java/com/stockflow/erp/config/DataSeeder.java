package com.stockflow.erp.config;

import com.stockflow.erp.model.*;
import com.stockflow.erp.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final SaleRepository saleRepository;
    private final StockMovementRepository stockMovementRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(UserRepository userRepository,
                      CategoryRepository categoryRepository,
                      ProductRepository productRepository,
                      SaleRepository saleRepository,
                      StockMovementRepository stockMovementRepository,
                      PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.saleRepository = saleRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        // 1. Usuarios iniciales (contraseñas cifradas con BCrypt)
        User admin = userRepository.save(new User(
                "Admin Manager",
                "admin@stockflow.com",
                passwordEncoder.encode("admin123"),
                Role.ADMIN
        ));
        User employee = userRepository.save(new User(
                "Store Employee",
                "employee@stockflow.com",
                passwordEncoder.encode("emp123"),
                Role.EMPLOYEE
        ));

        // 2. Categorías
        Category computers = categoryRepository.save(new Category("Computers", "Laptops and desktop workstations"));
        Category peripherals = categoryRepository.save(new Category("Peripherals", "Monitors, keyboards, and mice"));
        Category accessories = categoryRepository.save(new Category("Accessories", "Cables, hubs, and desk accessories"));

        // 3. Productos (variedad de estados: IN_STOCK, LOW_STOCK, OUT_OF_STOCK)
        Product laptop = productRepository.save(new Product(
                "LAP-001", "ProBook 15 Laptop", "15.6-inch business laptop, 16GB RAM, 512GB SSD",
                computers, new BigDecimal("899.99"), 12, 4
        ));
        Product monitor = productRepository.save(new Product(
                "MON-002", "UltraSharp 27\" 4K Monitor", "IPS 4K UHD monitor with USB-C hub",
                peripherals, new BigDecimal("349.50"), 4, 5
        ));
        Product mouse = productRepository.save(new Product(
                "MOU-003", "Ergo Wireless Mouse", "Bluetooth optical ergonomic mouse",
                peripherals, new BigDecimal("39.90"), 25, 8
        ));
        Product keyboard = productRepository.save(new Product(
                "KEY-004", "Mechanical Keyboard TKL", "Compact tactile mechanical keyboard",
                peripherals, new BigDecimal("79.00"), 3, 5
        ));
        productRepository.save(new Product(
                "ACC-005", "USB-C 7-in-1 Hub", "HDMI, Ethernet, and USB 3.0 multiport adapter",
                accessories, new BigDecimal("45.00"), 0, 5
        ));
        Product cable = productRepository.save(new Product(
                "ACC-006", "HDMI 2.1 Braided Cable 2m", "High-speed 4K/8K braided cable",
                accessories, new BigDecimal("14.99"), 30, 10
        ));

        // 4. Movimientos iniciales de stock (auditoría)
        stockMovementRepository.save(new StockMovement(laptop, admin, MovementType.RESTOCK, 12, "Initial inventory load"));
        stockMovementRepository.save(new StockMovement(monitor, admin, MovementType.RESTOCK, 5, "Initial inventory load"));
        stockMovementRepository.save(new StockMovement(mouse, admin, MovementType.RESTOCK, 27, "Initial inventory load"));
        stockMovementRepository.save(new StockMovement(keyboard, admin, MovementType.RESTOCK, 3, "Initial inventory load"));
        stockMovementRepository.save(new StockMovement(cable, admin, MovementType.RESTOCK, 30, "Initial inventory load"));

        // 5. Venta de ejemplo (1 monitor + 2 ratones)
        Sale sampleSale = new Sale(employee, "Acme Retail Client");
        SaleItem item1 = new SaleItem(monitor, 1, monitor.getUnitPrice());
        SaleItem item2 = new SaleItem(mouse, 2, mouse.getUnitPrice());
        sampleSale.addItem(item1);
        sampleSale.addItem(item2);
        sampleSale.setTotalAmount(item1.getSubtotal().add(item2.getSubtotal()));
        saleRepository.save(sampleSale);

        stockMovementRepository.save(new StockMovement(monitor, employee, MovementType.SALE, -1, "Sample sale #1"));
        stockMovementRepository.save(new StockMovement(mouse, employee, MovementType.SALE, -2, "Sample sale #1"));
    }
}