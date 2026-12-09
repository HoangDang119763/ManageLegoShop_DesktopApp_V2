package com.legoshop.service;

import com.legoshop.dto.BUSResult;
import com.legoshop.dto.CustomerDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.enums.Status;
import com.legoshop.enums.StatusType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Template / Import / Export Excel workbook support for Customer module.
 */
public final class CustomerWorkbook {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<String> IMPORT_HEADERS = List.of(
            "Họ đệm", "Tên", "Ngày sinh (dd/MM/yyyy)", "Số điện thoại", "Địa chỉ");
    private static final List<String> EXPORT_HEADERS = List.of(
            "Mã KH", "Họ đệm", "Tên", "Ngày sinh", "Số điện thoại", "Địa chỉ", "Trạng thái");

    private CustomerWorkbook() {
    }

    public static BUSResult writeTemplate(File file) {
        try {
            List<List<String>> sampleRows = List.of(
                    List.of("Nguyễn Văn", "An", "15/05/1998", "0909123456", "45 Nguyễn Huệ, Quận 1, TP.HCM")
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
            return new BUSResult(BUSOperationResult.SUCCESS, "Đã lưu file mẫu khách hàng: " + file.getName());
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, "Lỗi tạo file mẫu khách hàng: " + e.getMessage());
        }
    }

    public static BUSResult export(File file) {
        try {
            List<CustomerDTO> customers = CustomerService.getInstance().getAll();
            if (customers == null || customers.isEmpty()) {
                return new BUSResult(BUSOperationResult.FAIL, "Không có dữ liệu khách hàng để xuất.");
            }
            StatusService statusService = StatusService.getInstance();
            ExcelService.getInstance().<CustomerDTO>exportRows(
                    file.getAbsolutePath(),
                    EXPORT_HEADERS,
                    sink -> customers.forEach(sink),
                    (row, c) -> {
                        row.createCell(0).setCellValue(c.getId());
                        row.createCell(1).setCellValue(c.getFirstName() != null ? c.getFirstName() : "");
                        row.createCell(2).setCellValue(c.getLastName() != null ? c.getLastName() : "");
                        row.createCell(3).setCellValue(c.getDateOfBirth() != null ? c.getDateOfBirth().format(DATE_FMT) : "");
                        row.createCell(4).setCellValue(c.getPhone() != null ? c.getPhone() : "");
                        row.createCell(5).setCellValue(c.getAddress() != null ? c.getAddress() : "");
                        var st = statusService.getById(c.getStatusId());
                        row.createCell(6).setCellValue(st != null ? st.getDescription() : "");
                    },
                    true);
            openFileIfSupported(file);
            return new BUSResult(BUSOperationResult.SUCCESS, "Xuất danh sách khách hàng thành công!");
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, "Lỗi xuất Excel khách hàng: " + e.getMessage());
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
                    .getByTypeAndStatusName(StatusType.CUSTOMER, Status.Customer.ACTIVE).getId();
            CustomerService customerService = CustomerService.getInstance();
            int imported = 0;
            int skipped = 0;
            List<String> errors = new ArrayList<>();

            for (Row row : sheet) {
                if (row.getRowNum() == 0) continue;
                String firstName = formatter.formatCellValue(row.getCell(0)).trim();
                String lastName = formatter.formatCellValue(row.getCell(1)).trim();
                String dobStr = formatter.formatCellValue(row.getCell(2)).trim();
                String phone = formatter.formatCellValue(row.getCell(3)).trim();
                String address = formatter.formatCellValue(row.getCell(4)).trim();
                if (firstName.isBlank() && lastName.isBlank() && phone.isBlank()) continue;

                LocalDate dob = null;
                if (!dobStr.isBlank()) {
                    try {
                        dob = LocalDate.parse(dobStr, DATE_FMT);
                    } catch (DateTimeParseException ex) {
                        skipped++;
                        if (errors.size() < 5) {
                            errors.add("Dòng " + (row.getRowNum() + 1) + ": Ngày sinh không đúng định dạng dd/MM/yyyy.");
                        }
                        continue;
                    }
                }

                CustomerDTO dto = new CustomerDTO(0, firstName, lastName, phone, address, dob, activeStatusId);
                BUSResult res = customerService.insert(dto);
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
            String msg = "Đã nhập " + imported + " khách hàng" + (skipped > 0 ? " (bỏ qua " + skipped + " dòng lỗi/trùng)." : ".");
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
