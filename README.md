# StockFlow ERP

**StockFlow ERP** is a lightweight, web-based inventory and sales management system designed for small and medium-sized retail and wholesale businesses (developed as a software engineering project for the *NordicTech Retail* scenario). It centralizes product catalogs, category organization, real-time stock alerts, immutable inventory audit logs, point-of-sale transactions, and role-based staff management.

---

## Features

- **Role-Based Access Control (RBAC):** Secure login powered by Spring Security with BCrypt password hashing and two roles (`ADMIN` and `EMPLOYEE`). Protected routes enforce server-side authorization (`403 Forbidden` for unauthorized access).
- **Dashboard (`/dashboard`):** Displays live KPIs (active products, low-stock alerts, today's revenue, total revenue), low-stock/out-of-stock alert tables, and recent sales.
- **Product Catalog (`/products`):** Search by SKU or name, filter by category, view stock status badges (`In Stock`, `Low Stock`, `Out of Stock`), and manage soft-delete archiving/reactivation (`ADMIN` only). Stock quantities are locked during product edits so all stock changes remain auditable.
- **Categories (`/categories` — `ADMIN` only):** Full CRUD with duplicate-name validation and deletion protection when products are still assigned.
- **Stock Movements (`/stock`):** Immutable audit trail of all inventory changes (`RESTOCK`, `ADJUSTMENT`, `SALE`). Supports manual restocks and positive/negative adjustments while blocking negative stock levels, with filters by product and movement type.
- **Sales & POS (`/sales`):** Multi-line transaction form with real-time client-side subtotal/total calculation and triple stock validation (hides zero-stock items, enforces HTML `max` quantity per line, and validates combined stock transactionally on the server). Generates printable receipts (`/sales/{id}`) preserving the frozen unit price at sale (`unit_price_at_sale`).
- **Staff & Users (`/users` — `ADMIN` only):** Create new accounts, assign roles, and activate/deactivate users, with self-protection preventing an administrator from deactivating or demoting their own account.

---

## Tech Stack

- **Language:** Java 17+ *(tested on Java 21)*
- **Framework:** Spring Boot 3.4.1 (Spring MVC, Spring Data JPA, Spring Security, Jakarta Validation)
- **Templating & UI:** Thymeleaf (`thymeleaf-extras-springsecurity6`), Bootstrap 5.3.3, Bootstrap Icons 1.11.3, custom CSS
- **Database:** H2 Database (file-based persistent storage via Hibernate ORM 6.6)
- **Build Tool:** Apache Maven (bundled via Maven Wrapper `mvnw` / `mvnw.cmd`)

> **Note:** Bootstrap CSS/JS and Bootstrap Icons are loaded via CDN, so an active internet connection is recommended to render styling and icons correctly.

---

## Prerequisites

- **Java JDK 17** or newer installed and available on your `PATH` (verify with `java -version`).
- No separate database server or global Maven installation is required — H2 is embedded and Maven Wrapper is included in the repository.

---

## Quick Start (Development Mode)

### 1. Clone the repository

```bash
git clone https://github.com/miguelSansonNieto/stockflow-erp.git
cd stockflow-erp
```

### 2. Run the application

**Windows (PowerShell / CMD):**
```powershell
.\mvnw.cmd spring-boot:run
```

**macOS / Linux:**
```bash
chmod +x mvnw
./mvnw spring-boot:run
```

Wait until the console logs `Started ErpApplication`, then open your browser at:

- **Application URL:** `http://localhost:8080` *(redirects automatically to `/login`)*

---

## Build & Release (Deployment Mode)

To package the application as a standalone executable JAR:

**Windows (PowerShell / CMD):**
```powershell
.\mvnw.cmd clean package -DskipTests
java -jar target/erp-0.0.1-SNAPSHOT.jar
```

**macOS / Linux:**
```bash
./mvnw clean package -DskipTests
java -jar target/erp-0.0.1-SNAPSHOT.jar
```

Stop the running server at any time with `Ctrl + C`.

---

## Demo Accounts

When started against an empty database, `DataSeeder` automatically populates sample categories, products, an initial sale, stock movements, and two default accounts:

| Role | Email | Password | Permissions |
| :--- | :--- | :--- | :--- |
| **ADMIN** | `admin@stockflow.com` | `admin123` | Full access to all modules, catalog management, categories, and user administration |
| **EMPLOYEE** | `employee@stockflow.com` | `emp123` | Read-only catalog, dashboard, stock movements, and sales recording |

---

## Configuration & Database

Main settings are located in `src/main/resources/application.properties`:

- **Server Port:** `8080`
- **Session Timeout:** `30m`
- **Database File:** `./data/stockflowdb` (auto-created on first run)
- **Schema Management:** `spring.jpa.hibernate.ddl-auto=update`

### H2 Web Console (Inspection / Debugging)

While the app is running, you can inspect the relational tables at:

- **URL:** `http://localhost:8080/h2-console`
- **JDBC URL:** `jdbc:h2:file:./data/stockflowdb`
- **User Name:** `sa`
- **Password:** *(leave blank)*

### Resetting Sample Data

To wipe your test transactions and restore the initial seeded dataset:
1. Stop the application (`Ctrl + C`).
2. Delete the local `data/` folder in the project root.
3. Start the application again — H2 and `DataSeeder` will recreate everything automatically.

---

## Project Structure

```text
stockflow-erp/
├── pom.xml
├── mvnw / mvnw.cmd
└── src/main/
    ├── java/com/stockflow/erp/
    │   ├── ErpApplication.java
    │   ├── config/          # DataSeeder (initial demo data)
    │   ├── controller/      # MVC controllers (Auth, Dashboard, Product, Category, Stock, Sale, User)
    │   ├── model/           # JPA entities & enums (User, Role, Category, Product, Sale, SaleItem, StockMovement, MovementType)
    │   ├── repository/      # Spring Data JPA repositories
    │   ├── security/        # SecurityConfig (RBAC/BCrypt) & CustomUserDetailsService
    │   └── service/         # Business logic & transactional rules
    └── resources/
        ├── application.properties
        ├── static/css/      # style.css
        └── templates/       # Thymeleaf views (login, dashboard, fragments, products, categories, stock, sales, users)
```

---

## Troubleshooting

- **Port `8080` already in use:** Stop any previous instance or run with another port, e.g. `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"`.
- **Template not found after moving HTML files:** Run a clean build using `.\mvnw.cmd clean spring-boot:run`.
- **Cannot log in with a demo account:** Confirm the account has not been deactivated or had its role modified in `/users`, or reset the local `data/` folder as described above.

---

## Security Note

This project uses file-based H2 storage and exposes `/h2-console` with CSRF disabled on that endpoint for local development and evaluation convenience. For a real production deployment, disable the H2 console, migrate to a production DBMS (e.g., PostgreSQL), configure HTTPS, and replace demo credentials immediately.