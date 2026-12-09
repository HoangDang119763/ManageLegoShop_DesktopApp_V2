package com.legoshop.repository;

import com.legoshop.service.ImportService;
import com.legoshop.service.InvoiceService;
import com.legoshop.service.StatusService;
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

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_TESTS", matches = "true")
@SpringBootTest(classes = DesktopSpringConfiguration.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE)
class PostgreSqlMigrationTest {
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

