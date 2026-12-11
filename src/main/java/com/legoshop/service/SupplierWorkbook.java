package com.legoshop.service;

import com.legoshop.util.AppMessages;

import com.legoshop.dto.BUSResult;
import com.legoshop.dto.SupplierDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.enums.Status;
import com.legoshop.enums.StatusType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Template / Import / Export Excel workbook support for Supplier module.
 */
public final class SupplierWorkbook {

    private static final List<String> IMPORT_HEADERS = List.of(
            AppMessages.text("ui.supplierworkbook.name.supplier"), AppMessages.text("ui.customerworkbook.phone"), "Email", AppMessages.text("ui.customerworkbook.address"));
    private static final List<String> EXPORT_HEADERS = List.of(
            AppMessages.text("ui.supplierworkbook.code"), AppMessages.text("ui.supplierworkbook.name.supplier"), AppMessages.text("ui.customerworkbook.phone"), "Email", AppMessages.text("ui.customerworkbook.address"), AppMessages.text("ui.customerworkbook.status"));

    private SupplierWorkbook() {
    }

    public static BUSResult writeTemplate(File file) {
        try {
            List<List<String>> sampleRows = List.of(
                    List.of(AppMessages.text("ui.supplierworkbook.supplier.lego"), "0901234567", "contact@legovn.com", AppMessages.text("ui.supplierworkbook.123.error.1"))
            );
            ExcelService.getInstance().<List<String>>exportRows(
                    file.getAbsolutePath(),
                    IMPORT_HEADERS,
                    sink -> sampleRows.forEach(sink),
                    (row, vals) -> {
                        for (int i = 0; i < vals.size(); i++) {
                            row.createCell(i).setCellValue(vals.get(i));
                        }
                    },
                    true);
            openFileIfSupported(file);
            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("ui.supplierworkbook.saved.template.supplier") + file.getName());
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("ui.supplierworkbook.error.create.file.template.supplier") + e.getMessage());
        }
    }

    public static BUSResult export(File file) {
        try {
            List<SupplierDTO> suppliers = SupplierService.getInstance().getAll();
            if (suppliers == null || suppliers.isEmpty()) {
                return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("ui.supplierworkbook.no.data.supplier"));
            }
            StatusService statusService = StatusService.getInstance();
            ExcelService.getInstance().<SupplierDTO>exportRows(
                    file.getAbsolutePath(),
                    EXPORT_HEADERS,
                    sink -> suppliers.forEach(sink),
                    (row, s) -> {
                        row.createCell(0).setCellValue(s.getId());
                        row.createCell(1).setCellValue(s.getName() != null ? s.getName() : "");
                        row.createCell(2).setCellValue(s.getPhone() != null ? s.getPhone() : "");
                        row.createCell(3).setCellValue(s.getEmail() != null ? s.getEmail() : "");
                        row.createCell(4).setCellValue(s.getAddress() != null ? s.getAddress() : "");
                        var st = statusService.getById(s.getStatusId());
                        row.createCell(5).setCellValue(st != null ? st.getDescription() : "");
                    },
                    true);
            openFileIfSupported(file);
            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("ui.supplierworkbook.export.success"));
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("ui.supplierworkbook.error.export.excel.supplier") + e.getMessage());
        }
    }

    public static BUSResult importFile(File file) {
        try (var workbook = WorkbookFactory.create(file)) {
            if (workbook.getNumberOfSheets() == 0 || workbook.getSheetAt(0).getRow(0) == null) {
                return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.text("ui.customerworkbook.excel.invalid.or.none"));
            }
            var sheet = workbook.getSheetAt(0);
            var formatter = new DataFormatter(Locale.ROOT);
            Row header = sheet.getRow(0);
            for (int i = 0; i < IMPORT_HEADERS.size(); i++) {
                if (!IMPORT_HEADERS.get(i).equals(formatter.formatCellValue(header.getCell(i)).trim())) {
                    return new BUSResult(BUSOperationResult.INVALID_DATA,
                            AppMessages.text("ui.customerworkbook.header.column.no.correct.template.required") + String.join(", ", IMPORT_HEADERS) + ").");
                }
            }

            int activeStatusId = StatusService.getInstance()
                    .getByTypeAndStatusName(StatusType.SUPPLIER, Status.Supplier.ACTIVE).getId();
            SupplierService supplierService = SupplierService.getInstance();
            int imported = 0;
            int skipped = 0;
            List<String> errors = new ArrayList<>();

            for (Row row : sheet) {
                if (row.getRowNum() == 0) continue;
                String name = formatter.formatCellValue(row.getCell(0)).trim();
                String phone = formatter.formatCellValue(row.getCell(1)).trim();
                String email = formatter.formatCellValue(row.getCell(2)).trim();
                String address = formatter.formatCellValue(row.getCell(3)).trim();
                if (name.isBlank() && phone.isBlank() && email.isBlank() && address.isBlank()) continue;

                SupplierDTO dto = new SupplierDTO(0, name, phone, address, email, activeStatusId);
                BUSResult res = supplierService.insert(dto);
                if (res.isSuccess()) {
                    imported++;
                } else {
                    skipped++;
                    if (errors.size() < 5) {
                        errors.add(AppMessages.text("ui.customerworkbook.row") + (row.getRowNum() + 1) + ": " + res.getMessage());
                    }
                }
            }

            if (imported == 0) {
                String detail = errors.isEmpty() ? AppMessages.text("ui.customerworkbook.no.data.valid") : String.join("\n", errors);
                return new BUSResult(BUSOperationResult.INVALID_DATA, detail);
            }
            String msg = AppMessages.text("ui.customerworkbook.imported") + imported + AppMessages.text("ui.supplierworkbook.supplier") + (skipped > 0 ? AppMessages.text("ui.customerworkbook.skip") + skipped + AppMessages.text("ui.customerworkbook.row.error.duplicate") : ".");
            return new BUSResult(BUSOperationResult.SUCCESS, msg);
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("ui.customerworkbook.error.read.file.excel") + e.getMessage());
        }
    }

    private static void openFileIfSupported(File file) {
        if (file != null && file.exists() && Desktop.isDesktopSupported()) {
            try {
                Desktop.getDesktop().open(file);
            } catch (Exception ignored) {
            }
        }
    }
}
