# LEGO Shop Management System

## Overview

**LEGO Shop Management System** is a desktop-based retail management application designed to streamline daily business operations, including sales (POS), purchasing, inventory, customer management, employee administration, promotions, and business analytics.

The application combines **JavaFX 25** with **Spring Boot 3.5.7** in a non-web, layered architecture. Multiple desktop workstations can operate independently while sharing a centralized **PostgreSQL 17** database over an internal network.

The project emphasizes maintainable software architecture, explicit SQL data access, reusable UI components, business rule enforcement, and responsive desktop experiences.

## Table of Contents

- [Key Features](#key-features)
- [Technical Highlights](#technical-highlights)
- [System Architecture](#system-architecture)
- [Technology Stack](#technology-stack)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
- [Configuration](#configuration)
- [Testing](#testing)
- [Build and Deployment](#build-and-deployment)
- [Screenshots](#screenshots)
- [Project Status](#project-status)
- [Author & License](#author)

---

## Key Features

| Module | Capabilities |
| --- | --- |
| **Point of Sale (POS)** | Visual product browsing, multi-select bulk add, advanced filtering, stock validation, discount eligibility checks, invoice creation, and Vietnamese PDF receipts |
| **Inventory** | Stock tracking, low-stock alerts (`1–5`), stock-range filtering, cost/margin management, and transactional inventory updates |
| **Purchasing** | Supplier-based purchasing, multi-select product cards, bulk quick-assign (`LN%`, import price, quantity), approval workflows, and stock synchronization |
| **Product Management** | Product catalog, categories, pricing, DB-level sorting, and stock-level filtering |
| **Customer Management** | Customer records, phone/name search, birth-month lookup, address and updated-date filtering |
| **Supplier Management** | Supplier records, address filtering, email status, and import-history filtering |
| **Human Resources** | Employee, department, position, salary-range filtering, account, and role administration |
| **Promotions** | Percentage and fixed-amount discount programs, effective-period filtering, and invoice threshold rules |
| **Access Control** | BCrypt authentication, configurable session expiration, forced re-login, and dynamic matrix-style RBAC |
| **Business Analytics** | 6-tab KPI & chart dashboard covering revenue, purchasing costs, profit, product/category sales, and Excel report export |
| **Data Import & Export** | Unified Excel templates, configurable batch imports (tested with 20,000+ rows), spreadsheet exports, and PDF invoices via interactive file dialogs |

---

## Technical Highlights

### Non-Web Spring Boot Integration
Spring Boot is integrated directly into the JavaFX application lifecycle without an embedded HTTP server (`WebApplicationType.NONE`):
- Spring IoC container and dependency injection.
- Spring-managed services and repositories.
- Centralized application configuration.
- Spring-aware FXML controller loading (`ViewLoader`).
- Managed database connectivity through HikariCP.

This brings Spring's infrastructure capabilities into a desktop application while avoiding an unnecessary REST/service tier for LAN deployments.

### Data Access and Database Engineering
The persistence layer uses **Spring JDBC** to retain explicit control over SQL execution and PostgreSQL-specific features:
- Repository-based data access with externalized SQL resources organized by module (`src/main/resources/sql/`).
- Parameterized SQL queries with explicit PostgreSQL type casting for nullable filters.
- Reusable pagination infrastructure (`PagedJdbcQuery`) using PostgreSQL window functions (`COUNT(*) OVER()`).
- Database constraints, triggers, and identity synchronization scripts.
- Connection pooling with HikariCP.

### Business Workflow Management
Core business workflows are encapsulated in dedicated service-layer operations rather than JavaFX controllers:
- Transactional sales and invoice processing.
- Purchasing draft-to-approval workflows with state-aware UI actions.
- Stock availability validation and cost/selling-price synchronization.
- Permission-checked operations via `SecureExecutor`.

### Authentication and Authorization
- BCrypt password hashing (`jBCrypt`).
- Dynamic role-based access control (RBAC) with read-before-write dependency enforcement.
- Configurable session lifetime (`SESSION_TTL_MINUTES`) and re-authentication support.
- Permission- and business-state-aware table row actions (`RowActionCell`).

### Batch Processing and Document Generation
- **Apache POI 5.2.3:** Template generation, configurable batch imports (`IMPORT_BATCH_SIZE`), and exports across 6 modules (Products, Categories, Employees, Customers, Suppliers, Discounts).
- **iText 5.5.13.4:** Per-row PDF invoice generation with bundled Vietnamese Unicode font (`/fonts/arial-unicode-ms.ttf`).
- Interactive `FileChooser` save/open dialogs (`FileDialogUtils`) for packaged desktop portability.

### Responsive Desktop UX & Reusable UI Architecture
Expensive operations (DB queries, Excel batch jobs, PDF generation) run on background threads via `FxTaskRunner` / `TaskUtil` with a shared `LoadingOverlay` to keep the JavaFX Application Thread responsive.

| Component | Responsibility |
| --- | --- |
| `FilterPopoverButton` | Scrollable multi-criteria filter & quick-action popovers across all modules |
| `SearchableDropdown` | Filterable dropdown supporting both in-memory lists and DB-paged infinite scroll (20 rows/page) |
| `PaginationController` | Web-style pagination with jump-to-page input and dynamic page size (`Auto`, `10`, `20`, `50`) |
| `ProductCard` | Reusable POS/Import product card with multi-select checkbox, status badge, and stock indicator |
| `RowActionCell` | Permission- and state-aware icon actions per table row |
| `StatusBadgeCell` | Consistent pill badge presentation for statuses and stock levels |
| `PagedTableSupport` | Shared debounced search, filtering, and pagination lifecycle for management tables |
| `DatabaseSetupDialog` | First-run & Login-accessible PostgreSQL connection and initialization modal |
| `FxTaskRunner` & `ViewLoader` | Background task execution and Spring-aware centralized FXML loading |

### Database Bootstrap and Client Deployment
- First-run **PostgreSQL Setup Dialog** (also accessible anytime from the Login screen) to configure host, port, database, username, and password.
- Optional one-click database, schema, trigger, and seed initialization from bundled `db/bootstrap/` SQL scripts.
- Idempotent startup **self-healing** of mandatory system records (roles, permissions, statuses, default admin account).
- Executable Spring Boot fat JAR (`Launcher.java`) ready for standalone Launch4j `.exe` wrapping.

---

## System Architecture

### Deployment Architecture

The system follows a two-tier thick-client architecture. Each workstation runs a complete desktop application communicating directly with a shared PostgreSQL server over the internal network — no separate REST API server is required.

```mermaid
flowchart TB
    subgraph LAN["Internal Network"]
        A["Workstation A<br/>JavaFX + Spring Boot"]
        B["Workstation B<br/>JavaFX + Spring Boot"]
        C["Workstation C<br/>JavaFX + Spring Boot"]
        DB[("Central PostgreSQL Database")]
        A -->|"JDBC"| DB
        B -->|"JDBC"| DB
        C -->|"JDBC"| DB
    end
```

### Application Architecture

```mermaid
flowchart TD
    UI["Presentation Layer<br/>JavaFX · FXML · CSS"]
    Controller["Controller Layer"]
    Service["Business Service Layer"]
    Repository["Repository Layer"]
    JDBC["Spring JDBC"]
    Pool["HikariCP DataSource"]
    DB[("PostgreSQL")]
    Security["Authentication & Authorization"]
    Task["Background Task Execution"]
    SQL["Externalized SQL Resources"]
    Messages["i18n Message Resources"]

    UI --> Controller
    Controller --> Service
    Controller --> Task
    Controller -.-> Messages
    Task --> Service
    Service -.-> Security
    Service --> Repository
    Repository -.-> SQL
    Repository --> JDBC
    JDBC --> Pool
    Pool --> DB
```

### Layer Responsibilities

| Layer | Responsibility |
| --- | --- |
| **Presentation** | FXML views, unified Teal CSS design system, reusable components, and user interactions |
| **Controller** | UI coordination, form validation, filter/pagination wiring, and service invocation |
| **Service** | Business workflows, transactions, Excel/PDF processing, and domain rules |
| **Repository** | Externalized SQL execution, pagination, and JDBC data mapping |
| **Security** | Authentication, RBAC permission checks, and session management |
| **Infrastructure** | Configuration persistence, HikariCP pooling, resource loading, and background tasks |
| **Database** | Persistent storage, relational constraints, triggers, and identity synchronization |

---

## Technology Stack

| Category | Technology |
| --- | --- |
| **Programming Language** | Java 25 |
| **Desktop Framework** | JavaFX 25, FXML |
| **Application Framework** | Spring Boot 3.5.7 (non-web) |
| **Data Access** | Spring JDBC, HikariCP |
| **Database** | PostgreSQL 17 |
| **UI Libraries & Styling** | ControlsFX 11.2.1, FontAwesomeFX 8.2, Custom CSS (`theme.css`) |
| **Authentication** | jBCrypt 0.4 |
| **Excel & PDF Processing** | Apache POI 5.2.3, iText 5.5.13.4 |
| **Logging & Utilities** | SLF4J, Logback, Lombok |
| **Build & Testing** | Maven, JUnit 5, Spring Boot Test, Testcontainers 1.21.4 |
| **Local DB Environment** | Docker Compose |

---

## Project Structure

```text
ManageLegoShop_DesktopApp_V2/
├── src/
│   ├── main/
│   │   ├── java/com/legoshop/
│   │   │   ├── config/          # Application config, DB bootstrap & self-healing
│   │   │   ├── controller/      # JavaFX screen and modal controllers
│   │   │   ├── dto/             # Data transfer and display models
│   │   │   ├── enums/           # Business states, PermissionKey, ViewBy, DiscountType
│   │   │   ├── repository/      # JDBC repositories, SqlLoader, PagedJdbcQuery
│   │   │   ├── security/        # Authentication, RBAC, SecureExecutor, sessions
│   │   │   ├── service/         # Business workflows, Excel workbooks, PDF, statistics
│   │   │   ├── ui/
│   │   │   │   ├── component/   # Reusable controls (FilterPopoverButton, ProductCard, ...)
│   │   │   │   ├── dialog/      # DatabaseSetupDialog, ModalBuilder, FileDialogUtils
│   │   │   │   ├── navigation/  # ViewLoader
│   │   │   │   ├── notification/# Toast & alert utilities
│   │   │   │   └── task/        # FxTaskRunner, TaskUtil
│   │   │   ├── util/            # AppMessages (i18n) and shared helpers
│   │   │   ├── validation/      # Input validation and currency/date formatting
│   │   │   ├── App.java         # JavaFX + Spring Boot application bootstrap
│   │   │   └── Launcher.java    # Fat-JAR entry point
│   │   └── resources/
│   │       ├── GUI/             # FXML views and modals
│   │       ├── css/             # theme.css, base.css, login.css
│   │       ├── db/bootstrap/    # Bundled schema, triggers, seed, and system data SQL
│   │       ├── fonts/           # Arial Unicode MS font for Vietnamese PDF export
│   │       ├── i18n/            # messages.properties
│   │       ├── images/          # UI icons and default placeholders
│   │       └── sql/             # Externalized SQL queries organized by module
│   └── test/java/               # Unit, FXML smoke/reference, Spring & Testcontainers tests
├── images/                      # Sample product & avatar assets
├── .env.example
├── docker-compose.yml
├── mvnw / mvnw.cmd
├── pom.xml
└── README.md
```

---

## Getting Started

### Prerequisites

- **JDK 25**
- **Maven 3.9+** (or the included Maven Wrapper)
- **PostgreSQL 17** (local installation or Docker Desktop)
- A desktop environment supporting JavaFX

### 1. Clone the repository

```bash
git clone https://github.com/HoangDang119763/ManageLegoShop_DesktopApp_V2.git
cd ManageLegoShop_DesktopApp_V2
```

### 2. Configure PostgreSQL

Choose either a Docker-based PostgreSQL instance or an existing PostgreSQL server.

**Option A — Docker Compose**

Windows PowerShell:
```powershell
Copy-Item .env.example .env
docker compose up -d postgres
```

Linux / macOS:
```bash
cp .env.example .env
docker compose up -d postgres
```

**Option B — Existing PostgreSQL Server**

Launch the application and use the built-in **PostgreSQL Setup Dialog** (opens automatically if no connection is ready, or click the database icon on the Login screen) to enter host, port, database name, username, and password, with optional one-click database & schema initialization.

### 3. Run the application

```bash
mvn javafx:run
```

Or using the Maven Wrapper:
```powershell
.\mvnw.cmd javafx:run    # Windows
./mvnw javafx:run        # Linux / macOS
```

### 4. Sign in

The initialized demonstration database provides the following account:

| Field | Value |
| --- | --- |
| **Username** | `admin` |
| **Password** | `admin` |

> Intended for local demonstration only. Change the default password before deploying in a shared environment.

---

## Configuration

| Variable | Description | Example |
| --- | --- | --- |
| `DB_URL` | PostgreSQL JDBC connection URL | `jdbc:postgresql://localhost:5432/lego_shop` |
| `DB_USERNAME` | Database username | `lego_app` |
| `DB_PASSWORD` | Database password | `your-password` |
| `IMPORT_BATCH_SIZE` | Excel import batch size | `250` |
| `SESSION_TTL_MINUTES` | Session lifetime in minutes | `30` |

> Database settings saved via the setup dialog are persisted locally and take precedence at startup. Never commit `.env` or real credentials to version control.

---

## Testing

The project includes automated tests covering application infrastructure, database migrations, JavaFX FXML loading, authorization, and batch Excel processing.

**Run the default test suite:**
```bash
mvn test
```

**Include JavaFX FXML smoke & reference tests:**
```powershell
$env:RUN_JAVAFX_TESTS = "true"; mvn test    # Windows PowerShell
```
```bash
RUN_JAVAFX_TESTS=true mvn test              # Linux / macOS
```

**Include PostgreSQL integration tests (requires Docker):**
```powershell
$env:RUN_POSTGRES_TESTS = "true"; mvn test  # Windows PowerShell
```
```bash
RUN_POSTGRES_TESTS=true mvn test            # Linux / macOS
```

**Run `PostgreSqlMigrationTest` independently:**
```bash
mvn "-Dtest=PostgreSqlMigrationTest" test
```

Testcontainers provisions an isolated PostgreSQL container and initializes the schema, triggers, and seed data automatically without touching any shared database.

---

## Build and Deployment

### Build executable fat JAR

```bash
mvn clean package
java -jar target/Shop-1.0-SNAPSHOT.jar
```

The packaged application uses `com.legoshop.Launcher` as its entry point and can be wrapped into a standalone Windows `.exe` using **Launch4j** (with a compatible Java runtime installed or bundled).

### Internal Network Deployment

For a multi-workstation installation:
1. Provision a centralized PostgreSQL server and initialize the database using an authorized account.
2. Distribute the desktop application to each workstation and configure the shared DB connection via the setup dialog.
3. Configure employee accounts, roles, and permissions.

> For production/operational deployments, restrict database network access, use least-privilege DB credentials, and maintain regular backups. Because thick clients connect directly to PostgreSQL, application-level RBAC should complement—not replace—database-level access controls.

---

## Screenshots

> Add your UI screenshots (e.g., Login, Product Management with Filter Popover, POS Selling, Import Order, Statistics Dashboard) to a `docs/screenshots/` folder and embed them here for GitHub preview.

---

## Project Status

Actively maintained as a software engineering portfolio project. Current engineering focus areas:
- Strengthening transaction isolation and multi-workstation concurrency handling.
- Expanding automated test coverage across business services and Testcontainers migrations.
- Continuing to refine reusable JavaFX components and desktop packaging workflows.

## Author

**Hoang Dang**
- GitHub: [HoangDang119763](https://github.com/HoangDang119763)

## License

This project is developed for educational and portfolio purposes.
