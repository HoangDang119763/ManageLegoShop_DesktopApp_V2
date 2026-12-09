package com.legoshop.controller;

import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.component.RowActionCell;
import com.legoshop.ui.component.SearchField;
import com.legoshop.ui.component.SearchableDropdown;
import com.legoshop.ui.component.StatusBadgeCell;

import com.legoshop.service.*;
import com.legoshop.dto.DetailInvoiceDTO;
import com.legoshop.dto.InvoiceDisplayDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.dto.StatusDTO;
import java.util.ArrayList;

import com.legoshop.enums.PermissionKey;
import com.legoshop.enums.StatusType;
import com.legoshop.controller.ScreenController;
import com.legoshop.service.PrintService;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.dialog.FileDialogUtils;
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

public class InvoiceController implements ScreenController {
    @FXML
    private TableView<InvoiceDisplayDTO> tblInvoice;
    @FXML
    private TableColumn<InvoiceDisplayDTO, Integer> tlb_col_id;
    @FXML
    private TableColumn<InvoiceDisplayDTO, String> tlb_col_createDate;
    @FXML
    private TableColumn<InvoiceDisplayDTO, String> tlb_col_employeeName;
    @FXML
    private TableColumn<InvoiceDisplayDTO, String> tlb_col_customerName;
    @FXML
    private TableColumn<InvoiceDisplayDTO, String> tlb_col_totalPrice;
    @FXML
    private TableColumn<InvoiceDisplayDTO, String> tlb_col_status;
    @FXML
    private TableColumn<InvoiceDisplayDTO, Void> tlb_col_actions;
    @FXML
    private TableView<DetailInvoiceDTO> tblDetailInvoice;
    @FXML
    private TableColumn<DetailInvoiceDTO, String> tlb_col_productId;
    @FXML
    private TableColumn<DetailInvoiceDTO, String> tlb_col_quantity;
    @FXML
    private TableColumn<DetailInvoiceDTO, String> tlb_col_price;
    @FXML
    private TableColumn<DetailInvoiceDTO, String> tlb_col_totalPriceP;
    @FXML
    private TableColumn<DetailInvoiceDTO, String> tlb_col_costPrice;
    @FXML
    private TextField id;

    @FXML
    private TextField createDate;

    @FXML
    private TextField employeeId;

    @FXML
    private TextField customerId;

    @FXML
    private TextField discountCode;

    @FXML
    private TextField discountAmount;

    @FXML
    private TextField totalPrice;

    @FXML
    private TextField status;
    @FXML
    private Button advanceSearchBtn, refreshBtn;
    @FXML
    private SearchField searchField;
    private TextField txtSearch;
    @FXML
    private ComboBox<StatusDTO> cbStatusFilter;
    @FXML
    private ComboBox<com.legoshop.dto.EmployeeDTO> cbEmployeeFilter;
    @FXML
    private ComboBox<com.legoshop.dto.CustomerDTO> cbCustomerFilter;
    @FXML
    private PaginationController paginationController;
    @FXML
    private StackPane loadingOverlay;

    private String keyword = "";
    private InvoiceDisplayDTO selectedInvoice;
    private InvoiceService invoiceService;
    private StatusService statusService;
    private int statusFilter = -1;
    private static final int PAGE_SIZE = 13;
    private boolean isResetting = false;
    private boolean canView = true;

    @FXML
    public void initialize() {
        txtSearch = searchField.getTextField();
        invoiceService = InvoiceService.getInstance();
        statusService = StatusService.getInstance();

        tblInvoice.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        Platform.runLater(() -> tblInvoice.getSelectionModel().clearSelection());
        Platform.runLater(() -> tblDetailInvoice.getSelectionModel().clearSelection());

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
        // Hiển thị tên nhân viên thay vì ID
        tlb_col_employeeName
                .setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getEmployeeName() != null
                        ? cellData.getValue().getEmployeeName()
                        : ""));
        // Hiển thị tên khách hàng thay vì ID
        tlb_col_customerName
                .setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getCustomerName() != null
                        ? cellData.getValue().getCustomerName()
                        : ""));
        tlb_col_totalPrice.setCellValueFactory(
                cellData -> formatCell(validationUtils.formatCurrency(cellData.getValue().getTotalPrice())));
        tlb_col_status.setCellValueFactory(new PropertyValueFactory<>("statusDescription"));
        tlb_col_status.setCellFactory(StatusBadgeCell.forStatus());
        tblInvoice.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        UiUtils.gI().addTooltipToColumn(tlb_col_createDate, 16);
        UiUtils.gI().addTooltipToColumn(tlb_col_employeeName, 18);
        UiUtils.gI().addTooltipToColumn(tlb_col_customerName, 18);

        RowActionCell.Builder<InvoiceDisplayDTO> actions = RowActionCell.<InvoiceDisplayDTO>builder()
                .onCustom(true, "FILE_PDF_ALT", "Xuất PDF", "row-action-edit", this::handleExportPDF);
        tlb_col_actions.setCellFactory(actions.build());
    }

    private void loadComboBox() {
        StatusDTO allStatus = new StatusDTO(-1, "Tất cả trạng thái");
        cbStatusFilter.getItems().add(allStatus);
        cbStatusFilter.getItems().addAll(statusService.getAllByType(StatusType.INVOICE));
        cbStatusFilter.getSelectionModel().selectFirst();

        com.legoshop.dto.EmployeeDTO allEmp = new com.legoshop.dto.EmployeeDTO();
        allEmp.setId(-1);
        allEmp.setFirstName("Tất cả");
        allEmp.setLastName("nhân viên");
        cbEmployeeFilter.getItems().setAll(allEmp);
        cbEmployeeFilter.getItems().addAll(com.legoshop.service.EmployeeService.getInstance().getAll());
        cbEmployeeFilter.getSelectionModel().selectFirst();
        SearchableDropdown.attach(cbEmployeeFilter, emp -> emp.getId() == -1 ? "Tất cả nhân viên" : emp.getFullName());

        com.legoshop.dto.CustomerDTO allCus = new com.legoshop.dto.CustomerDTO(-1, "Tất cả", "khách hàng", "", "", null, -1);
        cbCustomerFilter.getItems().setAll(allCus);
        cbCustomerFilter.getItems().addAll(com.legoshop.service.CustomerService.getInstance().getAll());
        cbCustomerFilter.getSelectionModel().selectFirst();
        SearchableDropdown.attach(cbCustomerFilter, cus -> cus.getId() == -1 ? "Tất cả khách hàng" : cus.getFullName());
    }

    public void loadSubTable(int invoiceId) {
        if (invoiceId <= 0)
            return;
        ValidationUtils validationUtils = ValidationUtils.getInstance();
        this.id.setText(String.valueOf(selectedInvoice.getId()));
        this.createDate.setText(validationUtils.formatDateTime(selectedInvoice.getCreatedAt()));
        this.employeeId.setText(String.valueOf(selectedInvoice.getEmployeeId()));
        this.customerId.setText(String.valueOf(selectedInvoice.getCustomerId()));
        this.discountCode
                .setText(selectedInvoice.getDiscountCode() != null ? selectedInvoice.getDiscountCode() : "");
        this.discountAmount.setText(validationUtils.formatCurrency(selectedInvoice.getDiscountAmount()));
        this.totalPrice.setText(validationUtils.formatCurrency(selectedInvoice.getTotalPrice()));
        this.status.setText(selectedInvoice.getStatusDescription());

        // Setup table columns
        tlb_col_productId.setCellValueFactory(new PropertyValueFactory<>("productId"));
        tlb_col_quantity.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        tlb_col_price.setCellValueFactory(
                cellData -> formatCell(validationUtils.formatCurrency(cellData.getValue().getPrice())));
        tlb_col_totalPriceP.setCellValueFactory(
                cellData -> formatCell(validationUtils.formatCurrency(cellData.getValue().getTotalPrice())));
        tlb_col_costPrice.setCellValueFactory(
                cellData -> formatCell(validationUtils.formatCurrency(cellData.getValue().getCostPrice())));

        TaskUtil.executeSecure(null, PermissionKey.INVOICE_LIST_VIEW,
                () -> DetailInvoiceService.getInstance().getAllDetailInvoiceByInvoiceId(invoiceId),
                result -> {
                    ArrayList<DetailInvoiceDTO> detailInvoices = result.getData();
                    if (!detailInvoices.isEmpty()) {
                        tblDetailInvoice.setItems(FXCollections.observableArrayList(detailInvoices));
                        Stage currentStage = (Stage) tblDetailInvoice.getScene().getWindow();
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    }
                });
    }

    private SimpleStringProperty formatCell(String value) {
        return new SimpleStringProperty(value);
    }

    @Override
    public void setupListeners() {
        tblInvoice.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            selectedInvoice = newSel;
            if (newSel != null) {
                loadSubTable(newSel.getId());
            } else {
                tblDetailInvoice.getItems().clear();
            }
        });
        UiUtils.gI().applySearchDebounce(txtSearch, 500, this::handleKeywordChange);
        cbStatusFilter.setOnAction(event -> handleStatusFilterChange());
        cbEmployeeFilter.setOnAction(event -> applyFilters());
        cbCustomerFilter.setOnAction(event -> applyFilters());
        refreshBtn.setOnAction(event -> {
            resetFilters();
            Stage currentStage = (Stage) refreshBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, AppMessages.text("general.refresh.success"));
        });
        advanceSearchBtn.setOnAction(e -> handleAdvanceSearch());
    }

    private void clearSubTable() {
        this.id.setText("");
        this.createDate.setText("");
        this.employeeId.setText("");
        this.customerId.setText("");
        this.discountCode.setText("");
        this.discountAmount.setText("");
        this.totalPrice.setText("");
        tblDetailInvoice.setItems(FXCollections.observableArrayList());
        tblDetailInvoice.getSelectionModel().clearSelection();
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
        statusFilter = (cbStatusFilter.getValue() == null) ? -1 : cbStatusFilter.getValue().getId();
        applyFilters();
    }

    private void setupPagination() {
        paginationController.init(0, PAGE_SIZE, pageIndex -> loadPageData(pageIndex, true));
    }

    private void loadPageData(int pageIndex, boolean showOverlay) {
        String keyword = txtSearch.getText().trim();
        int statusId = statusFilter;
        int employeeId = (cbEmployeeFilter == null || cbEmployeeFilter.getValue() == null) ? -1 : cbEmployeeFilter.getValue().getId();
        int customerId = (cbCustomerFilter == null || cbCustomerFilter.getValue() == null) ? -1 : cbCustomerFilter.getValue().getId();
        StackPane overlay = showOverlay ? loadingOverlay : null;
        int pageSize = paginationController.getPageSize();
        TaskUtil.executeSecure(overlay, PermissionKey.INVOICE_LIST_VIEW,
                () -> invoiceService.filterInvoicesPagedForManage(keyword, statusId, employeeId, customerId, pageIndex, pageSize),
                result -> {
                    // Lấy dữ liệu InvoiceDisplayDTO đã được JOIN
                    PagedResponse<InvoiceDisplayDTO> res = result.getPagedData();

                    if (res != null) {
                        tblInvoice.setItems(FXCollections.observableArrayList(res.getItems()));
                        int totalItems = res.getTotalItems();
                        int pageCount = (int) Math.ceil((double) totalItems / pageSize);
                        paginationController.setPageCount(pageCount > 0 ? pageCount : 1);
                    }
                    tblInvoice.getSelectionModel().clearSelection();
                });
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
        if (cbCustomerFilter != null) cbCustomerFilter.getSelectionModel().selectFirst();
        keyword = "";
        statusFilter = -1;
        clearSubTable();

        applyFilters();

        javafx.application.Platform.runLater(() -> isResetting = false);
    }

    @Override
    public void hideButtonWithoutPermission() {
        canView = SessionManagerService.getInstance().hasPermission(PermissionKey.INVOICE_LIST_VIEW);
        if (!canView) {
            tblInvoice.setDisable(true);
            tblDetailInvoice.setDisable(true);
            txtSearch.setDisable(true);
            cbStatusFilter.setDisable(true);
            advanceSearchBtn.setDisable(true);
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
        }
    }

    private void handleAdvanceSearch() {
        // InvoiceAdvanceSearchModalController modalController =
        // UiUtils.gI().openStageWithController(
        // "/GUI/InvoiceAdvanceSearchModal.fxml",
        // null,
        // "Tìm kiếm nâng cao");
        // if (modalController != null && modalController.isSaved()) {
        // tblInvoice.setItems(FXCollections.observableArrayList(modalController.getFilteredInvoices()));
        // tblInvoice.getSelectionModel().clearSelection();
        // clearSubTable();
        // }
    }

    private void handleExportPDF() {
        if (!isSelectedInvoice()) {
            NotificationUtils.showErrorAlert(AppMessages.text("invoice-controller.vui-long-chon-hoa-don"), AppMessages.text("dialog.title"));
            return;
        }
        handleExportPDF(selectedInvoice);
    }

    private void handleExportPDF(InvoiceDisplayDTO invoice) {
        if (invoice == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("invoice-controller.vui-long-chon-hoa-don"), AppMessages.text("dialog.title"));
            return;
        }
        selectedInvoice = invoice;
        Stage currentStage = (Stage) tblInvoice.getScene().getWindow();
        java.io.File targetFile = FileDialogUtils.chooseSavePdf(
                currentStage, "Lưu hóa đơn PDF", "HoaDon_" + invoice.getId() + ".pdf");
        if (targetFile == null) {
            return;
        }
        TaskUtil.executePublic(loadingOverlay,
                () -> PrintService.getInstance().printInvoiceForm(invoice.getId(), targetFile),
                result -> {
                    if (result.isSuccess()) {
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.text("excel-file-handler.loi"));
                    }
                });
    }

    private boolean isSelectedInvoice() {
        selectedInvoice = tblInvoice.getSelectionModel().getSelectedItem();
        return selectedInvoice != null;
    }
}
