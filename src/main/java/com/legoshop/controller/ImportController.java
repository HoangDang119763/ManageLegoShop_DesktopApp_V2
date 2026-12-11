
package com.legoshop.controller;

import com.legoshop.ui.component.ConfirmedAction;
import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.component.RowActionCell;
import com.legoshop.ui.component.SearchField;
import com.legoshop.ui.component.SearchableDropdown;
import com.legoshop.ui.component.StatusBadgeCell;

import java.math.BigDecimal;
import java.util.ArrayList;

import com.legoshop.service.DetailImportService;
import com.legoshop.service.ImportService;
import com.legoshop.service.StatusService;
import com.legoshop.dto.DetailImportDTO;
import com.legoshop.dto.ImportDisplayDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.dto.StatusDTO;
import com.legoshop.enums.PermissionKey;
import com.legoshop.enums.Status;
import com.legoshop.enums.StatusType;
import com.legoshop.controller.ScreenController;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.validation.ValidationUtils;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class ImportController implements ScreenController {
    @FXML
    private TableView<ImportDisplayDTO> tblImport;
    @FXML
    private TableColumn<ImportDisplayDTO, Integer> tlb_col_id;
    @FXML
    private TableColumn<ImportDisplayDTO, String> tlb_col_createDate;
    @FXML
    private TableColumn<ImportDisplayDTO, String> tlb_col_employeeName;
    @FXML
    private TableColumn<ImportDisplayDTO, String> tlb_col_supplierName;
    @FXML
    private TableColumn<ImportDisplayDTO, String> tlb_col_totalPrice;
    @FXML
    private TableColumn<ImportDisplayDTO, String> tlb_col_status;
    @FXML
    private TableColumn<ImportDisplayDTO, Void> tlb_col_actions;
    @FXML
    private TableView<DetailImportDTO> tblDetailImport;
    @FXML
    private TableColumn<DetailImportDTO, String> tlb_col_productId;
    @FXML
    private TableColumn<DetailImportDTO, String> tlb_col_quantity;
    @FXML
    private TableColumn<DetailImportDTO, String> tlb_col_price;
    @FXML
    private TableColumn<DetailImportDTO, String> tlb_col_totalPriceP;
    @FXML
    private TableColumn<DetailImportDTO, String> tlb_col_push_status;
    @FXML
    private TableColumn<DetailImportDTO, String> tlb_col_profit_percent;
    @FXML
    private TextField id;

    @FXML
    private TextField createDate;

    @FXML
    private TextField employeeId;

    @FXML
    private TextField supplierId;

    @FXML
    private TextField totalPrice;

    @FXML
    private TextField status;
    @FXML
    private Button addImportBtn;
    @FXML
    private Button refreshBtn;
    @FXML
    private Button advanceSearchBtn;
    @FXML
    private SearchField searchField;
    private TextField txtSearch;
    private boolean canApproveImport;
    @FXML
    private ComboBox<StatusDTO> cbStatusFilter;
    @FXML
    private ComboBox<com.legoshop.dto.EmployeeDTO> cbEmployeeFilter;
    @FXML
    private ComboBox<com.legoshop.dto.SupplierDTO> cbSupplierFilter;
    @FXML
    private DatePicker dpFromDate;
    @FXML
    private DatePicker dpToDate;
    @FXML
    private TextField txtMinTotal;
    @FXML
    private TextField txtMaxTotal;
    @FXML
    private PaginationController paginationController;
    @FXML
    private StackPane loadingOverlay;

    private String keyword = "";
    private ImportDisplayDTO selectedImport;
    private StatusService statusService;
    private ImportService importService;
    private DetailImportService detailImportService;
    private StatusDTO statusFilter = null;
    private static final int PAGE_SIZE = 10;
    private boolean isResetting = false;
    private SessionManagerService sessionManagerService = SessionManagerService.getInstance();
    private boolean canView = true;

    @FXML
    public void initialize() {
        txtSearch = searchField.getTextField();
        statusService = StatusService.getInstance();
        importService = ImportService.getInstance();
        detailImportService = DetailImportService.getInstance();

        tblImport.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        Platform.runLater(() -> tblImport.getSelectionModel().clearSelection());
        Platform.runLater(() -> tblDetailImport.getSelectionModel().clearSelection());

        hideButtonWithoutPermission();
        if (!canView)
            return;

        loadComboBox();
        setupListeners();

        loadTable();
        setupPagination();
        applyFilters();
    }

    @Override
    public void loadTable() {
        ValidationUtils validationUtils = ValidationUtils.getInstance();
        tlb_col_id.setCellValueFactory(new PropertyValueFactory<>("id"));
        tlb_col_createDate.setCellValueFactory(
                cellData -> formatCell(validationUtils.formatDateTimeWithHour(cellData.getValue().getCreatedAt())));
        tlb_col_employeeName.setCellValueFactory(new PropertyValueFactory<>("employeeName"));
        tlb_col_supplierName.setCellValueFactory(new PropertyValueFactory<>("supplierName"));
        tlb_col_totalPrice.setCellValueFactory(
                cellData -> formatCell(validationUtils.formatCurrency(cellData.getValue().getTotalPrice())));
        tlb_col_status.setCellValueFactory(new PropertyValueFactory<>("statusDescription"));
        tlb_col_status.setCellFactory(StatusBadgeCell.forStatus());
        UiUtils.gI().addTooltipToColumn(tlb_col_createDate, 16);
        UiUtils.gI().addTooltipToColumn(tlb_col_employeeName, 18);
        UiUtils.gI().addTooltipToColumn(tlb_col_supplierName, 20);
        tblImport.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);

        StatusDTO draftStatus = statusService.getByTypeAndStatusName(StatusType.IMPORT, Status.Import.DRAFT);
        int draftStatusId = draftStatus != null ? draftStatus.getId() : -1;

        RowActionCell.Builder<ImportDisplayDTO> actions = RowActionCell.<ImportDisplayDTO>builder()
                .onCustom(canApproveImport, "CHECK_CIRCLE", AppMessages.text("ui.import.purchase.order"), "row-action-edit",
                        row -> draftStatusId != -1 && row.getStatusId() == draftStatusId,
                        this::handleApproveImport)
                .onDelete(canApproveImport,
                        row -> draftStatusId != -1 && row.getStatusId() == draftStatusId,
                        this::handleDeleteImport);
        tlb_col_actions.setCellFactory(actions.build());
        tlb_col_actions.setVisible(actions.hasActions());
    }

    private void loadComboBox() {
        StatusDTO allStatus = new StatusDTO(-1, AppMessages.text("ui.category.all.status"));
        cbStatusFilter.getItems().add(allStatus);
        cbStatusFilter.getItems().addAll(statusService.getAllByType(StatusType.IMPORT));
        cbStatusFilter.getSelectionModel().selectFirst();

        com.legoshop.dto.EmployeeDTO allEmp = new com.legoshop.dto.EmployeeDTO();
        allEmp.setId(-1);
        allEmp.setFirstName(AppMessages.text("ui.category.all"));
        allEmp.setLastName(AppMessages.text("ui.import.employee"));
        cbEmployeeFilter.getItems().setAll(allEmp);
        cbEmployeeFilter.getItems().addAll(com.legoshop.service.EmployeeService.getInstance().getAll());
        cbEmployeeFilter.getSelectionModel().selectFirst();
        SearchableDropdown.attach(cbEmployeeFilter, emp -> emp.getId() == -1 ? AppMessages.text("ui.import.all.employee") : emp.getFullName());

        com.legoshop.dto.SupplierDTO allSup = new com.legoshop.dto.SupplierDTO(-1, AppMessages.text("ui.import.all.supplier"), "", "", "", -1);
        cbSupplierFilter.getItems().setAll(allSup);
        cbSupplierFilter.getItems().addAll(com.legoshop.service.SupplierService.getInstance().getAll());
        cbSupplierFilter.getSelectionModel().selectFirst();
        SearchableDropdown.attach(cbSupplierFilter, com.legoshop.dto.SupplierDTO::getName);
    }

    public void loadSubTable(int importId) {
        if (importId <= 0)
            return;
        ValidationUtils validationUtils = ValidationUtils.getInstance();
        this.id.setText(String.valueOf(selectedImport.getId()));
        this.createDate.setText(validationUtils.formatDateTime(selectedImport.getCreatedAt()));
        this.employeeId.setText(String.valueOf(selectedImport.getEmployeeId()));
        this.supplierId.setText(String.valueOf(selectedImport.getSupplierId()));
        this.totalPrice.setText(validationUtils.formatCurrency(selectedImport.getTotalPrice()));
        // Dùng statusDescription từ DisplayDTO thay vì gọi BUS
        this.status.setText(selectedImport.getStatusDescription());
        tlb_col_productId.setCellValueFactory(new PropertyValueFactory<>("productId"));
        tlb_col_quantity.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        tlb_col_price.setCellValueFactory(
                cellData -> formatCell(validationUtils.formatCurrency(cellData.getValue().getPrice())));
        tlb_col_totalPriceP.setCellValueFactory(
                cellData -> formatCell(validationUtils.formatCurrency(cellData.getValue().getTotalPrice())));
        tlb_col_push_status.setCellValueFactory(cellData -> formatCell(
                cellData.getValue().isPushed() ? AppMessages.text("ui.import.completed") : AppMessages.text("ui.import.pending")));
        tlb_col_profit_percent.setCellValueFactory(cellData -> formatCell(
                validationUtils.formatPercent(
                        cellData.getValue().getProfitPercent() != null ? cellData.getValue().getProfitPercent()
                                : BigDecimal.ZERO)));
        TaskUtil.executeSecure(null, PermissionKey.IMPORT_LIST_VIEW,
                () -> DetailImportService.getInstance().getAllDetailImportByImportId(importId),
                result -> {
                    ArrayList<DetailImportDTO> detailImports = result.getData();
                    if (!detailImports.isEmpty()) {
                        tblDetailImport.setItems(FXCollections.observableArrayList(detailImports));
                        Stage currentStage = (Stage) tblDetailImport.getScene().getWindow();
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    }
                });
    }

    private SimpleStringProperty formatCell(String value) {
        return new SimpleStringProperty(value);
    }

    @Override
    public void setupListeners() {
        tblImport.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            selectedImport = newSel;
            if (newSel != null) {
                loadSubTable(newSel.getId());
            } else {
                tblDetailImport.getItems().clear();
            }
        });
        UiUtils.gI().applySearchDebounce(txtSearch, 500, () -> handleKeywordChange());
        cbStatusFilter.setOnAction(event -> handleStatusFilterChange());
        cbEmployeeFilter.setOnAction(event -> { if (!isResetting) applyFilters(); });
        cbSupplierFilter.setOnAction(event -> { if (!isResetting) applyFilters(); });
        if (dpFromDate != null) dpFromDate.setOnAction(event -> { if (!isResetting) applyFilters(); });
        if (dpToDate != null) dpToDate.setOnAction(event -> { if (!isResetting) applyFilters(); });
        if (txtMinTotal != null) UiUtils.gI().applySearchDebounce(txtMinTotal, 500, () -> { if (!isResetting) applyFilters(); });
        if (txtMaxTotal != null) UiUtils.gI().applySearchDebounce(txtMaxTotal, 500, () -> { if (!isResetting) applyFilters(); });
        refreshBtn.setOnAction(event -> {
            resetFilters();
            Stage currentStage = (Stage) refreshBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, AppMessages.text("general.refresh.success"));
        });
        addImportBtn.setOnAction(event -> handleAddImportBtn());
    }

    private void setupPagination() {
        paginationController.init(0, PAGE_SIZE, pageIndex -> {
            loadPageData(pageIndex, true);
        });
    }

    private void loadPageData(int pageIndex, boolean showOverlay) {
        String keyword = txtSearch.getText().trim();
        int statusId = (cbStatusFilter.getValue() == null) ? -1 : cbStatusFilter.getValue().getId();
        int employeeId = (cbEmployeeFilter == null || cbEmployeeFilter.getValue() == null) ? -1 : cbEmployeeFilter.getValue().getId();
        int supplierId = (cbSupplierFilter == null || cbSupplierFilter.getValue() == null) ? -1 : cbSupplierFilter.getValue().getId();
        java.time.LocalDate fromDate = dpFromDate != null ? dpFromDate.getValue() : null;
        java.time.LocalDate toDate = dpToDate != null ? dpToDate.getValue() : null;
        java.math.BigDecimal minTotal = parseBigDecimalOrNull(txtMinTotal);
        java.math.BigDecimal maxTotal = parseBigDecimalOrNull(txtMaxTotal);
        StackPane overlay = showOverlay ? loadingOverlay : null;
        int pageSize = paginationController.getPageSize();
        TaskUtil.executeSecure(overlay, PermissionKey.IMPORT_LIST_VIEW,
                () -> importService.filterImportsPagedForManage(keyword, statusId, employeeId, supplierId,
                        fromDate, toDate, minTotal, maxTotal, pageIndex, pageSize),
                result -> {
                    // Lấy dữ liệu ImportDisplayDTO đã được JOIN
                    PagedResponse<ImportDisplayDTO> res = result.getPagedData();

                    if (res != null) {
                        tblImport.setItems(FXCollections.observableArrayList(res.getItems()));
                        int totalItems = res.getTotalItems();
                        int pageCount = (int) Math.ceil((double) totalItems / pageSize);
                        paginationController.setPageCount(pageCount > 0 ? pageCount : 1);
                    }
                    tblImport.getSelectionModel().clearSelection();
                });
    }

    private void handleAddImportBtn() {
        Stage currentStage = (Stage) addImportBtn.getScene().getWindow();
        if (UiUtils.gI().openStage1("/GUI/ImportProduct.fxml", AppMessages.text("ui.import.purchase")) != null) {
            currentStage.close();
        } else {
            NotificationUtils.showErrorAlert(AppMessages.text("navigation.open-screen.error"), AppMessages.DIALOG_TITLE);
        }
    }

    private void clearSubTable() {
        this.id.setText("");
        this.createDate.setText("");
        this.employeeId.setText("");
        this.supplierId.setText("");
        this.totalPrice.setText("");
        tblDetailImport.setItems(FXCollections.observableArrayList());
        tblDetailImport.getSelectionModel().clearSelection();
    }

    private void handleKeywordChange() {
        if (isResetting)
            return;

        String newKeyword = txtSearch.getText().trim();
        if (newKeyword.equals(keyword))
            return;

        keyword = newKeyword;
        applyFilters();
    }

    private void handleStatusFilterChange() {
        statusFilter = cbStatusFilter.getValue();
        applyFilters();
    }

    @Override
    public void applyFilters() {
        clearSubTable();
        if (paginationController.getCurrentPage() == 0) {
            loadPageData(0, true); // Trường hợp đang ở trang 0 rồi thì phải gọi thủ công
        } else {
            paginationController.setCurrentPage(0);
        }
    }

    @Override
    public void resetFilters() {
        isResetting = true;

        txtSearch.clear();
        cbStatusFilter.getSelectionModel().selectFirst();
        if (cbEmployeeFilter != null) cbEmployeeFilter.getSelectionModel().selectFirst();
        if (cbSupplierFilter != null) cbSupplierFilter.getSelectionModel().selectFirst();
        if (dpFromDate != null) dpFromDate.setValue(null);
        if (dpToDate != null) dpToDate.setValue(null);
        if (txtMinTotal != null) txtMinTotal.clear();
        if (txtMaxTotal != null) txtMaxTotal.clear();
        keyword = "";
        statusFilter = null;
        clearSubTable();

        applyFilters();

        javafx.application.Platform.runLater(() -> isResetting = false);
    }

    private java.math.BigDecimal parseBigDecimalOrNull(TextField tf) {
        if (tf == null || tf.getText() == null || tf.getText().trim().isEmpty()) {
            return null;
        }
        try {
            return new java.math.BigDecimal(tf.getText().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public void hideButtonWithoutPermission() {
        canView = sessionManagerService.hasPermission(PermissionKey.IMPORT_LIST_VIEW);
        if (!canView) {
            tblImport.setDisable(true);
            tblDetailImport.setDisable(true);
            txtSearch.setDisable(true);
            cbStatusFilter.setDisable(true);
            advanceSearchBtn.setDisable(true);
            UiUtils.gI().setVisibleItem(addImportBtn);
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
            return;
        }

        boolean canInsert = sessionManagerService.hasPermission(PermissionKey.IMPORT_INSERT);
        canApproveImport = sessionManagerService.hasPermission(PermissionKey.IMPORT_APPROVE);
        if (!canInsert)
            UiUtils.gI().setVisibleItem(addImportBtn);
    }

    private boolean isSelectedImport() {
        selectedImport = tblImport.getSelectionModel().getSelectedItem();
        return selectedImport != null;
    }

    private void handleApproveImport(ImportDisplayDTO importRow) {
        if (importRow == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("import-controller.approval.selection-required"), AppMessages.DIALOG_TITLE);
            return;
        }
        selectedImport = importRow;
        if (!UiUtils.gI().showConfirmAlert(AppMessages.text("import-controller.approval.confirmation") +
                AppMessages.text("import-controller.approval.stock-price-warning"), AppMessages.DIALOG_TITLE_CONFIRM)) {
            return;
        }

        TaskUtil.executeSecure(loadingOverlay, PermissionKey.IMPORT_APPROVE,
                () -> importService.approveImport(importRow.getId()),
                result -> {
                    if (result.isSuccess()) {
                        Stage currentStage = (Stage) tblImport.getScene().getWindow();
                        NotificationUtils.showToast(currentStage, result.getMessage());
                        applyFilters();
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    private void handleDeleteImport(ImportDisplayDTO importRow) {
        ConfirmedAction.run(tblImport, loadingOverlay, importRow,
                AppMessages.text("ui.import.please.select.purchase.order.delete"),
                AppMessages.text("ui.import.yes.delete.purchase.order"),
                PermissionKey.IMPORT_APPROVE,
                row -> importService.deleteImport(row.getId()), () -> applyFilters());
    }
}
