package com.legoshop.service;

import com.legoshop.util.AppMessages;

import com.legoshop.dto.BUSResult;
import com.legoshop.dto.ProductDisplayForImportDTO;
import com.legoshop.enums.BUSOperationResult;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.legoshop.service.ProductService;

import java.awt.Desktop;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Template Generator Service
 * Tạo file Excel template có thể tái sử dụng cho các module khác nhau
 * + Tự động tạo timestamped file name
 * + Tự động open file
 * + Return BUSResult
 */
public class TemplateGeneratorService {
    private static final TemplateGeneratorService INSTANCE = new TemplateGeneratorService();

    private TemplateGeneratorService() {
    }

    public static TemplateGeneratorService getInstance() {
        return INSTANCE;
    }

    /**
     * Generates Employee Import Template
     * Dùng cho: EmployeeController.handleDownloadTemplate()
     *
     * @return BUSResult with success status and file name
     */
    public BUSResult generateEmployeeImportTemplate() {
        return generateEmployeeImportTemplate(null);
    }

    public BUSResult generateEmployeeImportTemplate(File targetFile) {
        try {
            XSSFWorkbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("Employee");

            // Headers: FirstName, LastName, Phone, Email, DateOfBirth, Gender, ...
            String[] headers = { "Họ đệm", "Tên", "SĐT", "Email", "Ngày sinh",
                    AppMessages.text("ui.excel.gender"), AppMessages.text("ui.templategenerator.code.department"), AppMessages.text("ui.templategenerator.code.4"), AppMessages.text("ui.templategenerator.code.3"), AppMessages.text("ui.templategenerator.code.2"),
                    AppMessages.text("ui.templategenerator.code"), AppMessages.text("ui.templategenerator.message.2"), AppMessages.text("ui.templategenerator.message.3"),
                    AppMessages.text("ui.templategenerator.for"), AppMessages.text("ui.templategenerator.number"), AppMessages.text("ui.templategenerator.account"), AppMessages.text("ui.role.code.role") };

            // Create header row with style
            Row headerRow = sheet.createRow(0);
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // Sample data rows
            String[][] sampleData = {
                    { AppMessages.text("ui.templategenerator.message.5"), "An", "0987123456", "van.an@gmail.com", "01/01/1995",
                            "Nam", "1", "1", "BH123456", "BHXH123456", "BN123456", "Y", "Y", "N", "2", "vanan", "2" },
                    { AppMessages.text("ui.templategenerator.message.4"), AppMessages.text("ui.templategenerator.message"), "0912345678", "bi.binh@gmail.com", "15/05/1996",
                            "Nữ", "2", "2", "0", "0", "0", "N", "Y", "Y", "0", "thibinh", "2" }
            };

            for (int rowIndex = 0; rowIndex < sampleData.length; rowIndex++) {
                Row row = sheet.createRow(rowIndex + 1);
                for (int colIndex = 0; colIndex < sampleData[rowIndex].length; colIndex++) {
                    Cell cell = row.createCell(colIndex);
                    cell.setCellValue(sampleData[rowIndex][colIndex]);
                }
            }

            // Auto-size columns
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            File file;
            if (targetFile != null) {
                File parent = targetFile.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                file = targetFile;
            } else {
                String folderName = "template";
                File folder = new File(folderName);
                if (!folder.exists()) {
                    folder.mkdirs();
                }
                String timestamp = LocalDateTime.now()
                        .format(DateTimeFormatter.ofPattern("dd-MM-yyyy_HH-mm-ss"));
                file = new File(folder, "EmployeeTemplate_" + timestamp + ".xlsx");
            }
            String fileName = file.getName();

            try (FileOutputStream fos = new FileOutputStream(file)) {
                workbook.write(fos);
            }

            // Open file
            if (file.exists() && Desktop.isDesktopSupported()) {
                try {
                    Desktop.getDesktop().open(file);
                } catch (Exception e) {
                    // Silent fail if cannot open file
                }
            }
            workbook.close();
            return new BUSResult(BUSOperationResult.SUCCESS,
                    AppMessages.text("template-generator-service.employee-template.create.success") + fileName);

        } catch (IOException e) {
            System.err.println("Lỗi tạo template nhân viên: " + e.getMessage());
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("template-generator-service.template.create.failed") + e.getMessage());
        }
    }

    /**
     * Generates Import (Product) Template
     * Gọi ProductService để lấy danh sách sản phẩm hợp lệ
     * Dùng cho: ImportController.handleDownloadTemplate()
     *
     * @return BUSResult with success status and file name
     */
    public BUSResult generateImportTemplate() {
        return generateImportTemplate(null);
    }

    public BUSResult generateImportTemplate(File targetFile) {
        try {
            XSSFWorkbook workbook = new XSSFWorkbook();
            List<ProductDisplayForImportDTO> validProducts = ProductService.getInstance()
                    .getAllActive(); // Ví dụ: lấy sản phẩm có status_id = 1
            // Sheet 1: Import form cho user nhập dữ liệu
            Sheet sheet = workbook.createSheet("Import");

            // Headers
            String[] headers = { "Mã SP", "Số lượng", "Giá nhập", "Lợi nhuận (%)" };

            // Create header row with style
            Row headerRow = sheet.createRow(0);
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // Sample data rows
            String[][] sampleData = {
                    { "1", "10", "150000", "30" },
                    { "2", "5", "200000", "25" },
                    { "3", "8", "75000", "40" }
            };

            for (int rowIndex = 0; rowIndex < sampleData.length; rowIndex++) {
                Row row = sheet.createRow(rowIndex + 1);
                for (int colIndex = 0; colIndex < sampleData[rowIndex].length; colIndex++) {
                    Cell cell = row.createCell(colIndex);
                    String value = sampleData[rowIndex][colIndex];

                    try {
                        double numValue = Double.parseDouble(value);
                        cell.setCellValue(numValue);
                    } catch (NumberFormatException e) {
                        cell.setCellValue(value);
                    }
                }
            }

            // Auto-size columns
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            // Sheet 2: Valid Products - danh sách sản phẩm hợp lệ để copy ID
            Sheet validProductsSheet = workbook.createSheet("Valid Products");

            // Create header for valid products sheet
            String[] validProductHeaders = { "Mã SP", "Tên Sản Phẩm", "Kho", "Giá nhập" };
            Row validHeaderRow = validProductsSheet.createRow(0);

            CellStyle validHeaderStyle = workbook.createCellStyle();
            Font validHeaderFont = workbook.createFont();
            validHeaderFont.setBold(true);
            validHeaderFont.setColor(IndexedColors.WHITE.getIndex());
            validHeaderStyle.setFont(validHeaderFont);
            validHeaderStyle.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
            validHeaderStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            for (int i = 0; i < validProductHeaders.length; i++) {
                Cell cell = validHeaderRow.createCell(i);
                cell.setCellValue(validProductHeaders[i]);
                cell.setCellStyle(validHeaderStyle);
            }

            // Add valid products data
            for (int rowIndex = 0; rowIndex < validProducts.size(); rowIndex++) {
                ProductDisplayForImportDTO product = validProducts.get(rowIndex);
                Row row = validProductsSheet.createRow(rowIndex + 1);

                Cell cell0 = row.createCell(0);
                cell0.setCellValue(product.getId());

                Cell cell1 = row.createCell(1);
                cell1.setCellValue(product.getName());

                Cell cell2 = row.createCell(2);
                cell2.setCellValue(product.getStockQuantity());

                Cell cell3 = row.createCell(3);
                cell3.setCellValue(product.getImportPrice().doubleValue());
            }

            // Auto-size columns for valid products sheet
            for (int i = 0; i < validProductHeaders.length; i++) {
                validProductsSheet.autoSizeColumn(i);
            }

            File file;
            if (targetFile != null) {
                File parent = targetFile.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                file = targetFile;
            } else {
                String folderName = "template";
                File folder = new File(folderName);
                if (!folder.exists()) {
                    folder.mkdirs();
                }
                String timestamp = LocalDateTime.now()
                        .format(DateTimeFormatter.ofPattern("dd-MM-yyyy_HH-mm-ss"));
                file = new File(folder, "ImportTemplate_" + timestamp + ".xlsx");
            }
            String fileName = file.getName();

            try (FileOutputStream fos = new FileOutputStream(file)) {
                workbook.write(fos);
            }

            // Open file
            if (file.exists() && Desktop.isDesktopSupported()) {
                try {
                    Desktop.getDesktop().open(file);
                } catch (Exception e) {
                    // Silent fail if cannot open file
                }
            }
            workbook.close();
            return new BUSResult(BUSOperationResult.SUCCESS,
                    AppMessages.text("template-generator-service.purchase-template.create.success") + fileName);

        } catch (IOException e) {
            System.err.println("Lỗi tạo template nhập hàng: " + e.getMessage());
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("template-generator-service.template.create.failed") + e.getMessage());
        }
    }
}
