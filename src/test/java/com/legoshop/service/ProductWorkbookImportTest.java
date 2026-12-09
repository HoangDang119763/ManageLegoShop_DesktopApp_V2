package com.legoshop.service;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductWorkbookImportTest {
    @TempDir
    Path directory;

    @Test
    void generatedTemplateCanBeFilledAndReadByTheImporter() throws Exception {
        var template = directory.resolve("template.xlsx");
        var filled = directory.resolve("filled.xlsx");
        ProductWorkbookImport.writeTemplate(template.toFile());
        assertTrue(ProductWorkbookImport.read(template.toFile(), java.util.Map.of()).isEmpty());
        try (var input = Files.newInputStream(template); var workbook = new XSSFWorkbook(input);
                var output = Files.newOutputStream(filled)) {
            var row = workbook.getSheetAt(0).createRow(1);
            row.createCell(0).setCellValue("Bộ xếp hình");
            row.createCell(1).setCellValue("  TECHNIC ");
            row.createCell(2).setCellValue(12000.50);
            var unknown = workbook.getSheetAt(0).createRow(2);
            unknown.createCell(0).setCellValue("Sản phẩm chưa phân loại");
            unknown.createCell(1).setCellValue("Thể loại chưa tồn tại");
            unknown.createCell(2).setCellValue(100);
            workbook.write(output);
        }
        var products = ProductWorkbookImport.read(filled.toFile(), java.util.Map.of("technic", 3));
        assertEquals(2, products.size());
        assertEquals(3, products.getFirst().getCategoryId());
        assertEquals(1, products.getLast().getCategoryId());
        assertEquals(12000.50, products.getFirst().getSellingPrice().doubleValue());
    }
}
