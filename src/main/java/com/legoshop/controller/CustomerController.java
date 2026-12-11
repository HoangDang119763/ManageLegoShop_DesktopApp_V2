package com.legoshop.controller;

import com.legoshop.ui.component.ConfirmedAction;
import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.component.RowActionCell;
import com.legoshop.ui.component.SearchField;
import com.legoshop.ui.component.StatusBadgeCell;

import java.util.ArrayList;

import com.legoshop.service.CustomerService;
import com.legoshop.service.CustomerWorkbook;
import com.legoshop.service.StatusService;
import com.legoshop.dto.CustomerDisplayDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.dto.StatusDTO;
import com.legoshop.enums.PermissionKey;
import com.legoshop.enums.StatusType;
import com.legoshop.controller.ScreenController;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.dialog.FileDialogUtils;
import com.legoshop.ui.dialog.ModalBuilder;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.validation.ValidationUtils;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class CustomerController implements ScreenController {
    @FXML
    private TableView<CustomerDisplayDTO> tblCustomer;
    @FXML
    private TableColumn<CustomerDisplayDTO, Integer> tlb_col_customerId;
    @FXML
    private TableColumn<CustomerDisplayDTO, String> tlb_col_fullName;
    @FXML
    private TableColumn<CustomerDisplayDTO, String> tlb_col_phone;
    @FXML
    private TableColumn<CustomerDisplayDTO, String> tlb_col_address;
    @FXML
    private TableColumn<CustomerDisplayDTO, String> tlb_col_dob;
    @FXML
    private TableColumn<CustomerDisplayDTO, String> tlb_col_status;
    @FXML
    private TableColumn<CustomerDisplayDTO, String> tlb_col_updatedAt;
    @FXML
    private TableColumn<CustomerDisplayDTO, Void> tlb_col_actions;
    @FXML
    private SearchField searchField;
    @FXML
    private Button addBtn, refreshBtn, exportExcel, btnDownloadTemplate, btnImportExcel;
    private TextField txtSearch;
    private boolean canEditCustomer;
    private boolean canDeleteCustomer;
    @FXML
    private ComboBox<StatusDTO> cbStatusFilter;
    @FXML
    private ComboBox<String> cbBirthMonthFilter;
    @FXML
    private TextField txtAddressFilter;
    @FXML
    private DatePicker dpUpdatedFrom;
    @FXML
    private DatePicker dpUpdatedTo;
    @FXML
    private PaginationController paginationController;
    @FXML
    private AnchorPane mainContent;
    @FXML
    private StackPane loadingOverlay;

    private final int PAGE_SIZE = 14;
    private String keyword = "";
    private StatusDTO statusFilter = null;
    private CustomerDisplayDTO selectedCustomer;
    private boolean isResetting = false;

    // BUS instances - initialized once
    private CustomerService customerService;
    private StatusService statusService;

    // =====================
    // 1️⃣ LIFECYCLE & INITIALIZATION
    // =====================
    @FXML
    public void initialize() {
        txtSearch = searchField.getTextField();
        customerService = CustomerService.getInstance();
        statusService = StatusService.getInstance();

        tblCustomer.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Platform.runLater(() -> tblCustomer.getSelectionModel().clearSelection());

        hideButtonWithoutPermission();
        loadComboBox();
        loadTable();
        setupListeners();
        setupPagination();
        applyFilters();
    }

    // =====================
    // 2️⃣ UI SETUP (LOAD & CONFIG)
    // =====================
    private void loadComboBox() {
        ArrayList<StatusDTO> statusList = statusService.getAllByType(StatusType.CUSTOMER);
        StatusDTO allStatus = new StatusDTO(-1, AppMessages.text("ui.category.all.status"));
        cbStatusFilter.getItems().add(allStatus);
        cbStatusFilter.getItems().addAll(statusList);
        cbStatusFilter.getSelectionModel().selectFirst();

        if (cbBirthMonthFilter != null) {
            cbBirthMonthFilter.getItems().add(AppMessages.text("ui.customer.all.month"));
            for (int m = 1; m <= 12; m++) {
                cbBirthMonthFilter.getItems().add(AppMessages.text("ui.customer.month") + m);
            }
            cbBirthMonthFilter.getSelectionModel().selectFirst();
        }
    }

    @Override
    public void loadTable() {
        ValidationUtils validationUtils = ValidationUtils.getInstance();
        tlb_col_customerId.setCellValueFactory(new PropertyValueFactory<>("id"));
        tlb_col_fullName.setCellValueFactory(new PropertyValueFactory<>("fullName"));
        tlb_col_phone.setCellValueFactory(new PropertyValueFactory<>("phone"));
        tlb_col_address.setCellValueFactory(new PropertyValueFactory<>("address"));

        // Không cần gọi BUS - dateOfBirth đã có từ DTO
        tlb_col_dob.setCellValueFactory(cellData -> new SimpleStringProperty(
                validationUtils.formatDateTime(cellData.getValue().getDateOfBirth())));

        // Không cần gọi BUS - statusDescription đã có từ JOIN
        tlb_col_status.setCellValueFactory(cellData -> new SimpleStringProperty(
                cellData.getValue().getStatusDescription() != null ? cellData.getValue().getStatusDescription() : ""));

        tlb_col_updatedAt.setCellValueFactory(cellData -> new SimpleStringProperty(
                validationUtils.formatDateTimeWithHour(cellData.getValue().getUpdatedAt())));

        UiUtils.gI().addTooltipToColumn(tlb_col_fullName, 22);
        UiUtils.gI().addTooltipToColumn(tlb_col_address, 30);
        tlb_col_status.setCellFactory(StatusBadgeCell.forStatus());

        RowActionCell.Builder<CustomerDisplayDTO> actions = RowActionCell.<CustomerDisplayDTO>builder()
                .onEdit(canEditCustomer, this::handleEdit)
                .onDelete(canDeleteCustomer, row -> row.getId() != 1, this::handleDelete);
        tlb_col_actions.setCellFactory(actions.build());
        tlb_col_actions.setVisible(actions.hasActions());
    }

    private void setupPagination() {
        // Thiết lập callback: Khi trang đổi -> gọi hàm load dữ liệu
        paginationController.init(0, PAGE_SIZE, pageIndex -> {
            loadPageData(pageIndex, true);
        });
    }

    private void loadPageData(int pageIndex, boolean showOverlay) {
        String keyword = txtSearch.getText().trim();
        int statusId = (cbStatusFilter.getValue() == null) ? -1 : cbStatusFilter.getValue().getId();
        int birthMonth = (cbBirthMonthFilter == null) ? 0 : Math.max(0, cbBirthMonthFilter.getSelectionModel().getSelectedIndex());
        String addressKw = (txtAddressFilter == null) ? "" : txtAddressFilter.getText().trim();
        java.time.LocalDate updatedFrom = (dpUpdatedFrom == null) ? null : dpUpdatedFrom.getValue();
        java.time.LocalDate updatedTo = (dpUpdatedTo == null) ? null : dpUpdatedTo.getValue();

        // Sử dụng method DISPLAY version - JOIN status, không cần gọi BUS lẻ
        StackPane overlay = showOverlay ? loadingOverlay : null;
        int pageSize = paginationController.getPageSize();
        TaskUtil.executeSecure(overlay, PermissionKey.CUSTOMER_LIST_VIEW,
                () -> customerService.filterCustomersPagedForManageDisplay(keyword, statusId, birthMonth, addressKw,
                        updatedFrom, updatedTo, pageIndex, pageSize),
                result -> {
                    // Lấy dữ liệu CustomerDisplayDTO đã được JOIN
                    PagedResponse<CustomerDisplayDTO> res = result.getPagedData();

                    tblCustomer.setItems(FXCollections.observableArrayList(res.getItems()));

                    // Cập nhật tổng số trang dựa trên COUNT(*) từ DB
                    int totalPages = (int) Math.ceil((double) res.getTotalItems() / pageSize);
                    paginationController.setPageCount(totalPages > 0 ? totalPages : 1);

                    tblCustomer.getSelectionModel().clearSelection();
                });
    }

    @Override
    public void setupListeners() {
        cbStatusFilter.setOnAction(event -> handleStatusFilterChange());
        if (cbBirthMonthFilter != null) {
            cbBirthMonthFilter.setOnAction(event -> {
                if (!isResetting) {
                    applyFilters();
                }
            });
        }
        if (txtAddressFilter != null) {
            UiUtils.gI().applySearchDebounce(txtAddressFilter, 500, () -> {
                if (!isResetting) {
                    applyFilters();
                }
            });
        }
        if (dpUpdatedFrom != null) {
            dpUpdatedFrom.setOnAction(event -> {
                if (!isResetting) {
                    applyFilters();
                }
            });
        }
        if (dpUpdatedTo != null) {
            dpUpdatedTo.setOnAction(event -> {
                if (!isResetting) {
                    applyFilters();
                }
            });
        }
        UiUtils.gI().applySearchDebounce(txtSearch, 500, () -> handleKeywordChange());

        refreshBtn.setOnAction(event -> {
            resetFilters();
            Stage currentStage = (Stage) refreshBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, AppMessages.GENERAL_REFRESH_SUCCESS);
        });

        addBtn.setOnAction(e -> handleAdd());
        btnDownloadTemplate.setOnAction(e -> handleDownloadTemplate());
        btnImportExcel.setOnAction(e -> handleImportExcel());
        exportExcel.setOnAction(event -> {
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            handleExportExcel(stage);
        });
    }

    // =====================
    // 3️⃣ CRUD HANDLERS (Add/Edit/Detail/Delete)
    // =====================
    private void handleAdd() {
        CustomerModalController modalController = new ModalBuilder<CustomerModalController>(
                "/GUI/CustomerModal.fxml", CustomerModalController.class)
                .setTitle(AppMessages.text("ui.cusforsellingmodal.add.customer"))
                .modeAdd()
                .open();
        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) addBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            loadPageData(paginationController.getCurrentPage(), false);
        }
    }

    private void handleEdit(CustomerDisplayDTO customer) {
        if (customer == null) {
            NotificationUtils.showErrorAlert(AppMessages.CUSTOMER_NO_SELECTION, AppMessages.DIALOG_TITLE);
            return;
        }
        selectedCustomer = customer;
        CustomerModalController modalController = new ModalBuilder<CustomerModalController>(
                "/GUI/CustomerModal.fxml", CustomerModalController.class)
                .setTitle(AppMessages.text("ui.customer.edit.customer"))
                .modeEdit()
                .configure(c -> c.setCustomer(customer.getId()))
                .open();
        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) tblCustomer.getScene().getWindow();
            NotificationUtils.showToast(currentStage,
                    modalController.getResultMessage());
            loadPageData(paginationController.getCurrentPage(), false);
        }
    }

    private void handleDelete(CustomerDisplayDTO customer) {
        ConfirmedAction.run(tblCustomer, loadingOverlay, customer,
                AppMessages.CUSTOMER_NO_SELECTION, AppMessages.CUSTOMER_DELETE_CONFIRM, PermissionKey.CUSTOMER_DELETE,
                row -> customerService.delete(row.getId()), () -> loadPageData(0, false));
    }

    // =====================
    // 4️⃣ FILTER HANDLERS
    // =====================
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

    // =====================
    // 5️⃣ INTERFACE METHODS
    // =====================
    @Override
    public void applyFilters() {
        if (paginationController.getCurrentPage() == 0) {
            loadPageData(0, true); // Trường hợp đang ở trang 0 rồi thì phải gọi thủ công
        } else {
            paginationController.setCurrentPage(0);
        }
    }

    @Override
    public void resetFilters() {
        isResetting = true;

        cbStatusFilter.getSelectionModel().selectFirst();
        if (cbBirthMonthFilter != null) {
            cbBirthMonthFilter.getSelectionModel().selectFirst();
        }
        if (txtAddressFilter != null) {
            txtAddressFilter.clear();
        }
        if (dpUpdatedFrom != null) {
            dpUpdatedFrom.setValue(null);
        }
        if (dpUpdatedTo != null) {
            dpUpdatedTo.setValue(null);
        }
        txtSearch.clear();
        keyword = "";
        statusFilter = null;

        applyFilters();

        javafx.application.Platform.runLater(() -> isResetting = false);
    }

    @Override
    public void hideButtonWithoutPermission() {
        SessionManagerService session = SessionManagerService.getInstance();
        boolean canView = session.hasPermission(PermissionKey.CUSTOMER_LIST_VIEW);

        // Block entire view if no permission
        if (!canView) {
            mainContent.setVisible(false);
            mainContent.setManaged(false);
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
            return;
        }

        boolean canAdd = session.hasPermission(PermissionKey.CUSTOMER_INSERT);
        canEditCustomer = session.hasPermission(PermissionKey.CUSTOMER_UPDATE);
        canDeleteCustomer = session.hasPermission(PermissionKey.CUSTOMER_DELETE);

        if (!canAdd) {
            UiUtils.gI().setVisibleItem(addBtn);
            UiUtils.gI().setVisibleItem(btnDownloadTemplate);
            UiUtils.gI().setVisibleItem(btnImportExcel);
        }
    }

    // =====================
    // 6️⃣ UTILITY METHODS
    // =====================
    private boolean isNotSelectedCustomer() {
        selectedCustomer = tblCustomer.getSelectionModel().getSelectedItem();
        return selectedCustomer == null;
    }

    private void handleDownloadTemplate() {
        Stage stage = (Stage) btnDownloadTemplate.getScene().getWindow();
        java.io.File target = FileDialogUtils.chooseSaveExcel(stage, AppMessages.text("ui.customer.save.template.import.customer"), "MauNhapKhachHang.xlsx");
        if (target == null) return;
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.CUSTOMER_INSERT,
                () -> CustomerWorkbook.writeTemplate(target),
                result -> {
                    if (result.isSuccess()) NotificationUtils.showToast(stage, result.getMessage());
                    else NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                });
    }

    private void handleImportExcel() {
        Stage stage = (Stage) btnImportExcel.getScene().getWindow();
        java.io.File file = FileDialogUtils.chooseOpenExcel(stage, AppMessages.text("ui.customer.select.excel.import.customer"));
        if (file == null) return;
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.CUSTOMER_INSERT,
                () -> CustomerWorkbook.importFile(file),
                result -> {
                    if (result.isSuccess()) {
                        NotificationUtils.showToast(stage, result.getMessage());
                        loadPageData(0, false);
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    private void handleExportExcel(Stage stage) {
        java.io.File target = FileDialogUtils.chooseSaveExcel(stage, AppMessages.text("ui.customer.save.list.customer"), "DanhSachKhachHang.xlsx");
        if (target == null) return;
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.CUSTOMER_LIST_VIEW,
                () -> CustomerWorkbook.export(target),
                result -> {
                    if (result.isSuccess()) NotificationUtils.showToast(stage, result.getMessage());
                    else NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                });
    }

}
