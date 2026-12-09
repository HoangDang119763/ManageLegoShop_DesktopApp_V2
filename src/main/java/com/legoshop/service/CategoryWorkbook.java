package com.legoshop.service;

import com.legoshop.dto.BUSResult;
import com.legoshop.dto.CategoryDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.enums.Status;
import com.legoshop.enums.StatusType;
import com.legoshop.repository.jdbc.JdbcBatch;
import com.legoshop.repository.jdbc.LegacyConnectionBridge;
import com.legoshop.repository.jdbc.SqlLoader;
import com.legoshop.util.AppMessages;
import com.legoshop.validation.ValidationUtils;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class CategoryWorkbook {
    private static final List<String> HEADERS = List.of("Tên thể loại");

    private CategoryWorkbook() {}

    public static void writeTemplate(File file) throws IOException {
        ExcelService.getInstance().<String>exportRows(file.getPath(), HEADERS, sink -> {}, (row, name) -> {}, true);
    }

    public static void export(File file) throws IOException {
        ExcelService.getInstance().<CategoryDTO>exportRows(file.getPath(), HEADERS,
                sink -> CategoryService.getInstance().getAll().forEach(sink),
                (row, category) -> row.createCell(0).setCellValue(category.getName()), true);
    }

    static List<String> read(File file) throws IOException {
        var formatter = new DataFormatter();
        var validator = ValidationUtils.getInstance();
        var names = new ArrayList<String>();
        try (var workbook = WorkbookFactory.create(file)) {
            if (workbook.getNumberOfSheets() == 0 || workbook.getSheetAt(0).getRow(0) == null
                    || !HEADERS.getFirst().equals(formatter.formatCellValue(
                            workbook.getSheetAt(0).getRow(0).getCell(0)).trim())) {
                throw new IllegalArgumentException(AppMessages.text("category.excel.header"));
            }
            for (var row : workbook.getSheetAt(0)) {
                if (row.getRowNum() == 0) continue;
                String name = validator.normalizeWhiteSpace(formatter.formatCellValue(row.getCell(0)));
                if (name.isBlank()) continue;
                if (!validator.validateVietnameseText100(name)) {
                    throw new IllegalArgumentException(AppMessages.text("category.excel.row").formatted(row.getRowNum() + 1));
                }
                names.add(name);
            }
        }
        return names;
    }

    public static BUSResult importFile(File file) {
        try {
            var existing = new HashSet<String>();
            CategoryService.getInstance().getAll().forEach(category ->
                    existing.add(ProductWorkbookImport.categoryKey(category.getName())));
            var names = read(file).stream().filter(name -> existing.add(ProductWorkbookImport.categoryKey(name))).toList();
            if (names.isEmpty()) {
                return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.text("category.excel.empty"));
            }
            int active = StatusService.getInstance().getByTypeAndStatusName(StatusType.CATEGORY, Status.Category.ACTIVE)
                    .getId();
            try (var connection = LegacyConnectionBridge.getInstance().getConnectionFactory().newConnection()) {
                connection.setAutoCommit(false);
                try (var statement = connection.prepareStatement(SqlLoader.sql("category/insert-import-row.sql"))) {
                    int pending = 0;
                    int size = JdbcBatch.importSize();
                    for (var name : names) {
                        statement.setString(1, name);
                        statement.setInt(2, active);
                        statement.addBatch();
                        if (++pending == size) {
                            JdbcBatch.execute(statement, pending);
                            pending = 0;
                        }
                    }
                    if (pending > 0) JdbcBatch.execute(statement, pending);
                    connection.commit();
                } catch (SQLException | RuntimeException error) {
                    connection.rollback();
                    throw error;
                }
            }
            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("category.excel.imported").formatted(names.size()));
        } catch (IllegalArgumentException invalid) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, invalid.getMessage());
        } catch (IOException | SQLException error) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("category.excel.failed"));
        }
    }
}
