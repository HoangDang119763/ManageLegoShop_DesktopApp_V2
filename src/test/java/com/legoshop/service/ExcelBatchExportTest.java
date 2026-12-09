package com.legoshop.service;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExcelBatchExportTest {
    @TempDir
    Path directory;

    @Test
    void streamsRowsBeyondTheWorkbookWindowAndPreservesNumericCells() throws Exception {
        Path file = directory.resolve("batch.xlsx");
        int count = ExcelService.getInstance().<Integer>exportRows(file.toString(), List.of("ID"),
                sink -> IntStream.rangeClosed(1, 511).forEach(sink::accept),
                (row, id) -> row.createCell(0).setCellValue(id), false);
        assertEquals(511, count);
        try (var input = Files.newInputStream(file); var book = new XSSFWorkbook(input)) {
            var sheet = book.getSheet("Source");
            assertEquals("ID", sheet.getRow(0).getCell(0).getStringCellValue());
            for (int index : new int[] {1, 250, 251, 511}) {
                assertEquals(index, sheet.getRow(index).getCell(0).getNumericCellValue());
            }
            assertEquals(511, sheet.getLastRowNum());
        }
    }
}
