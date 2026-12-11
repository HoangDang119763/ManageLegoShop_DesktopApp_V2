# LEGO Shop Management System

A full-featured desktop management application for LEGO retail operations, built with **Java 25**, **JavaFX 25**, **Spring Boot 3.5**, and **PostgreSQL 17**. The system centralizes inventory, Point-of-Sale (POS), purchasing, customers, suppliers, employees, promotions, dynamic role-based access control (RBAC), Excel/PDF reporting, and business analytics in a unified desktop client.

> Designed with a focus on **maintainable layered architecture**, **reusable UI components**, **database integrity**, **high-volume batch processing**, and **frictionless client deployment**.

---

## Key Features

### Operations & Workflows
- **Point of Sale (POS) & Invoice Management:** Visual product grid with search/category/price filters, real-time stock validation, discount calculation, master-detail invoice view, and per-row Vietnamese Unicode **PDF invoice export** (iText).
- **Purchasing & Inventory Management:** Draft-to-approval import workflow with supplier selection, cost & profit-margin tracking, automatic stock/price updates, and state-aware row actions (hide approve/delete when backend rules disallow them).
- **Master Data Management:** Full CRUD for Products, Categories, Customers, Suppliers, Discounts, Employees, Departments, Positions, and Roles.
- **Business Analytics Dashboard:** Interactive 6-tab statistics view (KPI cards + charts) covering revenue timelines, product revenue, category revenue, supplier import costs, and employee performance.

### UX & Reusable UI Engineering
- **Unified Design System (`theme.css`):** Consistent Teal brand palette, card layouts, pill status badges, unified loading overlays, and responsive modals across all screens.
- **Custom Reusable JavaFX Components:**
  - `FilterPopoverButton`: Scrollable multi-criteria filter popovers across all 9 management modules (e.g., stock levels & low-stock alerts, price/salary/total ranges, date pickers, birth-month lookup, unused-category detection, DB-level sorting).
  - `SearchableDropdown`: Filterable dropdowns supporting both in-memory lists and **DB-paged infinite scroll** (20 records/page with loaded/total indicator) to handle large datasets without UI overflow.
  - `PaginationController`: Web-style pagination with fixed page slots, jump-to-page input, total pages display, and dynamic page-size selector (`Auto`, `10`, `20`, `50`).
  - `RowActionCell` & `StatusBadgeCell`: Permission- and business-state-aware icon actions per table row.
- **Non-Blocking UI:** Background task runner (`FxTaskRunner` / `TaskUtil`) with shared `LoadingOverlay` keeps the JavaFX thread responsive during queries, imports, and PDF generation.

### Security & Data Engineering
- **Authentication & Dynamic RBAC:** BCrypt password hashing, configurable session TTL, forced re-login support, and a matrix-style role-permission editor enforcing view-before-write dependency rules.
- **High-Volume Batch Excel Processing:** Template generation, batch import, and export via Apache POI across **6 modules** (Products, Categories, Employees, Customers, Suppliers, Discounts) with interactive save/open file dialogs — tested with **20,000-row** product imports.
- **First-Run DB Bootstrap & Self-Healing:** Built-in PostgreSQL setup dialog (triggered automatically on first run and re-openable from the Login screen) can auto-create the database, schema, triggers, and seed data from bundled SQL scripts. On every startup, mandatory system records (roles, permissions, statuses, default admin account) are verified and self-healed idempotently.

---

## Technology Stack

| Layer | Technologies |
| --- | --- |
| **Language & UI** | Java 25, JavaFX 25, FXML, FontAwesomeFX, ControlsFX |
| **Framework & Data** | Spring Boot 3.5.7 (non-web), Spring JDBC, HikariCP, PostgreSQL 17 |
| **Documents & Security** | Apache POI 5.2 (Excel), iText 5.5 (PDF), jBCrypt |
| **Testing & Build** | Maven, JUnit 5, Spring Boot Test, Docker Compose, Launch4j-ready fat JAR |

---

## Architecture

```text
JavaFX / FXML Views + Reusable UI Components (ui/component)
        |
Controllers & Background Tasks (controller, ui/task)
        |
Services & Domain Workflows (service, security, validation)
        |
Repositories & Externalized SQL (repository, resources/sql)
        |
PostgreSQL 17 (Constraints, Triggers, Window-Function Pagination)
```

Spring Boot runs in non-web mode (`WebApplicationType.NONE`) integrated with the JavaFX `Application` lifecycle (`App.java` / `Launcher.java`), managing dependency injection, data sources, and externalized configuration.

---

## Project Structure

```text
src/main/java/com/legoshop
├── config          # DatabaseConfigStore, first-run bootstrap & self-healing
├── controller      # JavaFX screen and modal controllers
├── dto             # Display, form, and paged response DTOs
├── enums           # PermissionKey, StatusType, DiscountType, operation results
├── repository      # JDBC repositories, SqlLoader, PagedJdbcQuery
├── security        # SessionManagerService, BCrypt, SecureExecutor
├── service         # Business logic, Excel workbooks, PDF printing, statistics
├── ui
│   ├── component   # PageHeader, SearchField, FilterPopoverButton, SearchableDropdown,
│   │               # PaginationController, PagedTableSupport, RowActionCell, ProductCard, ...
│   ├── dialog      # DatabaseSetupDialog, ModalBuilder, FileDialogUtils
│   ├── navigation  # ViewLoader
│   ├── notification# Toast & alert utilities
│   └── task        # FxTaskRunner, TaskUtil
└── validation      # Input & currency/date formatting utilities

src/main/resources
├── GUI             # FXML screens, modals, and reusable controls
├── css             # theme.css, base.css, login.css
├── sql             # Externalized SQL queries organized by module
├── db/bootstrap    # Bundled schema, triggers, seed, and required system data SQL
├── fonts           # Bundled Arial Unicode MS font for Vietnamese PDF export
├── i18n            # Message bundles
└── images          # UI assets and default product/avatar placeholders

src/test/java       # 12 test suites (Spring integration, FXML smoke/reference, RBAC, Excel, DB)
Data/postgresql     # Docker init scripts and PostgreSQL verification queries
```

---

## Getting Started

### Prerequisites

- **JDK 25**
- **Maven 3.9+** (or included Maven wrapper)
- **PostgreSQL 17** (local installation or Docker Desktop)

### 1. Clone the repository

```bash
git clone <repository-url>
cd ManageLegoShop_DesktopApp_V2
```

### 2. Start PostgreSQL (Optional via Docker)

```bash
cp .env.example .env
docker compose up -d postgres
```

> **No Docker?** You can point the app to any local or remote PostgreSQL server via the built-in **PostgreSQL Setup Dialog** on first launch (or click the database icon on the Login screen) and let the app auto-create the database, tables, triggers, and sample data.

### 3. Run in development mode

```bash
mvn javafx:run
```

### 4. Run automated tests

```bash
# Run core & Spring Boot tests
mvn test

# Include JavaFX FXML smoke & reference tests (PowerShell)
$env:RUN_JAVAFX_TESTS="true"; mvn test
```

With Docker running, enable the PostgreSQL integration suite in PowerShell:

```powershell
$env:RUN_POSTGRES_TESTS = "true"
mvn test
```

Run only the PostgreSQL suite with `mvn "-Dtest=PostgreSqlMigrationTest" test`.
Testcontainers creates a disposable PostgreSQL 17 instance on a random port and
loads the packaged schema, triggers, and seed data. PostgreSQL stores its data in
a temporary in-memory filesystem. JUnit stops the container when the suite
finishes, including on assertion failures, so committed test rows are discarded.

### 5. Build executable package

```bash
mvn package
java -jar target/Shop-1.0-SNAPSHOT.jar
```

The repackaged Spring Boot fat JAR (`target/Shop-1.0-SNAPSHOT.jar`) launches via `com.legoshop.Launcher` and can be wrapped directly into a standalone Windows `.exe` using Launch4j.

---

## Environment Configuration

| Variable | Description | Example |
| --- | --- | --- |
| `DB_URL` | PostgreSQL JDBC URL | `jdbc:postgresql://localhost:5432/lego_shop` |
| `DB_USERNAME` | Database username | `lego_app` |
| `DB_PASSWORD` | Database password | `lego_app` |
| `IMPORT_BATCH_SIZE` | Batch size for Excel imports | `250` |
| `SESSION_TTL_MINUTES` | Session timeout (minutes) | `30` |

> Runtime database settings saved via the setup dialog are persisted in the user's local configuration store and take precedence when starting the packaged app.

---

## Demo Account & Screenshot

![Login](image.png)

- **Username:** `admin`
- **Password:** `admin`

---

## License

This project is intended for portfolio and educational purposes.
