package com.legoshop.service;

import com.legoshop.util.AppMessages;

import com.legoshop.repository.EmployeeRepository;
import com.legoshop.repository.ProductRepository;
import com.legoshop.service.EmployeeService;
import com.legoshop.service.ProductService;
import com.legoshop.dto.BUSResult;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.dto.EmployeeExcelDTO;
import com.legoshop.dto.ProductDTO;
import com.legoshop.dto.ProductDisplayDTO;
import com.legoshop.dto.StatisticDTO;
import com.legoshop.validation.ValidationUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xddf.usermodel.chart.AxisPosition;
import org.apache.poi.xddf.usermodel.chart.BarDirection;
import org.apache.poi.xddf.usermodel.chart.ChartTypes;
import org.apache.poi.xddf.usermodel.chart.LegendPosition;
import org.apache.poi.xddf.usermodel.chart.XDDFBarChartData;
import org.apache.poi.xddf.usermodel.chart.XDDFCategoryAxis;
import org.apache.poi.xddf.usermodel.chart.XDDFChartData;
import org.apache.poi.xddf.usermodel.chart.XDDFDataSource;
import org.apache.poi.xddf.usermodel.chart.XDDFDataSourcesFactory;
import org.apache.poi.xddf.usermodel.chart.XDDFNumericalDataSource;
import org.apache.poi.xddf.usermodel.chart.XDDFValueAxis;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.*;
import java.awt.Desktop;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import static java.time.LocalDate.now;

public class ExcelService {
    private static final ExcelService INSTANCE = new ExcelService();
    private final ExcelFileHandler fileHandler = new ExcelFileHandler();

    private ExcelService() {
    }

    public static ExcelService getInstance() {
        return INSTANCE;
    }

    /**
     * Generic method để export dữ liệu với custom header và row mapper
     * 
     * @param fileName  tên file cần lưu
     * @param headers   danh sách header (cột)
     * @param data      danh sách dữ liệu cần export
     * @param rowMapper function để map object sang Row
     * @param <T>       kiểu dữ liệu generic
     */
    public <T> void exportGeneric(String fileName, List<String> headers, List<T> data,
            BiConsumer<Row, T> rowMapper) throws IOException {
        exportRows(fileName, headers, data::forEach, rowMapper, true);
        openExport(fileName);
    }

    @FunctionalInterface
    interface ExportRows<T> {
        void read(Consumer<T> sink) throws SQLException;
    }

    <T> int exportRows(String fileName, List<String> headers, ExportRows<T> rows,
            BiConsumer<Row, T> rowMapper, boolean allowEmpty) throws IOException {
        Path destination = Path.of(fileName).toAbsolutePath();
        Path temporary = Files.createTempFile(destination.getParent(), "lego-export-", ".xlsx");
        var workbook = new SXSSFWorkbook(250);
        workbook.setCompressTempFiles(true);
        try (workbook) {
            var sheet = workbook.createSheet("Source");
            sheet.trackAllColumnsForAutoSizing();
            Row header = sheet.createRow(0);
            CellStyle style = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            style.setFont(font);
            style.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            for (int column = 0; column < headers.size(); column++) {
                Cell cell = header.createCell(column);
                cell.setCellValue(headers.get(column));
                cell.setCellStyle(style);
            }

            int[] nextRow = {1};
            rows.read(item -> rowMapper.accept(sheet.createRow(nextRow[0]++), item));
            if (nextRow[0] == 1 && !allowEmpty) {
                return 0;
            }
            for (int column = 0; column < headers.size(); column++) {
                sheet.autoSizeColumn(column);
            }
            try (var output = Files.newOutputStream(temporary)) {
                workbook.write(output);
            }
            Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            return nextRow[0] - 1;
        } catch (SQLException error) {
            throw new IOException("Could not read export rows", error);
        } finally {
            workbook.dispose();
            Files.deleteIfExists(temporary);
        }
    }

    private static void openExport(String fileName) throws IOException {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(new File(fileName));
        }
    }

    /**
     * Export danh sách nhân viên - trả về BUSResult
     */
    public BUSResult exportEmployeeToFileExcel() {
        return exportEmployeeToFileExcel(null);
    }

    public BUSResult exportEmployeeToFileExcel(File targetFile) {
        try {
            List<String> headers = Arrays.asList(
                    "ID", AppMessages.text("ui.excel.full.name"), AppMessages.text("ui.excel.gender"), AppMessages.text("ui.excel.message.3"), AppMessages.text("ui.excel.department"), AppMessages.text("ui.excel.name.account"), AppMessages.text("ui.customerworkbook.status"));

            String fileName;
            if (targetFile != null) {
                File parent = targetFile.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                fileName = targetFile.getAbsolutePath();
            } else {
                String folderName = "excel";
                File folder = new File(folderName);
                if (!folder.exists()) {
                    folder.mkdirs();
                }
                String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy_HH-mm-ss"));
                fileName = folderName + File.separator + "employee_" + timestamp + ".xlsx";
            }

            int count = this.<EmployeeExcelDTO>exportRows(
                    fileName,
                    headers,
                    EmployeeRepository.getInstance()::streamForExcel,
                    (row, emp) -> {
                        row.createCell(0).setCellValue(emp.getId());
                        row.createCell(1).setCellValue(emp.getFullName());
                        row.createCell(2).setCellValue(emp.getGender() != null ? emp.getGender() : "");
                        row.createCell(3).setCellValue(emp.getPositionName());
                        row.createCell(4).setCellValue(emp.getDepartmentName());
                        row.createCell(5).setCellValue(emp.getUsername());
                        row.createCell(6).setCellValue(emp.getStatusDescription());
                    }, false);
            if (count == 0) {
                return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("excel-service.employee-export.empty"));
            }
            openExport(fileName);

            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("excel-file-handler.export.success"));
        } catch (IOException e) {
            System.err.println("Lỗi export Excel: " + e.getMessage());
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("excel-service.export.failed") + e.getMessage());
        } catch (Exception e) {
            System.err.println("Lỗi export Excel: " + e.getMessage());
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.text("excel-service.unknown.error") + e.getMessage());
        }
    }

    /**
     * Export danh sách sản phẩm - trả về BUSResult
     * Columns: Mã SP, Tên Sản Phẩm, Kho, Giá bán, Trạng thái
     */
    public BUSResult exportProductListToExcel() {
        return exportProductListToExcel(null);
    }

    public BUSResult exportProductListToExcel(File targetFile) {
        try {
            List<String> headers = Arrays.asList(
                    AppMessages.text("ui.excel.code"), AppMessages.text("ui.excel.name.product"), "Kho", AppMessages.text("ui.excel.sale.price"), AppMessages.text("ui.customerworkbook.status"));

            String fileName;
            if (targetFile != null) {
                File parent = targetFile.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                fileName = targetFile.getAbsolutePath();
            } else {
                String folderName = "excel";
                File folder = new File(folderName);
                if (!folder.exists()) {
                    folder.mkdirs();
                }
                String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy_HH-mm-ss"));
                fileName = folderName + File.separator + "product_list_" + timestamp + ".xlsx";
            }

            int count = this.<ProductDisplayDTO>exportRows(
                    fileName,
                    headers,
                    ProductRepository.getInstance()::streamForDisplay,
                    (row, prod) -> {
                        row.createCell(0).setCellValue(prod.getId());
                        row.createCell(1).setCellValue(prod.getName());
                        row.createCell(2).setCellValue(prod.getStockQuantity());
                        row.createCell(3).setCellValue(
                                prod.getSellingPrice() != null ? prod.getSellingPrice().doubleValue() : 0);
                        row.createCell(4).setCellValue(prod.getStatusDescription());
                    }, false);
            if (count == 0) {
                return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("excel-service.product-export.empty"));
            }
            openExport(fileName);

            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("excel-file-handler.export.success"));
        } catch (IOException e) {
            System.err.println("Lỗi export Excel: " + e.getMessage());
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("excel-service.export.failed") + e.getMessage());
        } catch (Exception e) {
            System.err.println("Lỗi export Excel: " + e.getMessage());
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.text("excel-service.unknown.error") + e.getMessage());
        }
    }

    public void exportProductToFileExcel() throws IOException {
        this.<ProductDisplayDTO>exportRows("products.xlsx",
                List.of("ID", "Name", "Description", "Category Name", "Status"),
                ProductRepository.getInstance()::streamForDisplay, (row, product) -> {
                    row.createCell(0).setCellValue(product.getId());
                    row.createCell(1).setCellValue(product.getName());
                    row.createCell(2).setCellValue(product.getDescription());
                    row.createCell(3).setCellValue(product.getCategoryName());
                    row.createCell(4).setCellValue(product.getStatusId());
                }, true);
        openExport("products.xlsx");
    }

    private boolean isRowEmpty(Row row) {
        for (Cell cell : row) {
            if (cell != null && cell.getCellType() != CellType.BLANK &&
                    !cell.toString().trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private boolean handleError(StringBuilder errorMessages, int rowNum, String message, int errorCount) {
        errorMessages.append(AppMessages.text("ui.customerworkbook.row")).append(rowNum + 1).append(": ").append(message).append("\n");
        return errorCount >= 20;
    }

    /**
     * Export thống kê doanh thu theo sản phẩm
     */
    public void exportToFileExcelProductRevenues(ArrayList<StatisticDTO.ProductRevenue> productRevenuesList,
            String timestamp, LocalDate start, LocalDate end) throws IOException {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("TK_Product_" + now());

        // Header info
        Row headerInfoRow = sheet.createRow(0);
        headerInfoRow.createCell(0).setCellValue(AppMessages.text("ui.excel.statistics.revenue.product.from") +
                start.format(DateTimeFormatter.ofPattern("dd-MM-yyyy")) +
                AppMessages.text("ui.excel.to") + end.format(DateTimeFormatter.ofPattern("dd-MM-yyyy")));

        String currentTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        Row timeRow = sheet.createRow(1);
        timeRow.createCell(0).setCellValue(AppMessages.text("ui.excel.export.2") + currentTime);

        // Table header
        Row headerRow = sheet.createRow(2);
        headerRow.createCell(0).setCellValue(AppMessages.text("ui.excel.code.product"));
        headerRow.createCell(1).setCellValue(AppMessages.text("ui.excel.name.product.2"));
        headerRow.createCell(2).setCellValue(AppMessages.text("ui.excel.category.product"));
        headerRow.createCell(3).setCellValue(AppMessages.text("ui.excel.quantity"));

        // Data rows
        int rowNum = 3;
        for (StatisticDTO.ProductRevenue item : productRevenuesList) {
            Row row = sheet.createRow(rowNum++);
            row.createCell(0).setCellValue(item.getProductId());
            row.createCell(1).setCellValue(item.getProductName());
            row.createCell(2).setCellValue(item.getCategoryName());
            row.createCell(3).setCellValue(item.getTotalQuantity());
        }

        // Total row
        Row totalRevenueRow = sheet.createRow(rowNum + 1);
        totalRevenueRow.createCell(3).setCellValue(AppMessages.text("ui.excel.total.2"));
        int totalProductQuantity = 0;
        for (StatisticDTO.ProductRevenue item : productRevenuesList) {
            totalProductQuantity = totalProductQuantity + (item.getTotalQuantity());
        }
        totalRevenueRow.createCell(4).setCellValue(totalProductQuantity);

        // Auto-size columns
        for (int i = 1; i < 5; i++) {
            sheet.autoSizeColumn(i);
        }

        String fileName = "ThongKe_LegoStore_TK_Product_" + timestamp + ".xlsx";
        fileHandler.saveAndOpenFile(fileName, workbook);
    }

    /**
     * Export thống kê doanh thu theo nhân viên theo quý
     */
    public void exportToFileExcelEmployeeRevenues(ArrayList<StatisticDTO.QuarterlyEmployeeRevenue> employeeRevenueList,
            String timestamp, String year) throws IOException {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("TK_Employee_" + now());

        // Header info
        Row headerInfoRow = sheet.createRow(0);
        headerInfoRow.createCell(0).setCellValue(AppMessages.text("ui.excel.statistics.revenue.product.by") + year);

        String currentTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss"));
        Row timeRow = sheet.createRow(1);
        timeRow.createCell(0).setCellValue(AppMessages.text("ui.excel.export.2") + currentTime);

        // Table header
        Row headerRow = sheet.createRow(2);
        headerRow.createCell(0).setCellValue(AppMessages.text("ui.excel.code.employee"));
        headerRow.createCell(1).setCellValue(AppMessages.text("ui.excel.quarter.1"));
        headerRow.createCell(2).setCellValue(AppMessages.text("ui.excel.quarter.2"));
        headerRow.createCell(3).setCellValue(AppMessages.text("ui.excel.quarter.3"));
        headerRow.createCell(4).setCellValue(AppMessages.text("ui.excel.quarter.4"));
        headerRow.createCell(5).setCellValue(AppMessages.text("ui.excel.total.revenue"));

        ValidationUtils validate = ValidationUtils.getInstance();

        // Data rows
        int rowNum = 3;
        for (StatisticDTO.QuarterlyEmployeeRevenue item : employeeRevenueList) {
            Row row = sheet.createRow(rowNum++);
            row.createCell(0).setCellValue(item.getEmployeeId());
            row.createCell(1).setCellValue(validate.formatCurrency(item.getQuarter1()));
            row.createCell(2).setCellValue(validate.formatCurrency(item.getQuarter2()));
            row.createCell(3).setCellValue(validate.formatCurrency(item.getQuarter3()));
            row.createCell(4).setCellValue(validate.formatCurrency(item.getQuarter4()));
            row.createCell(5).setCellValue(validate.formatCurrency(item.getRevenue()));
        }

        // Total row
        Row totalRevenueRow = sheet.createRow(rowNum + 1);
        totalRevenueRow.createCell(4).setCellValue(AppMessages.text("ui.excel.total.2"));
        BigDecimal totalEmployeeRevenue = BigDecimal.ZERO;
        for (StatisticDTO.QuarterlyEmployeeRevenue item : employeeRevenueList) {
            totalEmployeeRevenue = totalEmployeeRevenue.add(item.getRevenue());
        }
        totalRevenueRow.createCell(5).setCellValue(validate.formatCurrency(totalEmployeeRevenue));

        // Auto-size columns
        for (int i = 1; i <= 5; i++) {
            sheet.autoSizeColumn(i);
        }

        String fileName = "ThongKe_LegoStore_TK_Employee_" + timestamp + ".xlsx";
        fileHandler.saveAndOpenFile(fileName, workbook);
    }

    /**
     * Export báo cáo thống kê sản phẩm theo bộ lọc hiện hành.
     */
    public void exportBusinessProductStatisticReport(
            List<StatisticDTO.ProductRevenue> productRevenuesList,
            LocalDate start,
            LocalDate end,
            String viewByLabel) throws IOException {
        StatisticDTO dto = new StatisticDTO();
        dto.setProductRevenues(productRevenuesList);
        exportBusinessStatisticWorkbook(dto, start, end, viewByLabel);
    }

    /**
     * Export báo cáo thống kê kinh doanh đầy đủ theo các tab của module thống kê.
     */
    public void exportBusinessStatisticWorkbook(
            StatisticDTO dto,
            LocalDate start,
            LocalDate end,
            String viewByLabel) throws IOException {
        exportBusinessStatisticWorkbook(dto, start, end, viewByLabel, null);
    }

    public void exportBusinessStatisticWorkbook(
            StatisticDTO dto,
            LocalDate start,
            LocalDate end,
            String viewByLabel,
            File targetFile) throws IOException {
        XSSFWorkbook workbook = new XSSFWorkbook();
        String timeStamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy_HH-mm-ss"));

        createOverviewSheet(workbook, dto, start, end, viewByLabel);
        createRevenueSheet(workbook, dto, start, end, viewByLabel);
        createCostSheet(workbook, dto, start, end, viewByLabel);
        createProfitSheet(workbook, dto, start, end, viewByLabel);
        createSalesSheet(workbook, dto, start, end, viewByLabel);
        createReportSheet(workbook, dto, start, end, viewByLabel);

        File outputFile = targetFile != null
                ? targetFile
                : new File("ThongKe_LegoStore_Full_Statistic_Report_" + timeStamp + ".xlsx");
        fileHandler.saveAndOpenFile(outputFile, workbook);
    }

    private void createOverviewSheet(XSSFWorkbook workbook, StatisticDTO dto, LocalDate start, LocalDate end,
            String viewByLabel) {
        Sheet sheet = workbook.createSheet("TongQuan");
        fillCommonHeader(sheet, AppMessages.text("ui.excel.total.4"), start, end, viewByLabel);

        Row header = sheet.createRow(5);
        header.createCell(0).setCellValue("KPI");
        header.createCell(1).setCellValue(AppMessages.text("ui.excel.price"));
        Row r1 = sheet.createRow(6);
        r1.createCell(0).setCellValue(AppMessages.text("ui.excel.total.revenue"));
        r1.createCell(1).setCellValue(dto.getTotalRevenue().doubleValue());
        Row r2 = sheet.createRow(7);
        r2.createCell(0).setCellValue(AppMessages.text("ui.excel.total.3"));
        r2.createCell(1).setCellValue(dto.getTotalCost().doubleValue());
        Row r3 = sheet.createRow(8);
        r3.createCell(0).setCellValue(AppMessages.text("ui.statistic.profit"));
        r3.createCell(1).setCellValue(dto.getProfit().doubleValue());
        Row r4 = sheet.createRow(9);
        r4.createCell(0).setCellValue(AppMessages.text("ui.excel.number.invoice"));
        r4.createCell(1).setCellValue(dto.getTotalInvoiceCount());

        int dataStart = 12;
        Row timelineHeader = sheet.createRow(dataStart);
        timelineHeader.createCell(0).setCellValue(AppMessages.text("ui.excel.message.2"));
        timelineHeader.createCell(1).setCellValue("Doanh thu");
        timelineHeader.createCell(2).setCellValue(AppMessages.text("ui.statistic.cost"));
        int row = dataStart + 1;
        for (StatisticDTO.ProfitPoint p : dto.getProfitTimeline()) {
            Row d = sheet.createRow(row++);
            d.createCell(0).setCellValue(p.getPeriod());
            d.createCell(1).setCellValue(p.getRevenue().doubleValue());
            d.createCell(2).setCellValue(p.getTotalCost().doubleValue());
        }
        if (row > dataStart + 1) {
            createLineChart(sheet, AppMessages.text("ui.excel.revenue.cost"), dataStart, row - 1, 0, 1, 2, 4, 20, 14, 36);
        }
        autosize(sheet, 3);
    }

    private void createRevenueSheet(XSSFWorkbook workbook, StatisticDTO dto, LocalDate start, LocalDate end,
            String viewByLabel) {
        Sheet sheet = workbook.createSheet("DoanhThu");
        fillCommonHeader(sheet, "Doanh thu", start, end, viewByLabel);

        int headerRow = 5;
        Row h = sheet.createRow(headerRow);
        h.createCell(0).setCellValue(AppMessages.text("ui.excel.message.2"));
        h.createCell(1).setCellValue("Doanh thu");
        h.createCell(2).setCellValue(AppMessages.text("ui.excel.number.invoice"));
        int row = headerRow + 1;
        for (StatisticDTO.RevenuePoint p : dto.getRevenueTimeline()) {
            Row d = sheet.createRow(row++);
            d.createCell(0).setCellValue(p.getPeriod());
            d.createCell(1).setCellValue(p.getRevenue().doubleValue());
            d.createCell(2).setCellValue(p.getInvoiceCount());
        }
        if (row > headerRow + 1) {
            createLineChart(sheet, AppMessages.text("ui.excel.revenue.by"), headerRow, row - 1, 0, 1, -1, 4, 10, 14, 28);
        }
        autosize(sheet, 3);
    }

    private void createCostSheet(XSSFWorkbook workbook, StatisticDTO dto, LocalDate start, LocalDate end,
            String viewByLabel) {
        Sheet sheet = workbook.createSheet("Chi");
        fillCommonHeader(sheet, AppMessages.text("ui.statistic.cost"), start, end, viewByLabel);

        int headerRow = 5;
        Row h = sheet.createRow(headerRow);
        h.createCell(0).setCellValue(AppMessages.text("ui.excel.message.2"));
        h.createCell(1).setCellValue(AppMessages.text("ui.statistic.purchase"));
        h.createCell(2).setCellValue(AppMessages.text("ui.excel.total.3"));
        int row = headerRow + 1;
        for (StatisticDTO.ProfitPoint p : dto.getProfitTimeline()) {
            Row d = sheet.createRow(row++);
            d.createCell(0).setCellValue(p.getPeriod());
            d.createCell(1).setCellValue(p.getImportCost().doubleValue());
            d.createCell(2).setCellValue(p.getTotalCost().doubleValue());
        }
        if (row > headerRow + 1) {
            createLineChart(sheet, AppMessages.text("ui.excel.cost.by"), headerRow, row - 1, 0, 2, -1, 5, 10, 16, 28);
        }
        autosize(sheet, 3);
    }

    private void createProfitSheet(XSSFWorkbook workbook, StatisticDTO dto, LocalDate start, LocalDate end,
            String viewByLabel) {
        Sheet sheet = workbook.createSheet("LoiNhuan");
        fillCommonHeader(sheet, AppMessages.text("ui.statistic.profit"), start, end, viewByLabel);

        int headerRow = 5;
        Row h = sheet.createRow(headerRow);
        h.createCell(0).setCellValue(AppMessages.text("ui.excel.message.2"));
        h.createCell(1).setCellValue("Doanh thu");
        h.createCell(2).setCellValue(AppMessages.text("ui.excel.total.3"));
        h.createCell(3).setCellValue(AppMessages.text("ui.statistic.profit"));
        int row = headerRow + 1;
        for (StatisticDTO.ProfitPoint p : dto.getProfitTimeline()) {
            Row d = sheet.createRow(row++);
            d.createCell(0).setCellValue(p.getPeriod());
            d.createCell(1).setCellValue(p.getRevenue().doubleValue());
            d.createCell(2).setCellValue(p.getTotalCost().doubleValue());
            d.createCell(3).setCellValue(p.getProfit().doubleValue());
        }
        if (row > headerRow + 1) {
            createLineChart(sheet, AppMessages.text("ui.excel.profit.by"), headerRow, row - 1, 0, 3, -1, 5, 10, 16, 28);
        }
        autosize(sheet, 4);
    }

    private void createSalesSheet(XSSFWorkbook workbook, StatisticDTO dto, LocalDate start, LocalDate end,
            String viewByLabel) {
        Sheet sheet = workbook.createSheet("DoanhSo");
        fillCommonHeader(sheet, AppMessages.text("ui.excel.number.2"), start, end, viewByLabel);

        int headerRow = 5;
        Row h = sheet.createRow(headerRow);
        h.createCell(0).setCellValue(AppMessages.text("ui.excel.code.product"));
        h.createCell(1).setCellValue(AppMessages.text("ui.excel.name.product.2"));
        h.createCell(2).setCellValue(AppMessages.text("ui.excel.message"));
        h.createCell(3).setCellValue(AppMessages.text("ui.statistic.quantity.2"));
        int row = headerRow + 1;
        for (StatisticDTO.ProductRevenue p : dto.getProductRevenues()) {
            Row d = sheet.createRow(row++);
            d.createCell(0).setCellValue(p.getProductId());
            d.createCell(1).setCellValue(p.getProductName());
            d.createCell(2).setCellValue(p.getCategoryName());
            d.createCell(3).setCellValue(p.getTotalQuantity());
        }
        if (row > headerRow + 1) {
            createBarChart(sheet, AppMessages.text("ui.excel.product.by.quantity"), headerRow, row - 1, 1, 3, 6, 10, 18, 30);
        }
        autosize(sheet, 4);
    }

    private void createReportSheet(XSSFWorkbook workbook, StatisticDTO dto, LocalDate start, LocalDate end,
            String viewByLabel) {
        Sheet sheet = workbook.createSheet("BaoCao");
        fillCommonHeader(sheet, AppMessages.text("ui.excel.total"), start, end, viewByLabel);

        Row header = sheet.createRow(5);
        header.createCell(0).setCellValue(AppMessages.text("ui.excel.number"));
        header.createCell(1).setCellValue(AppMessages.text("ui.excel.price"));
        String profitRate = dto.getTotalRevenue().compareTo(BigDecimal.ZERO) == 0
                ? "0%"
                : dto.getProfit()
                        .multiply(BigDecimal.valueOf(100))
                        .divide(dto.getTotalRevenue(), 1, RoundingMode.HALF_UP) + "%";
        String[][] rows = new String[][] {
                { AppMessages.text("ui.excel.total.revenue"), ValidationUtils.getInstance().formatCurrency(dto.getTotalRevenue()) },
                { AppMessages.text("ui.excel.total.cost"), ValidationUtils.getInstance().formatCurrency(dto.getTotalCost()) },
                { AppMessages.text("ui.statistic.profit"), ValidationUtils.getInstance().formatCurrency(dto.getProfit()) },
                { AppMessages.text("ui.excel.profit"), profitRate },
                { AppMessages.text("ui.excel.total.invoice"), String.valueOf(dto.getTotalInvoiceCount()) },
                { AppMessages.text("ui.excel.number.type.product.yes.number"), String.valueOf(dto.getProductRevenues().size()) }
        };
        int rowIdx = 6;
        for (String[] item : rows) {
            Row row = sheet.createRow(rowIdx++);
            row.createCell(0).setCellValue(item[0]);
            row.createCell(1).setCellValue(item[1]);
        }
        autosize(sheet, 2);
    }

    private void fillCommonHeader(Sheet sheet, String title, LocalDate start, LocalDate end, String viewByLabel) {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd-MM-yyyy");
        Row titleRow = sheet.createRow(0);
        titleRow.createCell(0).setCellValue(AppMessages.text("ui.excel.statistics") + title);
        Row periodRow = sheet.createRow(1);
        periodRow.createCell(0).setCellValue(AppMessages.text("ui.excel.filter") + start.format(fmt) + " - " + end.format(fmt));
        Row viewRow = sheet.createRow(2);
        viewRow.createCell(0).setCellValue("Xem theo: " + viewByLabel);
        Row exportAtRow = sheet.createRow(3);
        exportAtRow.createCell(0).setCellValue(
                AppMessages.text("ui.excel.export") + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss")));
    }

    private void createLineChart(Sheet sheet, String title, int headerRow, int lastDataRow, int categoryCol,
            int series1Col, int series2Col,
            int fromCol, int fromRow, int toCol, int toRow) {
        XSSFSheet xssfSheet = (XSSFSheet) sheet;
        XSSFDrawing drawing = (XSSFDrawing) sheet.createDrawingPatriarch();
        XSSFClientAnchor anchor = drawing.createAnchor(0, 0, 0, 0, fromCol, fromRow, toCol, toRow);
        org.apache.poi.xssf.usermodel.XSSFChart chart = drawing.createChart(anchor);
        chart.setTitleText(title);
        chart.setTitleOverlay(false);
        chart.getOrAddLegend().setPosition(LegendPosition.BOTTOM);

        XDDFCategoryAxis bottomAxis = chart.createCategoryAxis(AxisPosition.BOTTOM);
        XDDFValueAxis leftAxis = chart.createValueAxis(AxisPosition.LEFT);
        leftAxis.setCrosses(org.apache.poi.xddf.usermodel.chart.AxisCrosses.AUTO_ZERO);

        XDDFChartData data = chart.createData(ChartTypes.LINE, bottomAxis, leftAxis);
        XDDFDataSource<String> categories = XDDFDataSourcesFactory.fromStringCellRange(
                xssfSheet, new CellRangeAddress(headerRow + 1, lastDataRow, categoryCol, categoryCol));
        XDDFNumericalDataSource<Double> values1 = XDDFDataSourcesFactory.fromNumericCellRange(
                xssfSheet, new CellRangeAddress(headerRow + 1, lastDataRow, series1Col, series1Col));
        XDDFChartData.Series s1 = data.addSeries(categories, values1);
        s1.setTitle(sheet.getRow(headerRow).getCell(series1Col).getStringCellValue(), null);

        if (series2Col >= 0) {
            XDDFNumericalDataSource<Double> values2 = XDDFDataSourcesFactory.fromNumericCellRange(
                    xssfSheet, new CellRangeAddress(headerRow + 1, lastDataRow, series2Col, series2Col));
            XDDFChartData.Series s2 = data.addSeries(categories, values2);
            s2.setTitle(sheet.getRow(headerRow).getCell(series2Col).getStringCellValue(), null);
        }
        chart.plot(data);
    }

    private void createBarChart(Sheet sheet, String title, int headerRow, int lastDataRow, int categoryCol,
            int valueCol, int fromCol, int fromRow, int toCol, int toRow) {
        XSSFSheet xssfSheet = (XSSFSheet) sheet;
        XSSFDrawing drawing = (XSSFDrawing) sheet.createDrawingPatriarch();
        XSSFClientAnchor anchor = drawing.createAnchor(0, 0, 0, 0, fromCol, fromRow, toCol, toRow);
        org.apache.poi.xssf.usermodel.XSSFChart chart = drawing.createChart(anchor);
        chart.setTitleText(title);
        chart.setTitleOverlay(false);
        chart.getOrAddLegend().setPosition(LegendPosition.BOTTOM);

        XDDFCategoryAxis bottomAxis = chart.createCategoryAxis(AxisPosition.BOTTOM);
        XDDFValueAxis leftAxis = chart.createValueAxis(AxisPosition.LEFT);
        XDDFBarChartData data = (XDDFBarChartData) chart.createData(ChartTypes.BAR, bottomAxis, leftAxis);
        data.setBarDirection(BarDirection.COL);

        XDDFDataSource<String> categories = XDDFDataSourcesFactory.fromStringCellRange(
                xssfSheet, new CellRangeAddress(headerRow + 1, lastDataRow, categoryCol, categoryCol));
        XDDFNumericalDataSource<Double> values = XDDFDataSourcesFactory.fromNumericCellRange(
                xssfSheet, new CellRangeAddress(headerRow + 1, lastDataRow, valueCol, valueCol));
        XDDFChartData.Series series = data.addSeries(categories, values);
        series.setTitle(sheet.getRow(headerRow).getCell(valueCol).getStringCellValue(), null);
        chart.plot(data);
    }

    private void autosize(Sheet sheet, int colCount) {
        for (int i = 0; i < colCount; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    /**
     * Export báo cáo thống kê nhân sự theo tháng/năm.
     */
    /**
     * Read import data from Excel file
     * Expected columns: ProductId, Quantity, ImportPrice, ProfitPercent
     * 
     * @param file Excel file to read
     * @return List of TempDetailImportDTO with data from Excel
     */
    public List<com.legoshop.dto.TempDetailImportDTO> readImportDataFromExcel(File file) throws IOException {
        List<com.legoshop.dto.TempDetailImportDTO> importList = new ArrayList<>();
        ProductService productService = ProductService.getInstance();

        try (FileInputStream fis = new FileInputStream(file);
                XSSFWorkbook workbook = new XSSFWorkbook(fis)) {

            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null) {
                throw new IOException("File Excel không có sheet nào!");
            }

            // Row 0 là header, bắt đầu từ row 1
            for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null)
                    continue;

                try {
                    // Column 0: ProductId
                    String productId = getCellStringValue(row, 0).trim();
                    if (productId.isEmpty())
                        continue; // Skip rows without product ID

                    // Column 1: Quantity
                    int quantity = (int) getCellNumericValue(row, 1);
                    if (quantity <= 0)
                        throw new Exception(AppMessages.text("ui.excel.quantity.0"));

                    // Column 2: ImportPrice
                    BigDecimal importPrice = BigDecimal.valueOf(getCellNumericValue(row, 2));
                    if (importPrice.compareTo(BigDecimal.ZERO) <= 0)
                        throw new Exception(AppMessages.text("ui.excel.purchase.price.0"));

                    // Column 3: ProfitPercent
                    BigDecimal profitPercent = BigDecimal.valueOf(getCellNumericValue(row, 3));
                    if (profitPercent.compareTo(BigDecimal.ZERO) < 0)
                        throw new Exception(AppMessages.text("ui.excel.profit.no.0"));

                    // Get product name from database
                    ProductDTO product = productService.getById(productId);
                    if (product == null)
                        throw new Exception(AppMessages.text("ui.excel.product") + productId + AppMessages.text("ui.excel.no.load"));

                    // Create TempDetailImportDTO
                    com.legoshop.dto.TempDetailImportDTO detail = new com.legoshop.dto.TempDetailImportDTO();
                    detail.setProductId(product.getId());
                    detail.setName(product.getName());
                    detail.setQuantity(quantity);
                    detail.setImportPrice(importPrice);
                    detail.setProfitPercent(profitPercent);

                    // Calculate total price
                    detail.setTotalPrice(importPrice.multiply(BigDecimal.valueOf(quantity)));

                    importList.add(detail);

                } catch (Exception e) {
                    System.err.println("Lỗi ở dòng " + (rowIndex + 1) + ": " + e.getMessage());
                    throw new IOException("Lỗi ở dòng " + (rowIndex + 1) + ": " + e.getMessage());
                }
            }

            if (importList.isEmpty()) {
                throw new IOException("File Excel không chứa dữ liệu hợp lệ!");
            }

        }

        return importList;
    }

    /**
     * Helper method to get String value from cell
     */
    private String getCellStringValue(Row row, int cellIndex) {
        Cell cell = row.getCell(cellIndex);
        if (cell == null)
            return "";
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                return BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            default:
                return "";
        }
    }

    /**
     * Helper method to get numeric value from cell
     */
    private double getCellNumericValue(Row row, int cellIndex) throws Exception {
        Cell cell = row.getCell(cellIndex);
        if (cell == null)
            throw new Exception(AppMessages.text("ui.excel.price.empty"));
        if (cell.getCellType() == CellType.NUMERIC) {
            return cell.getNumericCellValue();
        } else if (cell.getCellType() == CellType.STRING) {
            try {
                return Double.parseDouble(cell.getStringCellValue());
            } catch (NumberFormatException e) {
                throw new Exception(AppMessages.text("ui.excel.price.no.number"));
            }
        }
        throw new Exception(AppMessages.text("ui.excel.format.price.invalid"));
    }

}
