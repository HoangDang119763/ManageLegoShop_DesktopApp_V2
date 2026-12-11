package com.legoshop.service;

import com.legoshop.util.AppMessages;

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
            AppMessages.text("ui.customerworkbook.middle.name"), AppMessages.text("ui.customerworkbook.name"), AppMessages.text("ui.customerworkbook.birth.date.2"), AppMessages.text("ui.customerworkbook.phone"), AppMessages.text("ui.customerworkbook.address"));
    private static final List<String> EXPORT_HEADERS = List.of(
            AppMessages.text("ui.customerworkbook.code"), AppMessages.text("ui.customerworkbook.middle.name"), AppMessages.text("ui.customerworkbook.name"), AppMessages.text("ui.customerworkbook.birth.date"), AppMessages.text("ui.customerworkbook.phone"), AppMessages.text("ui.customerworkbook.address"), AppMessages.text("ui.customerworkbook.status"));

    private CustomerWorkbook() {
    }

    public static BUSResult writeTemplate(File file) {
        try {
            List<List<String>> sampleRows = List.of(
                    List.of(AppMessages.text("ui.customerworkbook.message.2"), "An", "15/05/1998", "0909123456", AppMessages.text("ui.customerworkbook.message"))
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
            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("ui.customerworkbook.saved.template.customer") + file.getName());
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("ui.customerworkbook.error.create.file.template.customer") + e.getMessage());
        }
    }

    public static BUSResult export(File file) {
        try {
            List<CustomerDTO> customers = CustomerService.getInstance().getAll();
            if (customers == null || customers.isEmpty()) {
                return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("ui.customerworkbook.no.data.customer.export"));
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
            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("ui.customerworkbook.export.success"));
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("ui.customerworkbook.error.export.excel.customer") + e.getMessage());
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
                            errors.add(AppMessages.text("ui.customerworkbook.row") + (row.getRowNum() + 1) + AppMessages.text("ui.customerworkbook.birth.date.no.correct.format"));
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
                        errors.add(AppMessages.text("ui.customerworkbook.row") + (row.getRowNum() + 1) + ": " + res.getMessage());
                    }
                }
            }

            if (imported == 0) {
                String detail = errors.isEmpty() ? AppMessages.text("ui.customerworkbook.no.data.valid") : String.join("\n", errors);
                return new BUSResult(BUSOperationResult.INVALID_DATA, detail);
            }
            String msg = AppMessages.text("ui.customerworkbook.imported") + imported + AppMessages.text("ui.customerworkbook.customer") + (skipped > 0 ? AppMessages.text("ui.customerworkbook.skip") + skipped + AppMessages.text("ui.customerworkbook.row.error.duplicate") : ".");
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
