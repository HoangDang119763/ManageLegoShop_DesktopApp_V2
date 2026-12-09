package com.legoshop.service;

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
            "Mã KM", "Tên chương trình", "Loại (0: % / 1: Tiền cố định)",
            "Ngày bắt đầu (dd/MM/yyyy)", "Ngày kết thúc (dd/MM/yyyy)",
            "Hóa đơn tối thiểu", "Mức giảm");
    private static final List<String> EXPORT_HEADERS = List.of(
            "Mã KM", "Tên chương trình", "Loại KM", "Ngày bắt đầu", "Ngày kết thúc");

    private DiscountWorkbook() {
    }

    public static BUSResult writeTemplate(File file) {
        try {
            LocalDate start = LocalDate.now().plusDays(1);
            LocalDate end = start.plusDays(14);
            List<List<String>> sampleRows = List.of(
                    List.of("SALE2026", "Khuyến mãi cuối tuần", "1", start.format(DATE_FMT), end.format(DATE_FMT), "100000", "15000"),
                    List.of("SALE2026", "Khuyến mãi cuối tuần", "1", start.format(DATE_FMT), end.format(DATE_FMT), "300000", "50000")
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
            return new BUSResult(BUSOperationResult.SUCCESS, "Đã lưu file mẫu khuyến mãi: " + file.getName());
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, "Lỗi tạo file mẫu khuyến mãi: " + e.getMessage());
        }
    }

    public static BUSResult export(File file) {
        try {
            List<DiscountDTO> discounts = DiscountService.getInstance().getAll();
            if (discounts == null || discounts.isEmpty()) {
                return new BUSResult(BUSOperationResult.FAIL, "Không có dữ liệu khuyến mãi để xuất.");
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
            return new BUSResult(BUSOperationResult.SUCCESS, "Xuất danh sách khuyến mãi thành công!");
        } catch (IOException e) {
            return new BUSResult(BUSOperationResult.FAIL, "Lỗi xuất Excel khuyến mãi: " + e.getMessage());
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
                        errors.add("Dòng " + (row.getRowNum() + 1) + ": Dữ liệu không hợp lệ (" + ex.getMessage() + ").");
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
                        errors.add("Mã " + entry.getKey() + ": " + res.getMessage());
                    }
                }
            }

            if (imported == 0) {
                String detail = errors.isEmpty() ? "File không có dữ liệu hợp lệ." : String.join("\n", errors);
                return new BUSResult(BUSOperationResult.INVALID_DATA, detail);
            }
            String msg = "Đã nhập " + imported + " chương trình khuyến mãi"
                    + (skipped > 0 ? " (bỏ qua " + skipped + " dòng/mã lỗi hoặc trùng)." : ".");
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
