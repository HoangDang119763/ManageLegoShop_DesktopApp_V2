package com.legoshop.service;

import com.legoshop.util.AppMessages;

import com.legoshop.dto.BUSResult;
import com.legoshop.dto.DetailDiscountDTO;
import com.legoshop.dto.DiscountDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.enums.DiscountType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Template / Import / Export Excel workbook support for Discount module.
 */
public final class DiscountWorkbook {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<String> IMPORT_HEADERS = List.of(
            AppMessages.text("ui.discountworkbook.code.2"), AppMessages.text("ui.discountworkbook.name"), AppMessages.text("ui.discountworkbook.type.0.1.money.yes"),
            AppMessages.text("ui.discountworkbook.start.date"), AppMessages.text("ui.discountworkbook.end.date"),
            AppMessages.text("ui.discountworkbook.invoice.minimum"), AppMessages.text("ui.discountworkbook.message"));
    private static final List<String> EXPORT_HEADERS = List.of(
            AppMessages.text("ui.discountworkbook.code.2"), AppMessages.text("ui.discountworkbook.name"), AppMessages.text("ui.discountworkbook.type"), AppMessages.text("ui.statistic.start.date"), AppMessages.text("ui.statistic.end.date"));

    private DiscountWorkbook() {
    }

    public static BUSResult writeTemplate(File file) {
        try {
            LocalDate start = LocalDate.now().plusDays(1);
            LocalDate end = start.plusDays(14);
            List<List<String>> sampleRows = List.of(
                    List.of("SALE2026", AppMessages.text("ui.discountworkbook.promotion.last"), "1", start.format(DATE_FMT), end.format(DATE_FMT), "100000", "15000"),
                    List.of("SALE2026", AppMessages.text("ui.discountworkbook.promotion.last"), "1", start.format(DATE_FMT), end.format(DATE_FMT), "300000", "50000")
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
            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("ui.discountworkbook.saved.template.promotion") + file.getName());
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("ui.discountworkbook.error.create.file.template.promotion") + e.getMessage());
        }
    }

    public static BUSResult export(File file) {
        try {
            List<DiscountDTO> discounts = DiscountService.getInstance().getAll();
            if (discounts == null || discounts.isEmpty()) {
                return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("ui.discountworkbook.no.data.promotion.export"));
            }
            ExcelService.getInstance().<DiscountDTO>exportRows(
                    file.getAbsolutePath(),
                    EXPORT_HEADERS,
                    sink -> discounts.forEach(sink),
                    (row, d) -> {
                        row.createCell(0).setCellValue(d.getCode() != null ? d.getCode() : "");
                        row.createCell(1).setCellValue(d.getName() != null ? d.getName() : "");
                        row.createCell(2).setCellValue(DiscountType.fromCode(d.getType()).getDisplayName());
                        row.createCell(3).setCellValue(d.getStartDate() != null ? d.getStartDate().format(DATE_FMT) : "");
                        row.createCell(4).setCellValue(d.getEndDate() != null ? d.getEndDate().format(DATE_FMT) : "");
                    },
                    true);
            openFileIfSupported(file);
            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("ui.discountworkbook.export.success"));
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("ui.discountworkbook.error.export.excel.promotion") + e.getMessage());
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

            Map<String, DiscountDTO> masters = new LinkedHashMap<>();
            Map<String, List<DetailDiscountDTO>> detailsMap = new LinkedHashMap<>();
            List<String> errors = new ArrayList<>();
            int skipped = 0;

            for (Row row : sheet) {
                if (row.getRowNum() == 0) continue;
                String code = formatter.formatCellValue(row.getCell(0)).trim().toUpperCase(Locale.ROOT);
                String name = formatter.formatCellValue(row.getCell(1)).trim();
                String typeStr = formatter.formatCellValue(row.getCell(2)).trim();
                String startStr = formatter.formatCellValue(row.getCell(3)).trim();
                String endStr = formatter.formatCellValue(row.getCell(4)).trim();
                String minInvoiceStr = formatter.formatCellValue(row.getCell(5)).trim().replace(",", "");
                String amountStr = formatter.formatCellValue(row.getCell(6)).trim().replace(",", "");

                if (code.isBlank() && name.isBlank()) continue;

                try {
                    int type = Integer.parseInt(typeStr);
                    LocalDate start = LocalDate.parse(startStr, DATE_FMT);
                    LocalDate end = LocalDate.parse(endStr, DATE_FMT);
                    BigDecimal minInvoice = new BigDecimal(minInvoiceStr);
                    BigDecimal discountAmt = new BigDecimal(amountStr);

                    masters.putIfAbsent(code, new DiscountDTO(code, name, type, start, end));
                    detailsMap.computeIfAbsent(code, k -> new ArrayList<>())
                            .add(new DetailDiscountDTO(code, minInvoice, discountAmt));
                } catch (Exception ex) {
                    skipped++;
                    if (errors.size() < 5) {
                        errors.add(AppMessages.text("ui.customerworkbook.row") + (row.getRowNum() + 1) + AppMessages.text("ui.discountworkbook.data.invalid") + ex.getMessage() + ").");
                    }
                }
            }

            DiscountService discountService = DiscountService.getInstance();
            int imported = 0;
            for (Map.Entry<String, DiscountDTO> entry : masters.entrySet()) {
                BUSResult res = discountService.insertFullDiscount(entry.getValue(), detailsMap.get(entry.getKey()));
                if (res.isSuccess()) {
                    imported++;
                } else {
                    skipped++;
                    if (errors.size() < 5) {
                        errors.add(AppMessages.text("ui.discountworkbook.code") + entry.getKey() + ": " + res.getMessage());
                    }
                }
            }

            if (imported == 0) {
                String detail = errors.isEmpty() ? AppMessages.text("ui.customerworkbook.no.data.valid") : String.join("\n", errors);
                return new BUSResult(BUSOperationResult.INVALID_DATA, detail);
            }
            String msg = AppMessages.text("ui.customerworkbook.imported") + imported + AppMessages.text("ui.discountworkbook.promotion")
                    + (skipped > 0 ? AppMessages.text("ui.customerworkbook.skip") + skipped + AppMessages.text("ui.discountworkbook.row.code.error.or.duplicate") : ".");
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
