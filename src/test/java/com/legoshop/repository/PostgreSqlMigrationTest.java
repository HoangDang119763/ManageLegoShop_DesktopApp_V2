package com.legoshop.repository;

import com.legoshop.service.ImportService;
import com.legoshop.service.InvoiceService;
import com.legoshop.service.StatusService;
import com.legoshop.service.AccountService;
import com.legoshop.service.CategoryService;
import com.legoshop.service.CustomerService;
import com.legoshop.service.CustomerWorkbook;
import com.legoshop.service.DepartmentService;
import com.legoshop.service.DiscountService;
import com.legoshop.service.DiscountWorkbook;
import com.legoshop.service.EmployeeService;
import com.legoshop.service.PositionService;
import com.legoshop.service.PrintService;
import com.legoshop.service.ProductService;
import com.legoshop.service.StatisticService;
import com.legoshop.service.RolePermissionService;
import com.legoshop.service.RoleService;
import com.legoshop.service.SupplierService;
import com.legoshop.service.SupplierWorkbook;
import com.legoshop.dto.AccountDTO;
import com.legoshop.dto.CategoryDTO;
import com.legoshop.dto.CustomerDTO;
import com.legoshop.dto.DepartmentDTO;
import com.legoshop.dto.DetailDiscountDTO;
import com.legoshop.dto.DiscountDTO;
import com.legoshop.dto.EmployeeDTO;
import com.legoshop.dto.EmployeeSessionDTO;
import com.legoshop.dto.PositionDTO;
import com.legoshop.dto.RoleDTO;
import com.legoshop.dto.SupplierDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.enums.DiscountType;
import com.legoshop.enums.ViewBy;
import com.legoshop.dto.DetailImportDTO;
import com.legoshop.dto.DetailInvoiceDTO;
import com.legoshop.dto.UpdateStockInfoDTO;
import com.legoshop.dto.ImportDTO;
import com.legoshop.dto.InvoiceDTO;
import com.legoshop.dto.ProductDTO;
import com.legoshop.repository.jdbc.ConnectionFactory;
import com.legoshop.DesktopSpringConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_TESTS", matches = "true")
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
@Isolated("The legacy JDBC bridge is shared across Spring test contexts")
@SpringBootTest(classes = DesktopSpringConfiguration.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE)
class PostgreSqlMigrationTest {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("lego_shop_test")
            .withUsername("lego_test")
            .withPassword("lego_test")
            .withTmpFs(java.util.Map.of("/var/lib/postgresql/data", "rw"))
            .withReuse(false)
            .withCopyFileToContainer(MountableFile.forClasspathResource("db/bootstrap/01_schema.sql"),
                    "/docker-entrypoint-initdb.d/01_schema.sql")
            .withCopyFileToContainer(MountableFile.forClasspathResource("db/bootstrap/03_triggers.sql"),
                    "/docker-entrypoint-initdb.d/03_triggers.sql")
            .withCopyFileToContainer(MountableFile.forClasspathResource("db/bootstrap/04_seed_data.sql"),
                    "/docker-entrypoint-initdb.d/04_seed_data.sql")
            .withCopyFileToContainer(MountableFile.forClasspathResource("db/bootstrap/05_sync_identity.sql"),
                    "/docker-entrypoint-initdb.d/05_sync_identity.sql");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @org.junit.jupiter.api.BeforeEach
    void loadStatusCache() {
        StatusService.getInstance().loadCache();
    }

    @Test
    void categoryLifecycleRejectsDuplicatesAndPreservesSystemCategory() {
        var service = CategoryService.getInstance();
        var category = new CategoryDTO(0, "Integration Category", 9);
        assertSuccess(service.insert(category));
        assertEquals("Integration Category", service.getById(category.getId()).getName());
        assertEquals(BUSOperationResult.CONFLICT,
                service.insert(new CategoryDTO(0, category.getName(), 9)).getCode());
        category.setName("Updated Integration Category");
        assertSuccess(service.update(category));
        assertEquals(category.getName(), service.getById(category.getId()).getName());
        assertFalse(service.delete(1).isSuccess());
        assertSuccess(service.delete(category.getId()));
        assertFalse(service.isCategoryActive(category.getId()));
    }

    @Test
    void customerLifecyclePersistsUpdatesAndDeletesUnreferencedCustomer() {
        var service = CustomerService.getInstance();
        var customer = new CustomerDTO(0, "Pham", "Anh", "0901002001", "Test Street", null, 13);
        assertSuccess(service.insert(customer));
        assertEquals(BUSOperationResult.CONFLICT, service.insert(new CustomerDTO(customer)).getCode());
        customer.setAddress("Updated Street");
        assertSuccess(service.update(customer));
        assertEquals("Updated Street", service.getById(customer.getId()).getAddress());
        assertSuccess(service.delete(customer.getId()));
        assertNull(service.getById(customer.getId()));
    }

    @Test
    void supplierLifecyclePersistsUpdatesAndDeletesUnreferencedSupplier() {
        var service = SupplierService.getInstance();
        var supplier = new SupplierDTO(0, "Integration Supplier", "0901002002",
                "Test Street", "supplier-integration@example.com", 11);
        assertSuccess(service.insert(supplier));
        assertEquals(BUSOperationResult.CONFLICT, service.insert(new SupplierDTO(supplier)).getCode());
        supplier.setAddress("Updated Street");
        assertSuccess(service.update(supplier));
        assertEquals("Updated Street", service.getById(supplier.getId()).getAddress());
        assertSuccess(service.delete(supplier.getId()));
        assertNull(service.getById(supplier.getId()));
    }

    @Test
    void rolePermissionsCanBeGrantedAndRevoked() {
        var roles = RoleService.getInstance();
        var permissions = RolePermissionService.getInstance();
        var role = new RoleDTO(0, "Integration Role");
        role.setDescription("Test role");
        assertSuccess(roles.insert(role));
        int roleId = roles.getAll().stream().filter(row -> row.getName().equals(role.getName()))
                .findFirst().orElseThrow().getId();
        int permissionId = PermissionRepository.getInstance().getAll().getFirst().getId();
        assertFalse(permissions.hasPermission(roleId, permissionId));
        assertSuccess(permissions.togglePermission(roleId, permissionId, true));
        assertTrue(permissions.hasPermission(roleId, permissionId));
        assertSuccess(permissions.togglePermission(roleId, permissionId, false));
        assertFalse(permissions.hasPermission(roleId, permissionId));
        assertSuccess(roles.delete(roleId));
        assertNull(roles.getById(roleId));
    }

    @Test
    void employeeAndAccountCommitTogetherAndSupportAuthentication() {
        var employees = EmployeeService.getInstance();
        var accounts = AccountService.getInstance();
        var employee = new EmployeeDTO(0, "Pham", "Integration", "0901002003",
                "employee-integration@example.com", LocalDate.of(1995, 1, 1), 1);
        employee.setDepartmentId(1);
        employee.setPositionId(1);
        employee.setGender("Nam");
        String initialPassword = "123456";
        var account = new AccountDTO(0, "integrationemployee", initialPassword, 4, 2);
        assertSuccess(employees.insertEmployeeFull(employee, account));
        var stored = AccountRepository.getInstance().getByUsername(account.getUsername());
        assertNotNull(stored);
        assertNotEquals(initialPassword, stored.getPassword());
        assertEquals(employee.getEmail(), employees.getByAccountId(stored.getId()).getEmail());
        assertFalse(accounts.authenticate(account.getUsername(), "wrong-password", 30).isSuccess());
        var login = accounts.authenticate(account.getUsername(), initialPassword, 30);
        assertSuccess(login);
        var session = (EmployeeSessionDTO) login.getData();
        try {
            assertTrue(AccountSessionRepository.isActive(stored.getId(), session.getSessionId()));
        } finally {
            AccountSessionRepository.release(stored.getId(), session.getSessionId());
        }
    }

    @Test
    void employeeInsertRollsBackTheAccountWhenThePositionDoesNotExist() {
        var employee = new EmployeeDTO(0, "Pham", "Rollback", "0901002004",
                "employee-rollback@example.com", LocalDate.of(1995, 1, 1), 1);
        employee.setDepartmentId(1);
        employee.setPositionId(Integer.MAX_VALUE);
        employee.setGender("Nam");
        var account = new AccountDTO(0, "rollbackemployee", "123456", 4, 2);

        assertFalse(EmployeeService.getInstance().insertEmployeeFull(employee, account).isSuccess());
        assertTrue(account.getId() > 0, "The account insert must run before the employee insert fails");
        assertNull(AccountRepository.getInstance().getByUsername(account.getUsername()));
        assertNull(EmployeeService.getInstance().getByAccountId(account.getId()));
    }

    @Test
    void maintainsDepartmentAndPositionReferenceData() {
        var departments = DepartmentService.getInstance();
        var department = new DepartmentDTO(0, "Integration Department");
        assertSuccess(departments.insert(department));
        assertTrue(departments.isDepartmentActive(department.getId()));
        assertEquals(BUSOperationResult.CONFLICT,
                departments.insert(new DepartmentDTO(0, "integration department")).getCode());
        assertSuccess(departments.delete(department.getId()));
        assertFalse(departments.isDepartmentActive(department.getId()));

        var positions = PositionService.getInstance();
        var position = new PositionDTO(0, "Integration Position");
        position.setMinExperience(0);
        position.setMaxExperience(4);
        position.setWage(BigDecimal.ZERO);
        assertEquals(BUSOperationResult.INVALID_DATA, positions.insert(position).getCode());
        position.setWage(BigDecimal.valueOf(10_000_000));
        assertSuccess(positions.insert(position));
        assertEquals(0, position.getWage().compareTo(positions.getById(position.getId()).getWage()));
        assertSuccess(positions.delete(position.getId()));
        assertNull(positions.getById(position.getId()));
    }

    @Test
    void discountPersistsItsTierAndRejectsDuplicateCodes() {
        var service = DiscountService.getInstance();
        var discount = new DiscountDTO("INTEGRATION10", "Integration Discount", DiscountType.PERCENTAGE.getCode(),
                LocalDate.now().plusDays(2), LocalDate.now().plusDays(5));
        var tier = new DetailDiscountDTO(discount.getCode(), BigDecimal.valueOf(100_000), BigDecimal.TEN);
        assertSuccess(service.insertFullDiscount(discount, new ArrayList<>(List.of(tier))));
        var stored = service.getById(discount.getCode());
        assertNotNull(stored);
        assertEquals(discount.getStartDate(), stored.getStartDate());
        var tiers = DetailDiscountRepository.getInstance().getAllDetailDiscountByDiscountCode(discount.getCode());
        assertEquals(1, tiers.size());
        assertEquals(0, tier.getDiscountAmount().compareTo(tiers.getFirst().getDiscountAmount()));
        assertEquals(BUSOperationResult.CONFLICT,
                service.insertFullDiscount(discount, new ArrayList<>(List.of(tier))).getCode());
        assertSuccess(service.deleteFullDiscount(discount.getCode()));
        assertNull(service.getById(discount.getCode()));
        assertTrue(DetailDiscountRepository.getInstance().getAllDetailDiscountByDiscountCode(discount.getCode()).isEmpty());
    }

    @Test
    void productLifecycleUpdatesPriceAndBlocksDeletingStockedProduct() {
        var service = ProductService.getInstance();
        var product = new ProductDTO(null, "Integration Product", 0, BigDecimal.valueOf(20_000),
                BigDecimal.ZERO, 6, null, null, 2);
        assertSuccess(service.insert(product));
        assertEquals(0, service.getById(product.getId()).getStockQuantity());
        product.setSellingPrice(BigDecimal.valueOf(25_000));
        assertSuccess(service.update(product));
        assertEquals(0, product.getSellingPrice().compareTo(service.getById(product.getId()).getSellingPrice()));
        assertEquals(BUSOperationResult.CONFLICT, service.delete("1").getCode());
        assertSuccess(service.delete(product.getId()));
        assertNull(service.getById(product.getId()));
    }

    @Test
    void reportsSeededRevenueAndReturnsZeroOutsideTheSalesPeriod() {
        var statistics = StatisticService.getInstance();
        var april = statistics.getRevenueStatistic(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30), ViewBy.MONTH);
        assertTrue(april.getTotalRevenue().signum() > 0);
        assertEquals(1, april.getRevenueTimeline().size());
        var empty = statistics.getRevenueStatistic(LocalDate.of(2000, 1, 1), LocalDate.of(2000, 1, 31), ViewBy.MONTH);
        assertEquals(0, empty.getTotalRevenue().signum());
    }

    @Test
    void exportsSeededMasterDataToReadableWorkbooks(@org.junit.jupiter.api.io.TempDir java.nio.file.Path directory)
            throws Exception {
        var customers = directory.resolve("customers.xlsx").toFile();
        var suppliers = directory.resolve("suppliers.xlsx").toFile();
        var discounts = directory.resolve("discounts.xlsx").toFile();
        assertSuccess(CustomerWorkbook.export(customers));
        assertSuccess(SupplierWorkbook.export(suppliers));
        assertSuccess(DiscountWorkbook.export(discounts));
        for (var file : List.of(customers, suppliers, discounts)) {
            try (var workbook = org.apache.poi.ss.usermodel.WorkbookFactory.create(file)) {
                assertNotNull(workbook.getSheetAt(0).getRow(0), file.getName());
                assertNotNull(workbook.getSheetAt(0).getRow(1), file.getName());
            }
        }
    }

    @Test
    void exportsPersistedInvoiceToTemporaryPdf(@org.junit.jupiter.api.io.TempDir java.nio.file.Path directory)
            throws Exception {
        var invoice = InvoiceRepository.getInstance().getAll().getFirst();
        var file = directory.resolve("invoice.pdf");
        assertSuccess(PrintService.getInstance().printInvoiceForm(invoice.getId(), file.toFile()));
        try (var input = java.nio.file.Files.newInputStream(file)) {
            assertArrayEquals("%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII), input.readNBytes(5));
        }
    }

    private static void assertSuccess(com.legoshop.dto.BUSResult result) {
        assertTrue(result.isSuccess(), result::getMessage);
    }
    @Test
    void importsCategoryWorkbookAndMapsProductNamesAgainstIt(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir)
            throws Exception {
        StatusService.getInstance().loadCache();
        var categoryFile = dir.resolve("categories.xlsx").toFile();
        var productFile = dir.resolve("products.xlsx").toFile();
        com.legoshop.service.CategoryWorkbook.writeTemplate(categoryFile);
        com.legoshop.service.ProductWorkbookImport.writeTemplate(productFile);
        try (var book = org.apache.poi.ss.usermodel.WorkbookFactory.create(
                new java.io.ByteArrayInputStream(java.nio.file.Files.readAllBytes(categoryFile.toPath())))) {
            var sheet = book.getSheetAt(0);
            sheet.createRow(1).createCell(0).setCellValue("Thể loại kiểm thử Excel");
            sheet.createRow(2).createCell(0).setCellValue("  THỂ LOẠI KIỂM THỬ EXCEL  ");
            try (var out = new java.io.ByteArrayOutputStream()) {
                book.write(out);
                java.nio.file.Files.write(categoryFile.toPath(), out.toByteArray());
            }
        }
        var imported = com.legoshop.service.CategoryWorkbook.importFile(categoryFile);
        assertTrue(imported.isSuccess(), imported.getMessage());
        int categoryId = CategoryRepository.getInstance().getAll().stream()
                .filter(category -> category.getName().equals("Thể loại kiểm thử Excel"))
                .findFirst().orElseThrow().getId();

        try (var book = org.apache.poi.ss.usermodel.WorkbookFactory.create(
                new java.io.ByteArrayInputStream(java.nio.file.Files.readAllBytes(productFile.toPath())))) {
            var sheet = book.getSheetAt(0);
            var known = sheet.createRow(1);
            known.createCell(0).setCellValue("Sản phẩm kiểm thử ánh xạ");
            known.createCell(1).setCellValue(" THỂ LOẠI KIỂM THỬ EXCEL ");
            known.createCell(2).setCellValue(12000);
            var unknown = sheet.createRow(2);
            unknown.createCell(0).setCellValue("Sản phẩm kiểm thử mặc định");
            unknown.createCell(1).setCellValue("Thể loại chưa tồn tại");
            unknown.createCell(2).setCellValue(12000);
            try (var out = new java.io.ByteArrayOutputStream()) {
                book.write(out);
                java.nio.file.Files.write(productFile.toPath(), out.toByteArray());
            }
        }
        var products = com.legoshop.service.ProductWorkbookImport.importFile(productFile);
        assertTrue(products.isSuccess(), products.getMessage());
        var idsByName = ProductRepository.getInstance().getAll().stream().collect(java.util.stream.Collectors.toMap(
                ProductDTO::getName, ProductDTO::getCategoryId, (first, second) -> first));
        assertEquals(categoryId, idsByName.get("Sản phẩm kiểm thử ánh xạ"));
        assertEquals(1, idsByName.get("Sản phẩm kiểm thử mặc định"));

        var exported = dir.resolve("export.xlsx").toFile();
        com.legoshop.service.CategoryWorkbook.export(exported);
        try (var book = org.apache.poi.ss.usermodel.WorkbookFactory.create(exported)) {
            assertEquals("Tên thể loại", book.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
            assertTrue(book.getSheetAt(0).getLastRowNum() > 1);
        }
    }

    @Autowired
    private ConnectionFactory connectionFactory;

    @Test
    void productImportRollsBackAnEarlierChunkWhenTheLastChunkFails() {
        var products = ProductRepository.getInstance();
        var sample = products.getAll().getFirst();
        String name = "batch-test-" + UUID.randomUUID();
        var rows = new java.util.ArrayList<ProductDTO>();
        for (int index = 0; index < com.legoshop.repository.jdbc.JdbcBatch.importSize(); index++) {
            rows.add(new ProductDTO(null, name + index, 0, BigDecimal.ZERO, BigDecimal.ZERO,
                    sample.getStatusId(), null, null, sample.getCategoryId()));
        }
        rows.add(new ProductDTO(null, null, 0, BigDecimal.ZERO, BigDecimal.ZERO,
                sample.getStatusId(), null, null, sample.getCategoryId()));
        assertFalse(products.insertListProductExcel(rows));
        assertFalse(products.isProductNameExists(null, name + 0));
    }

    @Test
    void searchesNumericProductIdsInSellingAndImport() {
        var products = ProductRepository.getInstance();
        var product = products.getById("1");
        assertNotNull(product);
        assertTrue(products.filterProductsPagedForSelling("1", -1, "", product.getStatusId(), 0, 50)
                .getItems().stream().anyMatch(row -> row.getId().equals("1")));
        assertTrue(products.filterProductsPagedForImport("1", -1, "", 8, 0, 50)
                .getItems().stream().anyMatch(row -> row.getId().equals("1")));
    }

    @Test
    void previewsNextIdsForSellingAndImportWithoutAdvancingSequences() {
        int invoiceId = InvoiceService.getInstance().nextId();
        int importId = ImportService.getInstance().nextId();

        assertTrue(invoiceId > 1, "Seeded invoices should have a next ID");
        assertTrue(importId > 1, "Seeded receipts should have a next ID");
        assertEquals(invoiceId, InvoiceService.getInstance().nextId());
        assertEquals(importId, ImportService.getInstance().nextId());
    }

    @Test
    void concurrentLoginsLeaveExactlyOneActiveToken() throws Exception {
        var account = AccountRepository.getInstance().getByUsername("admin");
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        var start = new java.util.concurrent.CountDownLatch(1);
        try (var executor = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var loginA = executor.submit(() -> {
                start.await();
                return AccountSessionRepository.replace(account, first, "first-workstation", 30);
            });
            var loginB = executor.submit(() -> {
                start.await();
                return AccountSessionRepository.replace(account, second, "second-workstation", 30);
            });
            start.countDown();
            assertTrue(loginA.get(10, java.util.concurrent.TimeUnit.SECONDS));
            assertTrue(loginB.get(10, java.util.concurrent.TimeUnit.SECONDS));
            assertNotEquals(AccountSessionRepository.isActive(account.getId(), first),
                    AccountSessionRepository.isActive(account.getId(), second));
        } finally {
            AccountSessionRepository.release(account.getId(), first);
            AccountSessionRepository.release(account.getId(), second);
        }
    }

    @Test
    void latestLoginReplacesOldTokenAndHeartbeatDoesNotExtendExpiry() {
        var account = AccountRepository.getInstance().getByUsername("admin");
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        try {
            assertTrue(AccountSessionRepository.replace(account, first, "first-workstation", 30));
            assertTrue(AccountSessionRepository.isActive(account.getId(), first));
            assertTrue(AccountSessionRepository.replace(account, second, "second-workstation", 30));
            assertFalse(AccountSessionRepository.heartbeat(account.getId(), first));
            AccountSessionRepository.release(account.getId(), first);
            assertTrue(AccountSessionRepository.heartbeat(account.getId(), second));

            var jdbc = com.legoshop.repository.jdbc.LegacyConnectionBridge.getInstance().namedJdbc();
            var params = java.util.Map.of("token", second);
            assertEquals(30, jdbc.queryForObject("""
                    SELECT round(extract(epoch FROM (expires_at - login_at)) / 60)::integer
                    FROM account_session WHERE session_id = :token
                    """, params, Integer.class));
            jdbc.update("UPDATE account_session SET expires_at = clock_timestamp() WHERE session_id = :token",
                    params);
            assertFalse(AccountSessionRepository.isActive(account.getId(), second));
            assertFalse(AccountSessionRepository.heartbeat(account.getId(), second));

            assertTrue(AccountSessionRepository.replace(account, second, "second-workstation", 30));
            assertTrue(AccountRepository.getInstance().setRequireRelogin(account.getId(), true));
            assertFalse(AccountSessionRepository.isActive(account.getId(), second));
        } finally {
            AccountSessionRepository.release(account.getId(), first);
            AccountSessionRepository.release(account.getId(), second);
            AccountRepository.getInstance().setRequireRelogin(account.getId(), false);
        }
    }

    @Test
    void readsAccountAndPermissionsFromSeed() {
        var account = AccountRepository.getInstance().getByUsername("ADMIN");
        assertNotNull(account);
        assertTrue(account.getPassword().startsWith("$2"));
        assertFalse(RolePermissionRepository.getInstance().getAllRolePermissionByRoleId(account.getRoleId()).isEmpty());
    }

    @Test
    void categoryAndSupplierPagesReportTotalAndKeepStableOrder() {
        var categories = CategoryRepository.getInstance();
        var firstCategoryPage = categories.filterCategoriesPagedDisplay("", -1, 0, 2);
        var secondCategoryPage = categories.filterCategoriesPagedDisplay("", -1, 1, 2);
        assertTrue(firstCategoryPage.getTotalItems() > 2);
        assertEquals(firstCategoryPage.getTotalItems(), secondCategoryPage.getTotalItems());
        assertEquals(1, secondCategoryPage.getPageIndex());
        assertEquals(2, secondCategoryPage.getPageSize());
        assertTrue(firstCategoryPage.getItems().getLast().getId()
                < secondCategoryPage.getItems().getFirst().getId());

        var suppliers = SupplierRepository.getInstance();
        var firstSupplierPage = suppliers.filterSuppliersPagedForManageDisplay("", -1, 0, 2);
        var secondSupplierPage = suppliers.filterSuppliersPagedForManageDisplay("", -1, 1, 2);
        assertTrue(firstSupplierPage.getTotalItems() > 2);
        assertEquals(firstSupplierPage.getTotalItems(), secondSupplierPage.getTotalItems());
        assertTrue(firstSupplierPage.getItems().getLast().getId()
                < secondSupplierPage.getItems().getFirst().getId());
        assertTrue(suppliers.filterSuppliersPagedForManageDisplay("", -1, 10000, 2).getItems().isEmpty());
    }

    @Test
    void paginatesProductsAndReadsStatistics() {
        var products = ProductRepository.getInstance();
        var first = products.filterProductsPagedForManageDisplay("", -1, -1, null, null, false, 0, 2);
        var second = products.filterProductsPagedForManageDisplay("", -1, -1, null, null, false, 1, 2);
        assertEquals(2, first.getItems().size());
        assertEquals(2, second.getItems().size());
        assertNotEquals(first.getItems().getFirst().getId(), second.getItems().getFirst().getId());
        var originalIds = first.getItems().stream().map(item -> item.getId()).toList();
        var jdbc = com.legoshop.repository.jdbc.LegacyConnectionBridge.getInstance().namedJdbc();
        jdbc.update("UPDATE product SET name = name WHERE id = :id",
                java.util.Map.of("id", Integer.parseInt(originalIds.getFirst())));
        var afterUpdate = products.filterProductsPagedForManageDisplay("", -1, -1, null, null, false, 0, 2);
        assertEquals(originalIds, afterUpdate.getItems().stream().map(item -> item.getId()).toList());
        assertTrue(Integer.parseInt(first.getItems().getLast().getId())
                < Integer.parseInt(second.getItems().getFirst().getId()));
        assertFalse(StatisticRepository.getInstance().getProductRevenue(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)).isEmpty());
    }

    @Test
    void springJdbcReadsCategoryAndQuarterlyRevenue() {
        var categories = CategoryRepository.getInstance();
        var first = categories.getAll().getFirst();
        assertTrue(categories.existsByName(first.getName(), -1));
        assertFalse(categories.existsByName(first.getName(), first.getId()));
        assertTrue(categories.existsByIdAndStatus(first.getId(), first.getStatusId()));
        assertTrue(categories.getMaxId() >= first.getId());
        assertFalse(StatisticRepository.getInstance().getQuarterlyEmployeeRevenue(2026).isEmpty());
    }

    @Test
    void batchedStockUpdatesRollBack() throws Exception {
        var products = ProductRepository.getInstance();
        var product = products.getAll().getFirst();
        String id = product.getId();
        try (Connection conn = connectionFactory.newConnection()) {
            conn.setAutoCommit(false);
            try {
                assertTrue(products.batchUpdateStock(conn, List.of(new UpdateStockInfoDTO(id, 1))));
                assertEquals(product.getStockQuantity() + 1, products.getStocksByProductIds(conn, List.of(id)).get(id));
            } finally {
                conn.rollback();
            }
        }
        assertEquals(product.getStockQuantity(), products.getById(id).getStockQuantity());
    }

    @Test
    void invoiceAndImportReceiveGeneratedIdsAndRollBack() throws Exception {
        var invoices = InvoiceRepository.getInstance();
        var imports = ImportRepository.getInstance();
        var sampleInvoice = invoices.getAll().getFirst();
        var sampleImport = imports.getAll().getFirst();
        var invoice = new InvoiceDTO(0, null, sampleInvoice.getEmployeeId(),
                sampleInvoice.getCustomerId(), null, BigDecimal.ZERO, BigDecimal.ONE, sampleInvoice.getStatusId());
        var receipt = new ImportDTO(0, null, sampleImport.getEmployeeId(),
                sampleImport.getSupplierId(), BigDecimal.ONE, sampleImport.getStatusId());
        try (Connection conn = connectionFactory.newConnection()) {
            conn.setAutoCommit(false);
            try {
                assertTrue(invoices.insert(conn, invoice));
                assertTrue(imports.insert(conn, receipt));
                assertTrue(invoice.getId() > 0);
                assertTrue(receipt.getId() > 0);
            } finally {
                conn.rollback();
            }
        }
        assertNull(invoices.getById(invoice.getId()));
        assertNull(imports.getById(receipt.getId()));
    }

    @Test
    void failedSaleAndFailedImportDoNotLeaveHeaders() {
        StatusService.getInstance().loadCache();
        var invoices = InvoiceRepository.getInstance();
        var imports = ImportRepository.getInstance();
        var product = ProductRepository.getInstance().getAll().getFirst();
        var sampleInvoice = invoices.getAll().getFirst();
        var sampleImport = imports.getAll().getFirst();
        int requested = product.getStockQuantity() + 1;

        var invoice = new InvoiceDTO(0, null, sampleInvoice.getEmployeeId(),
                sampleInvoice.getCustomerId(), null, BigDecimal.ZERO, BigDecimal.ONE, sampleInvoice.getStatusId());
        var line = new DetailInvoiceDTO(0, product.getId(), requested,
                BigDecimal.ONE, BigDecimal.ONE, BigDecimal.valueOf(requested));
        assertFalse(InvoiceService.getInstance().insertFullInvoice(invoice, List.of(line)).isSuccess());
        assertTrue(invoice.getId() > 0, "The sale must reach the stock check after inserting its header");
        assertNull(invoices.getById(invoice.getId()));
        assertEquals(product.getStockQuantity(), ProductRepository.getInstance().getById(product.getId()).getStockQuantity());

        var receipt = new ImportDTO(0, null, sampleImport.getEmployeeId(),
                sampleImport.getSupplierId(), BigDecimal.ONE, sampleImport.getStatusId());
        var invalidLine = new DetailImportDTO(0, "2147483647", 1,
                BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ONE, false);
        assertFalse(ImportService.getInstance().insertFullImport(receipt, List.of(invalidLine)).isSuccess());
        assertTrue(receipt.getId() > 0, "The import must reach the failed detail write after inserting its header");
        assertNull(imports.getById(receipt.getId()));
    }

    @Test
    void approvesImportAndSellsFromItsStock() {
        StatusService.getInstance().loadCache();
        var products = ProductRepository.getInstance();
        var sampleProduct = products.getAll().getFirst();
        var sampleInvoice = InvoiceRepository.getInstance().getAll().getFirst();
        var sampleImport = ImportRepository.getInstance().getAll().getFirst();
        var created = new ProductDTO(null, "TEST-" + UUID.randomUUID(), 0, BigDecimal.ZERO, BigDecimal.ZERO,
                sampleProduct.getStatusId(), null, null, sampleProduct.getCategoryId());
        assertTrue(products.insert(created));
        String id = created.getId();
        assertTrue(Integer.parseInt(id) > Integer.parseInt(sampleProduct.getId()));

        var receipt = new ImportDTO(0, null, sampleImport.getEmployeeId(),
                sampleImport.getSupplierId(), BigDecimal.valueOf(20), sampleImport.getStatusId());
        var received = new DetailImportDTO(0, id, 2, BigDecimal.valueOf(50),
                BigDecimal.TEN, BigDecimal.valueOf(20), false);
        var importResult = ImportService.getInstance().insertFullImport(receipt, List.of(received));
        assertTrue(importResult.isSuccess(), importResult.getMessage());
        var approval = ImportService.getInstance().approveImport(receipt.getId());
        assertTrue(approval.isSuccess(), approval.getMessage());
        assertTrue(DetailImportRepository.getInstance().getAllDetailImportByImportId(receipt.getId()).getFirst().isPushed());
        assertNotEquals(receipt.getStatusId(), ImportRepository.getInstance().getById(receipt.getId()).getStatusId());
        assertEquals(2, products.getById(id).getStockQuantity());
        assertEquals(0, BigDecimal.valueOf(15).compareTo(products.getById(id).getSellingPrice()));

        var nextReceipt = new ImportDTO(0, null, sampleImport.getEmployeeId(),
                sampleImport.getSupplierId(), BigDecimal.valueOf(60), sampleImport.getStatusId());
        var nextBatch = new DetailImportDTO(0, id, 3, BigDecimal.valueOf(50),
                BigDecimal.valueOf(20), BigDecimal.valueOf(60), false);
        assertTrue(ImportService.getInstance().insertFullImport(nextReceipt, List.of(nextBatch)).isSuccess());
        assertTrue(ImportService.getInstance().approveImport(nextReceipt.getId()).isSuccess());
        assertFalse(DetailImportRepository.getInstance().getAllDetailImportByImportId(nextReceipt.getId()).getFirst().isPushed());

        var invoice = new InvoiceDTO(0, null, sampleInvoice.getEmployeeId(),
                sampleInvoice.getCustomerId(), null, BigDecimal.ZERO, BigDecimal.valueOf(30), sampleInvoice.getStatusId());
        var line = new DetailInvoiceDTO(0, id, 2, BigDecimal.valueOf(15), BigDecimal.ZERO, BigDecimal.valueOf(30));
        var sale = InvoiceService.getInstance().insertFullInvoice(invoice, List.of(line));
        assertTrue(sale.isSuccess(), sale.getMessage());
        assertEquals(3, products.getById(id).getStockQuantity());
        assertEquals(0, BigDecimal.valueOf(30).compareTo(products.getById(id).getSellingPrice()));
        assertTrue(DetailImportRepository.getInstance().getAllDetailImportByImportId(nextReceipt.getId()).getFirst().isPushed());
        var sold = DetailInvoiceRepository.getInstance().getAllDetailInvoiceByInvoiceId(invoice.getId()).getFirst();
        assertEquals(0, BigDecimal.TEN.compareTo(sold.getCostPrice()));
    }

}

