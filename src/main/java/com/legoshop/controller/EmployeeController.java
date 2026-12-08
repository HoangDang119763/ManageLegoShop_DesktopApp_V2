package com.legoshop.controller;

import com.legoshop.ui.component.PaginationController;

import com.legoshop.service.DepartmentService;
import com.legoshop.service.EmployeeService;
import com.legoshop.service.EmploymentHistoryService;
import com.legoshop.service.PositionService;
import com.legoshop.service.StatusService;
import com.legoshop.dto.EmployeeDisplayDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.dto.PositionDTO;
import com.legoshop.dto.ImportEmployeeExcelDTO;
import com.legoshop.dto.StatusDTO;
import com.legoshop.enums.PermissionKey;
import com.legoshop.enums.StatusType;
import com.legoshop.controller.ScreenController;
import com.legoshop.service.ExcelService;
import com.legoshop.service.ExcelImportService;
import com.legoshop.security.SessionManagerService;
import com.legoshop.service.TemplateGeneratorService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.dialog.ModalBuilder;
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
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class EmployeeController implements ScreenController {
    @FXML
    private TableView<EmployeeDisplayDTO> tblEmployee;
    @FXML
    private TableColumn<EmployeeDisplayDTO, Integer> tlb_col_employeeId;
    @FXML
    private TableColumn<EmployeeDisplayDTO, String> tlb_col_fullName;
    @FXML
    private TableColumn<EmployeeDisplayDTO, String> tlb_col_gender;
    @FXML
    private TableColumn<EmployeeDisplayDTO, String> tlb_col_role;
    @FXML
    private TableColumn<EmployeeDisplayDTO, String> tlb_col_baseSalary;
    @FXML
    private TableColumn<EmployeeDisplayDTO, String> tlb_col_username;
    @FXML
    private TableColumn<EmployeeDisplayDTO, String> tlb_col_status;
    @FXML
    private Button addBtn, editBtn, deleteBtn, refreshBtn, exportExcel, importExcel, btnDownloadTemplate;
    @FXML
    private AnchorPane mainContent;
    @FXML
    private TextField txtSearch;
    @FXML
    private ComboBox<PositionDTO> cbPositionFilter;
    @FXML
    private ComboBox<StatusDTO> cbStatusFilter;
    @FXML
    private PaginationController paginationController;
    @FXML
    private StackPane loadingOverlay;

    private String keyword = "";
    private PositionDTO positionFilter = null;
    private StatusDTO statusFilter = null;
    private EmployeeDisplayDTO selectedEmployeeTable;
    private boolean isResetting = false;

    private static final int PAGE_SIZE = 14;

    // BUS instances
    private EmployeeService employeeService;
    private PositionService posBus;
    private StatusService statusService;
    private DepartmentService departmentService;
    private EmploymentHistoryService employmentHistoryService;

    @FXML
    public void initialize() {
        // Gán BUS instance một lần
        employeeService = EmployeeService.getInstance();
        posBus = PositionService.getInstance();
        statusService = StatusService.getInstance();
        departmentService = DepartmentService.getInstance();
        employmentHistoryService = EmploymentHistoryService.getInstance();

        tblEmployee.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Platform.runLater(() -> tblEmployee.getSelectionModel().clearSelection());

        loadComboBox();
        setupListeners();
        hideButtonWithoutPermission();
        loadTable();
        setupPagination();
        applyFilters();
    }

    @Override
    public void loadTable() {
        ValidationUtils validationUtils = ValidationUtils.getInstance();
        tlb_col_employeeId.setCellValueFactory(new PropertyValueFactory<>("employeeId"));
        tlb_col_fullName.setCellValueFactory(new PropertyValueFactory<>("fullName"));
        tlb_col_baseSalary.setCellValueFactory(cellData -> new SimpleStringProperty(
                validationUtils.formatCurrency(cellData.getValue().getWage())));
        tlb_col_username.setCellValueFactory(new PropertyValueFactory<>("username"));
        tlb_col_role.setCellValueFactory(new PropertyValueFactory<>("positionName"));
        tlb_col_gender.setCellValueFactory(new PropertyValueFactory<>("gender"));
        tlb_col_status.setCellValueFactory(new PropertyValueFactory<>("statusDescription"));
        UiUtils.gI().addTooltipToColumn(tlb_col_username, 10);
        UiUtils.gI().addTooltipToColumn(tlb_col_fullName, 15);
        UiUtils.gI().addTooltipToColumn(tlb_col_role, 13);
    }

    private void loadComboBox() {
        // Load Status ComboBox
        ArrayList<StatusDTO> statusList = statusService.getAllByType(StatusType.EMPLOYEE);
        StatusDTO allStatus = new StatusDTO(-1, "Tất cả trạng thái");
        cbStatusFilter.getItems().add(allStatus); // "Tất cả" option
        cbStatusFilter.getItems().addAll(statusList);

        // Load Role ComboBox
        ArrayList<PositionDTO> posList = posBus.getAll();
        PositionDTO allPos = new PositionDTO(-1, "Tất cả vị trí");
        cbPositionFilter.getItems().add(allPos); // "Tất cả" option
        cbPositionFilter.getItems().addAll(posList);
        cbPositionFilter.getSelectionModel().selectFirst();
        cbStatusFilter.getSelectionModel().selectFirst();
    }

    @Override
    public void setupListeners() {
        cbPositionFilter.setOnAction(event -> handlePositionFilterChange());
        cbStatusFilter.setOnAction(event -> handleStatusFilterChange());
        UiUtils.gI().applySearchDebounce(txtSearch, 500, () -> handleKeywordChange());

        refreshBtn.setOnAction(event -> {
            resetFilters();
            Stage currentStage = (Stage) refreshBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, "Làm mới thành công");
        });

        addBtn.setOnAction(event -> handleAddBtn());
        deleteBtn.setOnAction(e -> handleDeleteBtn());
        editBtn.setOnAction(e -> handleEditBtn());
        exportExcel.setOnAction(e -> handleExportExcel());
        importExcel.setOnAction(e -> handleImportExcel());
        btnDownloadTemplate.setOnAction(e -> handleDownloadTemplate());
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

    private void handlePositionFilterChange() {
        positionFilter = cbPositionFilter.getValue();
        applyFilters();
    }

    private void handleStatusFilterChange() {
        statusFilter = cbStatusFilter.getValue();
        applyFilters();
    }

    @Override
    public void applyFilters() {
        if (paginationController != null && paginationController.getCurrentPage() == 0) {
            loadPageData(0, true);
        } else if (paginationController != null) {
            paginationController.setCurrentPage(0);
        }
    }

    @Override
    public void resetFilters() {
        isResetting = true;

        cbPositionFilter.getSelectionModel().selectFirst();
        cbStatusFilter.getSelectionModel().selectFirst();
        txtSearch.clear();
        keyword = "";
        positionFilter = null;
        statusFilter = null;

        applyFilters();

        javafx.application.Platform.runLater(() -> isResetting = false);
    }

    private void setupPagination() {
        paginationController.init(0, PAGE_SIZE, pageIndex -> {
            loadPageData(pageIndex, true);
        });
    }

    private void loadPageData(int pageIndex, boolean showOverlay) {
        int statusId = statusFilter == null ? -1 : statusFilter.getId();
        int posId = positionFilter == null ? -1 : positionFilter.getId();

        StackPane overlay = showOverlay ? loadingOverlay : null;
        TaskUtil.executeSecure(overlay, PermissionKey.EMPLOYEE_LIST_VIEW,
                () -> employeeService.filterEmployeesPagedForManageDisplay(keyword, posId, statusId, pageIndex,
                        PAGE_SIZE),
                result -> {
                    PagedResponse<EmployeeDisplayDTO> res = result.getPagedData();
                    tblEmployee.setItems(FXCollections.observableArrayList(res.getItems()));

                    // Cập nhật tổng số trang dựa trên COUNT(*) từ DB
                    int totalPages = (int) Math.ceil((double) res.getTotalItems() / PAGE_SIZE);
                    paginationController.setPageCount(totalPages > 0 ? totalPages : 1);

                    tblEmployee.getSelectionModel().clearSelection();
                });
    }

    @Override
    public void hideButtonWithoutPermission() {
        SessionManagerService session = SessionManagerService.getInstance();
        boolean canView = session.hasPermission(PermissionKey.EMPLOYEE_LIST_VIEW);

        if (!canView) {
            mainContent.setVisible(false);
            mainContent.setManaged(false);
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
            return;
        }
        boolean canAdd = session.hasPermission(PermissionKey.EMPLOYEE_INSERT);
        boolean canViewPersonal = session.hasPermission(PermissionKey.EMPLOYEE_PERSONAL_VIEW);
        boolean canUpdatePersonal = session.hasPermission(PermissionKey.EMPLOYEE_PERSONAL_UPDATE);
        boolean canViewJob = session.hasPermission(PermissionKey.EMPLOYEE_JOB_VIEW);
        boolean canUpdateJob = session.hasPermission(PermissionKey.EMPLOYEE_JOB_UPDATE);
        boolean canViewPayrollInfo = session.hasPermission(PermissionKey.EMPLOYEE_PAYROLLINFO_VIEW);
        boolean canUpdatePayrollInfo = session.hasPermission(PermissionKey.EMPLOYEE_PAYROLLINFO_UPDATE);
        boolean canviewAccount = session.hasPermission(PermissionKey.EMPLOYEE_ACCOUNT_VIEW);
        boolean canResetAccountPassword = session.hasPermission(PermissionKey.EMPLOYEE_ACCOUNT_RESET_PASSWORD);
        boolean canUpdateAccountStatus = session.hasPermission(PermissionKey.EMPLOYEE_ACCOUNT_UPDATE_STATUS);
        boolean canDelete = session.hasPermission(PermissionKey.EMPLOYEE_DELETE);
        boolean canViewDetail = canViewPersonal || canViewJob || canViewPayrollInfo || canviewAccount;
        boolean canEdit = canUpdatePersonal || canUpdateJob || canUpdatePayrollInfo || canUpdateAccountStatus
                || canResetAccountPassword;

        if (canViewDetail)
            tblEmployee.setRowFactory(tv -> {
                TableRow<EmployeeDisplayDTO> row = new TableRow<>();
                row.setOnMouseClicked(event -> {
                    if (event.getClickCount() == 2 && (!row.isEmpty())) {
                        selectedEmployeeTable = row.getItem();
                        handleDetailView();
                    }
                });
                return row;
            });

        if (!canAdd)
            UiUtils.gI().setVisibleItem(addBtn);
        if (!canEdit)
            UiUtils.gI().setVisibleItem(editBtn);
        if (!canDelete)
            UiUtils.gI().setVisibleItem(deleteBtn);
    }

    public void handleAddBtn() {
        EmployeeAddModalController modalController = new ModalBuilder<EmployeeAddModalController>(
                "/GUI/EmployeeAddModal.fxml",
                EmployeeAddModalController.class)
                .open();
        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) addBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            loadPageData(paginationController.getCurrentPage(), false);
        }
    }

    public void handleDeleteBtn() {
        if (isNotSelectedEmployee()) {
            NotificationUtils.showErrorAlert(AppMessages.EMPLOYEE_NO_SELECTION,
                    AppMessages.DIALOG_TITLE);
            return;
        }

        if (!UiUtils.gI().showConfirmAlert(AppMessages.EMPLOYEE_DELETE_CONFIRM, AppMessages.DIALOG_TITLE_CONFIRM)) {
            return;
        }

        TaskUtil.executeSecure(loadingOverlay, PermissionKey.EMPLOYEE_DELETE,
                () -> EmployeeService.getInstance().delete(selectedEmployeeTable.getEmployeeId()),
                result -> {
                    Stage currentStage = (Stage) deleteBtn.getScene().getWindow();
                    NotificationUtils.showToast(currentStage, result.getMessage());
                    loadPageData(paginationController.getCurrentPage(), false);
                });

    }

    public void handleEditBtn() {
        if (isNotSelectedEmployee()) {
            NotificationUtils.showErrorAlert(AppMessages.EMPLOYEE_NO_SELECTION,
                    AppMessages.DIALOG_TITLE);
            return;
        }
        EmployeeModalController modalController = new ModalBuilder<EmployeeModalController>(
                "/GUI/EmployeeModal.fxml",
                EmployeeModalController.class)
                .modeEdit()
                .configure(c -> c.setData(selectedEmployeeTable.getEmployeeId()))
                .open();
        if (modalController != null) {
            loadPageData(paginationController.getCurrentPage(), false);
        }
    }

    private void handleDetailView() {
        new ModalBuilder<EmployeeModalController>("/GUI/EmployeeModal.fxml",
                EmployeeModalController.class)
                .setTitle("Xem thông tin nhân viên")
                .modeDetail()
                .configure(c -> c.setData(selectedEmployeeTable.getEmployeeId()))
                .open();

    }

    private void handleExportExcel() {
        TaskUtil.executePublic(loadingOverlay,
                () -> ExcelService.getInstance().exportEmployeeToFileExcel(),
                result -> {
                    Stage currentStage = (Stage) exportExcel.getScene().getWindow();
                    if (result.isSuccess()) {
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), "Lỗi");
                    }
                });
    }

    private void handleImportExcel() {
        try {
            // Open file chooser
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Chọn file Excel để nhập nhân viên");
            fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("File Excel (*.xlsx)", "*.xlsx"));

            Stage stage = (Stage) importExcel.getScene().getWindow();
            File selectedFile = fileChooser.showOpenDialog(stage);

            if (selectedFile == null) {
                return; // User cancelled
            }

            // Read and validate Excel data
            TaskUtil.executeSecure(loadingOverlay, PermissionKey.EMPLOYEE_INSERT,
                    () -> ExcelImportService.getInstance().readFromExcel(selectedFile.getAbsolutePath()),
                    result -> {
                        if (!result.isSuccess()) {
                            NotificationUtils.showErrorAlert(result.getMessage(), "Lỗi");
                            return;
                        }

                        @SuppressWarnings("unchecked")
                        List<ImportEmployeeExcelDTO> importedData = (List<ImportEmployeeExcelDTO>) result.getData();

                        if (importedData == null || importedData.isEmpty()) {
                            NotificationUtils.showErrorAlert("File Excel không chứa dữ liệu!", "Lỗi");
                            return;
                        }

                        // Validate imported data using EmployeeService
                        List<ImportEmployeeExcelDTO> validatedData = employeeService.validateImportData(importedData);

                        // Open confirm import modal with the validated data
                        ConfirmImportEmployeeModalController modalController = new ModalBuilder<ConfirmImportEmployeeModalController>(
                                "/GUI/ConfirmImportEmployeeModal.fxml",
                                ConfirmImportEmployeeModalController.class)
                                .configure(e -> e.setImportData(validatedData))
                                .open();

                        // If import was successful, refresh the employee list
                        if (modalController.isSaved()) {
                            Stage currentStage = (Stage) importExcel.getScene().getWindow();
                            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
                            loadPageData(paginationController.getCurrentPage(), false);
                        }
                    });
        } catch (Exception e) {
            NotificationUtils.showErrorAlert("Lỗi: " + e.getMessage(), "Lỗi");
        }
    }

    private boolean isNotSelectedEmployee() {
        selectedEmployeeTable = tblEmployee.getSelectionModel().getSelectedItem();
        return selectedEmployeeTable == null;
    }

    private void handleDownloadTemplate() {
        TaskUtil.executePublic(loadingOverlay,
                () -> TemplateGeneratorService.getInstance().generateEmployeeImportTemplate(),
                result -> {
                    Stage currentStage = (Stage) btnDownloadTemplate.getScene().getWindow();
                    if (result.isSuccess()) {
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), "Lỗi");
                    }
                });
    }
}