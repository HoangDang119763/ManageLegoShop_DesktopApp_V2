package com.legoshop.service;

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
            "Tên nhà cung cấp", "Số điện thoại", "Email", "Địa chỉ");
    private static final List<String> EXPORT_HEADERS = List.of(
            "Mã NCC", "Tên nhà cung cấp", "Số điện thoại", "Email", "Địa chỉ", "Trạng thái");

    private SupplierWorkbook() {
    }

    public static BUSResult writeTemplate(File file) {
        try {
            List<List<String>> sampleRows = List.of(
                    List.of("Nhà cung cấp Lego VN", "0901234567", "contact@legovn.com", "123 Lê Lợi, Quận 1, TP.HCM")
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
            return new BUSResult(BUSOperationResult.SUCCESS, "Đã lưu file mẫu nhà cung cấp: " + file.getName());
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, "Lỗi tạo file mẫu nhà cung cấp: " + e.getMessage());
        }
    }

    public static BUSResult export(File file) {
        try {
            List<SupplierDTO> suppliers = SupplierService.getInstance().getAll();
            if (suppliers == null || suppliers.isEmpty()) {
                return new BUSResult(BUSOperationResult.FAIL, "Không có dữ liệu nhà cung cấp để xuất.");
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
            return new BUSResult(BUSOperationResult.SUCCESS, "Xuất danh sách nhà cung cấp thành công!");
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, "Lỗi xuất Excel nhà cung cấp: " + e.getMessage());
        }
    }

    public static BUSResult importFile(File file) {
        try (var workbook = WorkbookFactory.create(file)) {
            if (workbook.getNumberOfSheets() == 0 || workbook.getSheetAt(0).getRow(0) == null) {
                return new BUSResult(BUSOperationResult.INVALID_DATA, "File Excel không hợp lệ hoặc không có tiêu đề.");
            }
            var sheet = workbook.getSheetAt(0);
            var formatter = new DataFormatter(Locale.ROOT);
            Row header = sheet.getRow(0);
            for (int i = 0; i < IMPORT_HEADERS.size(); i++) {
                if (!IMPORT_HEADERS.get(i).equals(formatter.formatCellValue(header.getCell(i)).trim())) {
                    return new BUSResult(BUSOperationResult.INVALID_DATA,
                            "Tiêu đề cột không đúng mẫu (cần: " + String.join(", ", IMPORT_HEADERS) + ").");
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
                        errors.add("Dòng " + (row.getRowNum() + 1) + ": " + res.getMessage());
                    }
                }
            }

            if (imported == 0) {
                String detail = errors.isEmpty() ? "File không có dữ liệu hợp lệ." : String.join("\n", errors);
                return new BUSResult(BUSOperationResult.INVALID_DATA, detail);
            }
            String msg = "Đã nhập " + imported + " nhà cung cấp" + (skipped > 0 ? " (bỏ qua " + skipped + " dòng lỗi/trùng)." : ".");
            return new BUSResult(BUSOperationResult.SUCCESS, msg);
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, "Lỗi đọc file Excel: " + e.getMessage());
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
