package com.legoshop.controller;

import com.legoshop.service.StatisticService;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.StatisticDTO;
import com.legoshop.dto.StatisticDTO.CategoryRevenue;
import com.legoshop.dto.StatisticDTO.ProductRevenue;
import com.legoshop.dto.StatisticDTO.ProfitPoint;
import com.legoshop.dto.StatisticDTO.RevenuePoint;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.enums.PermissionKey;
import com.legoshop.enums.ViewBy;
import com.legoshop.controller.ScreenController;
import com.legoshop.service.ExcelService;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.validation.ValidationUtils;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public class StatisticController implements ScreenController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Lưu trạng thái bộ lọc giữa các lần điều hướng module. */
    private static LocalDate savedFromDate = null;
    private static LocalDate savedToDate = null;
    private static ViewBy savedViewBy = null;
    private StatisticDTO lastLoadedStatistic = null;
    private boolean canView = true;

    // ── Bộ lọc chung ──────────────────────────────────────
    @FXML
    private DatePicker fromDate;
    @FXML
    private DatePicker toDate;
    @FXML
    private ComboBox<ViewBy> viewByCombo;
    @FXML
    private Button btnFilter;
    @FXML
    private Button btnRefresh;
    @FXML
    private Button btnExport;
    @FXML
    private StackPane loadingOverlay;

    // ── Tab 1: Tổng quan ──────────────────────────────────
    @FXML
    private Label lblOverviewRevenue;
    @FXML
    private Label lblOverviewCost;
    @FXML
    private Label lblOverviewImportCost;
    @FXML
    private Label lblOverviewProfit;
    @FXML
    private Label lblOverviewInvoiceCount;
    @FXML
    private LineChart<String, Number> overviewTrendChart;
    @FXML
    private BarChart<String, Number> overviewCategoryChart;

    // ── Tab 2: Doanh thu ──────────────────────────────────
    @FXML
    private Label lblTotalRevenue;
    @FXML
    private Label lblTotalInvoices;
    @FXML
    private Label lblAvgInvoice;
    @FXML
    private LineChart<String, Number> revenueLineChart;
    @FXML
    private BarChart<String, Number> revenueCategoryChart;
    @FXML
    private TableView<RevenuePoint> tblRevenue;
    @FXML
    private TableColumn<RevenuePoint, String> colRevPeriod;
    @FXML
    private TableColumn<RevenuePoint, String> colRevAmount;
    @FXML
    private TableColumn<RevenuePoint, String> colRevCount;

    // ── Tab 3: Chi ────────────────────────────────────────
    @FXML
    private Label lblTotalCost;
    @FXML
    private Label lblImportCost;
    @FXML
    private Label lblImportCount;
    @FXML
    private BarChart<String, Number> costTimelineChart;
    @FXML
    private BarChart<String, Number> supplierCostChart;
    @FXML
    private TableView<ProfitPoint> tblCost;
    @FXML
    private TableColumn<ProfitPoint, String> colCostPeriod;
    @FXML
    private TableColumn<ProfitPoint, String> colCostImport;
    @FXML
    private TableColumn<ProfitPoint, String> colCostTotal;

    // ── Tab 4: Lợi nhuận ─────────────────────────────────
    @FXML
    private Label lblProfitRevenue;
    @FXML
    private Label lblProfitCost;
    @FXML
    private Label lblProfitAmount;
    @FXML
    private Label lblProfitRate;
    @FXML
    private LineChart<String, Number> profitLineChart;
    @FXML
    private TableView<ProfitPoint> tblProfit;
    @FXML
    private TableColumn<ProfitPoint, String> colProfitPeriod;
    @FXML
    private TableColumn<ProfitPoint, String> colProfitRevenue;
    @FXML
    private TableColumn<ProfitPoint, String> colProfitCost;
    @FXML
    private TableColumn<ProfitPoint, String> colProfitAmount;
    @FXML
    private TableColumn<ProfitPoint, String> colProfitRate;

    // ── Tab 5: Doanh số ───────────────────────────────────
    @FXML
    private Label lblTotalQuantity;
    @FXML
    private Label lblProductCount;
    @FXML
    private Label lblAvgQuantity;
    @FXML
    private BarChart<String, Number> salesCategoryChart;
    @FXML
    private BarChart<String, Number> topProductChart;
    @FXML
    private TableView<ProductRevenue> tblSales;
    @FXML
    private TableColumn<ProductRevenue, String> colSalesProduct;
    @FXML
    private TableColumn<ProductRevenue, String> colSalesCategory;
    @FXML
    private TableColumn<ProductRevenue, String> colSalesQuantity;

    // ─────────────────────────────────────────────────────

    @FXML
    public void initialize() {
        initViewByCombo();
        setupDatePicker(fromDate);
        setupDatePicker(toDate);
        restoreOrDefaultFilters();
        hideButtonWithoutPermission();
        if (!canView)
            return;

        loadTable();
        setupListeners();
    }

    private void setupDatePicker(DatePicker picker) {
        picker.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate date) {
                return date != null ? date.format(DATE_FMT) : "";
            }

            @Override
            public LocalDate fromString(String text) {
                if (text == null || text.trim().isEmpty()) {
                    return null;
                }
                try {
                    return LocalDate.parse(text.trim(), DATE_FMT);
                } catch (DateTimeParseException e) {
                    return picker.getValue();
                }
            }
        });
        setupDateAutoFormat(picker.getEditor());
    }

    /**
     * Tự động chèn '/' sau ký tự thứ 2 (ngày) và thứ 4 (tháng).
     * Người dùng chỉ cần gõ số, định dạng dd/MM/yyyy được xây tự động.
     */
    private void setupDateAutoFormat(TextField field) {
        field.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal == null)
                return;
            String digits = newVal.replaceAll("[^0-9]", "");
            if (digits.length() > 8)
                digits = digits.substring(0, 8);

            StringBuilder formatted = new StringBuilder();
            for (int i = 0; i < digits.length(); i++) {
                if (i == 2 || i == 4)
                    formatted.append('/');
                formatted.append(digits.charAt(i));
            }

            String result = formatted.toString();
            if (!result.equals(newVal)) {
                field.setText(result);
                field.positionCaret(result.length());
            }
        });
    }

    private void initViewByCombo() {
        viewByCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(ViewBy v) {
                if (v == null) {
                    return "";
                }
                return AppMessages.text("enum.viewby." + v.name().toLowerCase(java.util.Locale.ROOT));
            }

            @Override
            public ViewBy fromString(String s) {
                return viewByCombo.getValue();
            }
        });
        viewByCombo.setItems(FXCollections.observableArrayList(ViewBy.values()));
        viewByCombo.setValue(ViewBy.MONTH);
    }

    /** Đặt bộ lọc về mặc định (đầu tháng → hôm nay). */
    private void setupDefaultFilters() {
        fromDate.setValue(LocalDate.of(2025, 12, 1));
        toDate.setValue(LocalDate.of(2026, 2, 28));
    }

    /** Khôi phục bộ lọc đã lưu; nếu chưa có thì dùng giá trị mặc định. */
    private void restoreOrDefaultFilters() {
        if (savedFromDate != null && savedToDate != null) {
            fromDate.setValue(savedFromDate);
            toDate.setValue(savedToDate);
            if (savedViewBy != null)
                viewByCombo.setValue(savedViewBy);
        } else {
            setupDefaultFilters();
        }
    }

    /** Ghi nhớ giá trị bộ lọc hiện tại trước khi thực hiện tìm kiếm. */
    private void saveCurrentFilters() {
        savedFromDate = fromDate.getValue();
        savedToDate = toDate.getValue();
        savedViewBy = viewByCombo.getValue();
    }

    private LocalDate resolveDate(DatePicker picker, String fieldName) {
        String editorText = picker.getEditor() != null ? picker.getEditor().getText() : null;
        if (editorText != null && !editorText.trim().isEmpty()) {
            LocalDate parsed = parseDate(editorText, fieldName);
            picker.setValue(parsed);
            return parsed;
        }
        if (picker.getValue() != null) {
            return picker.getValue();
        }
        return parseDate("", fieldName);
    }

    @Override
    public void loadTable() {
        // Tab 2: Doanh thu
        tblRevenue.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tblRevenue.setPlaceholder(new Label(AppMessages.text("ui.statistic.no.data.select")));
        colRevPeriod.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPeriod()));
        colRevAmount.setCellValueFactory(c -> new SimpleStringProperty(fmt(c.getValue().getRevenue())));
        colRevCount.setCellValueFactory(c -> new SimpleStringProperty(
                String.valueOf(c.getValue().getInvoiceCount())));

        // Tab 3: Chi
        tblCost.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tblCost.setPlaceholder(new Label(AppMessages.text("ui.statistic.no.data.select")));
        colCostPeriod.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPeriod()));
        colCostImport.setCellValueFactory(c -> new SimpleStringProperty(fmt(c.getValue().getImportCost())));
        colCostTotal.setCellValueFactory(c -> new SimpleStringProperty(fmt(c.getValue().getTotalCost())));

        // Tab 4: Lợi nhuận
        tblProfit.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tblProfit.setPlaceholder(new Label(AppMessages.text("ui.statistic.no.data.select")));
        colProfitPeriod.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPeriod()));
        colProfitRevenue.setCellValueFactory(c -> new SimpleStringProperty(fmt(c.getValue().getRevenue())));
        colProfitCost.setCellValueFactory(c -> new SimpleStringProperty(fmt(c.getValue().getTotalCost())));
        colProfitAmount.setCellValueFactory(c -> new SimpleStringProperty(fmt(c.getValue().getProfit())));
        colProfitRate.setCellValueFactory(c -> {
            BigDecimal rev = c.getValue().getRevenue();
            BigDecimal profit = c.getValue().getProfit();
            if (rev.compareTo(BigDecimal.ZERO) == 0)
                return new SimpleStringProperty("—");
            BigDecimal rate = profit.multiply(BigDecimal.valueOf(100))
                    .divide(rev, 1, RoundingMode.HALF_UP);
            return new SimpleStringProperty(rate + "%");
        });

        // Tab 5: Doanh số
        tblSales.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tblSales.setPlaceholder(new Label(AppMessages.text("ui.statistic.no.data.select")));
        colSalesProduct.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getProductName()));
        colSalesCategory.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategoryName()));
        colSalesQuantity.setCellValueFactory(c -> new SimpleStringProperty(
                String.valueOf(c.getValue().getTotalQuantity())));
    }

    @Override
    public void setupListeners() {
        btnFilter.setOnAction(e -> handleFilter());
        btnRefresh.setOnAction(e -> {
            savedFromDate = null;
            savedToDate = null;
            savedViewBy = null;
            setupDefaultFilters();
            initViewByCombo();
            clearAll();
        });
        if (btnExport != null) {
            btnExport.setOnAction(e -> handleExportReport());
        }
    }

    private void handleFilter() {
        try {
            LocalDate from = resolveDate(fromDate, AppMessages.text("ui.statistic.start.date"));
            LocalDate to = resolveDate(toDate, AppMessages.text("ui.statistic.end.date"));
            ViewBy viewBy = viewByCombo.getValue() != null ? viewByCombo.getValue() : ViewBy.MONTH;

            saveCurrentFilters();

            TaskUtil.executeSecure(loadingOverlay, PermissionKey.STATISTICS_VIEW,
                    () -> new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS,
                            StatisticService.getInstance().getAllStatistic(from, to, viewBy)),
                    result -> renderAll(result.getData()));
        } catch (IllegalArgumentException ex) {
            NotificationUtils.showErrorAlert(ex.getMessage(), AppMessages.text("statistic-controller.input.error"));
        }
    }

    private void renderAll(StatisticDTO dto) {
        lastLoadedStatistic = dto;
        renderOverview(dto);
        renderRevenueTab(dto);
        renderCostTab(dto);
        renderProfitTab(dto);
        renderSalesTab(dto);
        renderReportTab(dto);
    }

    // ── Tab 1 ──────────────────────────────────────────────

    private void renderOverview(StatisticDTO dto) {
        lblOverviewRevenue.setText(fmt(dto.getTotalRevenue()));
        lblOverviewCost.setText(fmt(dto.getTotalCost()));
        lblOverviewImportCost.setText(fmt(dto.getTotalImportCost()));
        lblOverviewProfit.setText(fmt(dto.getProfit()));
        lblOverviewInvoiceCount.setText(String.valueOf(dto.getTotalInvoiceCount()));

        overviewTrendChart.getData().clear();
        XYChart.Series<String, Number> seriesRev = new XYChart.Series<>();
        seriesRev.setName("Doanh thu");
        XYChart.Series<String, Number> seriesCost = new XYChart.Series<>();
        seriesCost.setName(AppMessages.text("ui.statistic.cost"));
        for (ProfitPoint p : dto.getProfitTimeline()) {
            seriesRev.getData().add(new XYChart.Data<>(p.getPeriod(), toMil(p.getRevenue())));
            seriesCost.getData().add(new XYChart.Data<>(p.getPeriod(), toMil(p.getTotalCost())));
        }
        overviewTrendChart.getData().add(seriesRev);
        overviewTrendChart.getData().add(seriesCost);

        overviewCategoryChart.getData().clear();
        XYChart.Series<String, Number> seriesCat = new XYChart.Series<>();
        seriesCat.setName("Doanh thu");
        for (CategoryRevenue cr : dto.getCategoryRevenues()) {
            seriesCat.getData().add(new XYChart.Data<>(cr.getCategoryName(), toMil(cr.getRevenue())));
        }
        overviewCategoryChart.getData().add(seriesCat);
    }

    // ── Tab 2 ──────────────────────────────────────────────

    private void renderRevenueTab(StatisticDTO dto) {
        lblTotalRevenue.setText(fmt(dto.getTotalRevenue()));
        lblTotalInvoices.setText(String.valueOf(dto.getTotalInvoiceCount()));
        lblAvgInvoice.setText(fmt(dto.getAvgInvoiceAmount()));

        revenueLineChart.getData().clear();
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Doanh thu");
        for (RevenuePoint p : dto.getRevenueTimeline()) {
            series.getData().add(new XYChart.Data<>(p.getPeriod(), toMil(p.getRevenue())));
        }
        revenueLineChart.getData().add(series);

        revenueCategoryChart.getData().clear();
        XYChart.Series<String, Number> catSeries = new XYChart.Series<>();
        catSeries.setName("Doanh thu");
        for (CategoryRevenue cr : dto.getCategoryRevenues()) {
            catSeries.getData().add(new XYChart.Data<>(cr.getCategoryName(), toMil(cr.getRevenue())));
        }
        revenueCategoryChart.getData().add(catSeries);

        tblRevenue.setItems(FXCollections.observableArrayList(dto.getRevenueTimeline()));
    }

    // ── Tab 3 ──────────────────────────────────────────────

    private void renderCostTab(StatisticDTO dto) {
        lblTotalCost.setText(fmt(dto.getTotalCost()));
        lblImportCost.setText(fmt(dto.getTotalImportCost()));
        lblImportCount.setText(String.valueOf(dto.getTotalImportCount()));

        costTimelineChart.getData().clear();
        XYChart.Series<String, Number> seriesImport = new XYChart.Series<>();
        seriesImport.setName(AppMessages.text("ui.import.purchase"));
        for (ProfitPoint p : dto.getProfitTimeline()) {
            seriesImport.getData().add(new XYChart.Data<>(p.getPeriod(), toMil(p.getImportCost())));
        }
        costTimelineChart.getData().add(seriesImport);

        supplierCostChart.getData().clear();
        XYChart.Series<String, Number> supSeries = new XYChart.Series<>();
        supSeries.setName(AppMessages.text("ui.statistic.purchase"));
        dto.getSupplierCosts().stream().limit(10)
                .forEach(s -> supSeries.getData().add(new XYChart.Data<>(s.getSupplierName(), toMil(s.getCost()))));
        supplierCostChart.getData().add(supSeries);

        tblCost.setItems(FXCollections.observableArrayList(dto.getProfitTimeline()));
    }

    // ── Tab 4 ──────────────────────────────────────────────

    private void renderProfitTab(StatisticDTO dto) {
        lblProfitRevenue.setText(fmt(dto.getTotalRevenue()));
        lblProfitCost.setText(fmt(dto.getTotalCost()));
        lblProfitAmount.setText(fmt(dto.getProfit()));

        BigDecimal rate = dto.getTotalRevenue().compareTo(BigDecimal.ZERO) != 0
                ? dto.getProfit().multiply(BigDecimal.valueOf(100))
                        .divide(dto.getTotalRevenue(), 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        lblProfitRate.setText(rate + "%");

        profitLineChart.getData().clear();
        XYChart.Series<String, Number> seriesRev = new XYChart.Series<>();
        seriesRev.setName("Doanh thu");
        XYChart.Series<String, Number> seriesCost = new XYChart.Series<>();
        seriesCost.setName(AppMessages.text("ui.statistic.cost"));
        XYChart.Series<String, Number> seriesProfit = new XYChart.Series<>();
        seriesProfit.setName(AppMessages.text("ui.statistic.profit"));
        for (ProfitPoint p : dto.getProfitTimeline()) {
            seriesRev.getData().add(new XYChart.Data<>(p.getPeriod(), toMil(p.getRevenue())));
            seriesCost.getData().add(new XYChart.Data<>(p.getPeriod(), toMil(p.getTotalCost())));
            seriesProfit.getData().add(new XYChart.Data<>(p.getPeriod(), toMil(p.getProfit())));
        }
        profitLineChart.getData().add(seriesRev);
        profitLineChart.getData().add(seriesCost);
        profitLineChart.getData().add(seriesProfit);

        tblProfit.setItems(FXCollections.observableArrayList(dto.getProfitTimeline()));
    }

    // ── Tab 5 ──────────────────────────────────────────────

    private void renderSalesTab(StatisticDTO dto) {
        int totalQty = dto.getProductRevenues().stream()
                .mapToInt(ProductRevenue::getTotalQuantity).sum();
        int productCount = dto.getProductRevenues().size();
        double avg = productCount > 0 ? (double) totalQty / productCount : 0;

        lblTotalQuantity.setText(String.valueOf(totalQty));
        lblProductCount.setText(String.valueOf(productCount));
        lblAvgQuantity.setText(String.format("%.1f", avg));

        // Group by category
        java.util.Map<String, Integer> catMap = new java.util.LinkedHashMap<>();
        for (ProductRevenue pr : dto.getProductRevenues()) {
            String cat = pr.getCategoryName() != null ? pr.getCategoryName() : AppMessages.text("ui.statistic.other");
            catMap.merge(cat, pr.getTotalQuantity(), Integer::sum);
        }

        salesCategoryChart.getData().clear();
        XYChart.Series<String, Number> catSeries = new XYChart.Series<>();
        catSeries.setName(AppMessages.text("ui.statistic.quantity"));
        catMap.forEach((cat, qty) -> catSeries.getData().add(new XYChart.Data<>(cat, qty)));
        salesCategoryChart.getData().add(catSeries);

        topProductChart.getData().clear();
        XYChart.Series<String, Number> prodSeries = new XYChart.Series<>();
        prodSeries.setName(AppMessages.text("ui.statistic.quantity.2"));
        dto.getProductRevenues().stream()
                .sorted((a, b) -> b.getTotalQuantity() - a.getTotalQuantity())
                .limit(10)
                .forEach(pr -> prodSeries.getData().add(
                        new XYChart.Data<>(pr.getProductName(), pr.getTotalQuantity())));
        topProductChart.getData().add(prodSeries);

        tblSales.setItems(FXCollections.observableArrayList(dto.getProductRevenues()));
    }

    // ── Tab 6 ──────────────────────────────────────────────

    private void renderReportTab(StatisticDTO dto) {
        if (lblReportRevenue != null)
            lblReportRevenue.setText(fmt(dto.getTotalRevenue()));
        if (lblReportCost != null)
            lblReportCost.setText(fmt(dto.getTotalCost()));
        if (lblReportProfit != null)
            lblReportProfit.setText(fmt(dto.getProfit()));
        if (lblReportRate != null) {
            BigDecimal rate = dto.getTotalRevenue().compareTo(BigDecimal.ZERO) != 0
                    ? dto.getProfit().multiply(BigDecimal.valueOf(100))
                            .divide(dto.getTotalRevenue(), 1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            lblReportRate.setText(rate + "%");
        }
    }

    // ── Report tab labels (Tab 6) ─────────────────────────
    @FXML
    private Label lblReportRevenue;
    @FXML
    private Label lblReportCost;
    @FXML
    private Label lblReportProfit;
    @FXML
    private Label lblReportRate;

    // ── Helpers ────────────────────────────────────────────

    private LocalDate parseDate(String text, String fieldName) {
        if (text == null || text.trim().isEmpty())
            throw new IllegalArgumentException(fieldName + " không được để trống.");
        try {
            return LocalDate.parse(text.trim(), DATE_FMT);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(fieldName + " không đúng định dạng dd/MM/yyyy.");
        }
    }

    private String fmt(BigDecimal value) {
        return ValidationUtils.getInstance().formatCurrency(value);
    }

    private double toMil(BigDecimal value) {
        if (value == null)
            return 0.0;
        return value.divide(BigDecimal.valueOf(1_000_000), 2, RoundingMode.HALF_UP).doubleValue();
    }

    private void clearAll() {
        lastLoadedStatistic = null;
        overviewTrendChart.getData().clear();
        overviewCategoryChart.getData().clear();
        revenueLineChart.getData().clear();
        revenueCategoryChart.getData().clear();
        costTimelineChart.getData().clear();
        supplierCostChart.getData().clear();
        profitLineChart.getData().clear();
        salesCategoryChart.getData().clear();
        topProductChart.getData().clear();

        tblRevenue.setItems(FXCollections.emptyObservableList());
        tblCost.setItems(FXCollections.emptyObservableList());
        tblProfit.setItems(FXCollections.emptyObservableList());
        tblSales.setItems(FXCollections.emptyObservableList());

        lblOverviewRevenue.setText("—");
        lblOverviewCost.setText("—");
        lblOverviewImportCost.setText("—");
        lblOverviewProfit.setText("—");
        lblOverviewInvoiceCount.setText("—");
        lblTotalRevenue.setText("—");
        lblTotalInvoices.setText("—");
        lblAvgInvoice.setText("—");
        lblTotalCost.setText("—");
        lblImportCost.setText("—");
        lblImportCount.setText("—");
        lblProfitRevenue.setText("—");
        lblProfitCost.setText("—");
        lblProfitAmount.setText("—");
        lblProfitRate.setText("—");
        lblTotalQuantity.setText("—");
        lblProductCount.setText("—");
        lblAvgQuantity.setText("—");
        if (lblReportRevenue != null)
            lblReportRevenue.setText("—");
        if (lblReportCost != null)
            lblReportCost.setText("—");
        if (lblReportProfit != null)
            lblReportProfit.setText("—");
        if (lblReportRate != null)
            lblReportRate.setText("—");
    }

    private void handleExportReport() {
        if (lastLoadedStatistic == null || lastLoadedStatistic.getProductRevenues().isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("statistic-controller.export.no-data"), AppMessages.text("dialog.title"));
            return;
        }

        try {
            LocalDate from = resolveDate(fromDate, AppMessages.text("ui.statistic.start.date"));
            LocalDate to = resolveDate(toDate, AppMessages.text("ui.statistic.end.date"));
            ViewBy viewBy = viewByCombo.getValue() != null ? viewByCombo.getValue() : ViewBy.MONTH;
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle(AppMessages.text("ui.statistic.select.save.statistics"));
            fileChooser.setInitialFileName("ThongKe_LegoStore_Full_Statistic_Report.xlsx");
            fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Excel Files (*.xlsx)", "*.xlsx"));
            File selectedFile = fileChooser.showSaveDialog(btnExport.getScene().getWindow());
            if (selectedFile == null) {
                return;
            }

            ExcelService.getInstance().exportBusinessStatisticWorkbook(
                    lastLoadedStatistic,
                    from,
                    to,
                    viewBy.name(),
                    selectedFile);
            NotificationUtils.showInfoAlert(AppMessages.text("statistic-controller.product-report.export.success"), AppMessages.text("dialog.title"));
        } catch (Exception ex) {
            NotificationUtils.showErrorAlert(AppMessages.text("statistic-controller.export.failed") + ex.getMessage(), AppMessages.text("excel-file-handler.error.title"));
        }
    }

    @Override
    public void applyFilters() {
        handleFilter();
    }

    @Override
    public void resetFilters() {
        setupDefaultFilters();
        initViewByCombo();
        clearAll();
    }

    @Override
    public void hideButtonWithoutPermission() {
        canView = SessionManagerService.getInstance().hasPermission(PermissionKey.STATISTICS_VIEW);
        if (!canView) {
            fromDate.setDisable(true);
            toDate.setDisable(true);
            viewByCombo.setDisable(true);
            btnFilter.setDisable(true);
            btnRefresh.setDisable(true);
            if (btnExport != null)
                btnExport.setDisable(true);
            clearAll();
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
        }
    }
}
