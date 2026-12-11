package com.legoshop.controller;

import com.legoshop.ui.component.ConfirmedAction;
import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.component.RowActionCell;
import com.legoshop.ui.component.SearchableDropdown;
import com.legoshop.ui.component.SearchField;
import com.legoshop.ui.component.StatusBadgeCell;

import com.legoshop.service.DepartmentService;
import com.legoshop.service.EmployeeService;
import com.legoshop.service.PositionService;
import com.legoshop.service.RoleService;
import com.legoshop.service.StatusService;
import com.legoshop.dto.DepartmentDTO;
import com.legoshop.dto.EmployeeDisplayDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.dto.PositionDTO;
import com.legoshop.dto.RoleDTO;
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
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.math.BigDecimal;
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
    private TableColumn<EmployeeDisplayDTO, Void> tlb_col_actions;
    @FXML
    private SearchField searchField;
    @FXML
    private Button addBtn, refreshBtn, exportExcel, importExcel, btnDownloadTemplate;
    @FXML
    private AnchorPane mainContent;
    private TextField txtSearch;
    private boolean canViewDetailEmployee;
    private boolean canEditEmployee;
    private boolean canDeleteEmployee;
    @FXML
    private ComboBox<PositionDTO> cbPositionFilter;
    @FXML
    private ComboBox<DepartmentDTO> cbDepartmentFilter;
    @FXML
    private ComboBox<RoleDTO> cbRoleFilter;
    @FXML
    private ComboBox<String> cbGenderFilter;
    @FXML
    private ComboBox<StatusDTO> cbStatusFilter;
    @FXML
    private TextField txtMinSalary;
    @FXML
    private TextField txtMaxSalary;
    @FXML
    private PaginationController paginationController;
    @FXML
    private StackPane loadingOverlay;

    private String keyword = "";
    private PositionDTO positionFilter = null;
    private DepartmentDTO departmentFilter = null;
    private RoleDTO roleFilter = null;
    private String genderFilter = "";
    private StatusDTO statusFilter = null;
    private BigDecimal minSalary = null;
    private BigDecimal maxSalary = null;
    private EmployeeDisplayDTO selectedEmployeeTable;
    private boolean isResetting = false;

    private static final int PAGE_SIZE = 14;

    // BUS instances
    private EmployeeService employeeService;
    private PositionService posBus;
    private StatusService statusService;
    private DepartmentService departmentService;

    @FXML
    public void initialize() {
        txtSearch = searchField.getTextField();
        // Gán BUS instance một lần
        employeeService = EmployeeService.getInstance();
        posBus = PositionService.getInstance();
        statusService = StatusService.getInstance();
        departmentService = DepartmentService.getInstance();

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
        UiUtils.gI().addTooltipToColumn(tlb_col_username, 16);
        UiUtils.gI().addTooltipToColumn(tlb_col_fullName, 22);
        UiUtils.gI().addTooltipToColumn(tlb_col_role, 20);
        tlb_col_status.setCellFactory(StatusBadgeCell.forStatus());

        int currentLoginId = SessionManagerService.getInstance().employeeLoginId();
        RowActionCell.Builder<EmployeeDisplayDTO> actions = RowActionCell.<EmployeeDisplayDTO>builder()
                .onView(canViewDetailEmployee, this::handleDetailView)
                .onEdit(canEditEmployee, this::handleEditBtn)
                .onDelete(canDeleteEmployee,
                        row -> row.getEmployeeId() != 1 && row.getEmployeeId() != currentLoginId,
                        this::handleDeleteBtn);
        tlb_col_actions.setCellFactory(actions.build());
        tlb_col_actions.setVisible(actions.hasActions());
    }

    private void loadComboBox() {
        // Load Status ComboBox
        ArrayList<StatusDTO> statusList = statusService.getAllByType(StatusType.EMPLOYEE);
        StatusDTO allStatus = new StatusDTO(-1, AppMessages.text("ui.category.all.status"));
        cbStatusFilter.getItems().add(allStatus); // "Tất cả" option
        cbStatusFilter.getItems().addAll(statusList);

        // Load Position ComboBox
        ArrayList<PositionDTO> posList = posBus.getAll();
        PositionDTO allPos = new PositionDTO(-1, AppMessages.text("ui.employee.all"));
        cbPositionFilter.getItems().add(allPos); // "Tất cả" option
        cbPositionFilter.getItems().addAll(posList);
        cbPositionFilter.getSelectionModel().selectFirst();
        cbStatusFilter.getSelectionModel().selectFirst();
        SearchableDropdown.attach(cbPositionFilter, PositionDTO::getName);

        // Load Department ComboBox
        if (cbDepartmentFilter != null) {
            DepartmentDTO allDept = new DepartmentDTO();
            allDept.setId(-1);
            allDept.setName(AppMessages.text("ui.employee.all.department"));
            cbDepartmentFilter.getItems().add(allDept);
            ArrayList<DepartmentDTO> deptList = departmentService.getAll();
            if (deptList != null) {
                cbDepartmentFilter.getItems().addAll(deptList);
            }
            cbDepartmentFilter.getSelectionModel().selectFirst();
            SearchableDropdown.attach(cbDepartmentFilter, DepartmentDTO::getName);
        }

        // Load Role ComboBox
        if (cbRoleFilter != null) {
            RoleDTO allRole = new RoleDTO();
            allRole.setId(-1);
            allRole.setName(AppMessages.text("ui.employee.all.role"));
            cbRoleFilter.getItems().add(allRole);
            ArrayList<RoleDTO> roleList = RoleService.getInstance().getAllForUI();
            if (roleList != null) {
                cbRoleFilter.getItems().addAll(roleList);
            }
            cbRoleFilter.getSelectionModel().selectFirst();
            SearchableDropdown.attach(cbRoleFilter, RoleDTO::getName);
        }

        // Load Gender ComboBox
        if (cbGenderFilter != null) {
            cbGenderFilter.getItems().setAll(AppMessages.text("ui.employee.all.gender"), "Nam", "Nữ");
            cbGenderFilter.getSelectionModel().selectFirst();
        }
    }

    @Override
    public void setupListeners() {
        cbPositionFilter.setOnAction(event -> handlePositionFilterChange());
        cbStatusFilter.setOnAction(event -> handleStatusFilterChange());
        if (cbDepartmentFilter != null) {
            cbDepartmentFilter.setOnAction(event -> {
                if (!isResetting) {
                    departmentFilter = cbDepartmentFilter.getValue();
                    applyFilters();
                }
            });
        }
        if (cbRoleFilter != null) {
            cbRoleFilter.setOnAction(event -> {
                if (!isResetting) {
                    roleFilter = cbRoleFilter.getValue();
                    applyFilters();
                }
            });
        }
        if (cbGenderFilter != null) {
            cbGenderFilter.setOnAction(event -> {
                if (!isResetting) {
                    String val = cbGenderFilter.getValue();
                    genderFilter = (val == null || AppMessages.text("ui.employee.all.gender").equals(val)) ? "" : val;
                    applyFilters();
                }
            });
        }
        if (txtMinSalary != null) {
            UiUtils.gI().applySearchDebounce(txtMinSalary, 500, this::handleSalaryChange);
        }
        if (txtMaxSalary != null) {
            UiUtils.gI().applySearchDebounce(txtMaxSalary, 500, this::handleSalaryChange);
        }
        UiUtils.gI().applySearchDebounce(txtSearch, 500, () -> handleKeywordChange());

        refreshBtn.setOnAction(event -> {
            resetFilters();
            Stage currentStage = (Stage) refreshBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, AppMessages.text("general.refresh.success"));
        });

        addBtn.setOnAction(event -> handleAddBtn());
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
        if (isResetting)
            return;
        statusFilter = cbStatusFilter.getValue();
        applyFilters();
    }

    private void handleSalaryChange() {
        if (isResetting)
            return;
        try {
            String minText = txtMinSalary != null ? txtMinSalary.getText().trim() : "";
            minSalary = minText.isEmpty() ? null : new BigDecimal(minText);
            String maxText = txtMaxSalary != null ? txtMaxSalary.getText().trim() : "";
            maxSalary = maxText.isEmpty() ? null : new BigDecimal(maxText);
            applyFilters();
        } catch (NumberFormatException ignored) {
        }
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
        if (cbDepartmentFilter != null) {
            cbDepartmentFilter.getSelectionModel().selectFirst();
        }
        if (cbRoleFilter != null) {
            cbRoleFilter.getSelectionModel().selectFirst();
        }
        if (cbGenderFilter != null) {
            cbGenderFilter.getSelectionModel().selectFirst();
        }
        if (txtMinSalary != null) {
            txtMinSalary.clear();
        }
        if (txtMaxSalary != null) {
            txtMaxSalary.clear();
        }
        txtSearch.clear();
        keyword = "";
        positionFilter = null;
        departmentFilter = null;
        roleFilter = null;
        genderFilter = "";
        statusFilter = null;
        minSalary = null;
        maxSalary = null;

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
        int deptId = departmentFilter == null ? -1 : departmentFilter.getId();
        int roleId = roleFilter == null ? -1 : roleFilter.getId();

        StackPane overlay = showOverlay ? loadingOverlay : null;
        int pageSize = paginationController.getPageSize();
        TaskUtil.executeSecure(overlay, PermissionKey.EMPLOYEE_LIST_VIEW,
                () -> employeeService.filterEmployeesPagedForManageDisplay(keyword, posId, statusId,
                        deptId, roleId, genderFilter, minSalary, maxSalary, pageIndex, pageSize),
                result -> {
                    PagedResponse<EmployeeDisplayDTO> res = result.getPagedData();
                    tblEmployee.setItems(FXCollections.observableArrayList(res.getItems()));

                    // Cập nhật tổng số trang dựa trên COUNT(*) từ DB
                    int totalPages = (int) Math.ceil((double) res.getTotalItems() / pageSize);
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
        boolean canviewAccount = session.hasPermission(PermissionKey.EMPLOYEE_ACCOUNT_VIEW);
        boolean canResetAccountPassword = session.hasPermission(PermissionKey.EMPLOYEE_ACCOUNT_RESET_PASSWORD);
        boolean canUpdateAccountStatus = session.hasPermission(PermissionKey.EMPLOYEE_ACCOUNT_UPDATE_STATUS);
        canDeleteEmployee = session.hasPermission(PermissionKey.EMPLOYEE_DELETE);
        canViewDetailEmployee = canViewPersonal || canViewJob || canviewAccount;
        canEditEmployee = canUpdatePersonal || canUpdateJob || canUpdateAccountStatus
                || canResetAccountPassword;

        if (canViewDetailEmployee)
            tblEmployee.setRowFactory(tv -> {
                TableRow<EmployeeDisplayDTO> row = new TableRow<>();
                row.setOnMouseClicked(event -> {
                    if (event.getClickCount() == 2 && (!row.isEmpty())) {
                        handleDetailView(row.getItem());
                    }
                });
                return row;
            });

        if (!canAdd)
            UiUtils.gI().setVisibleItem(addBtn);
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

    public void handleDeleteBtn(EmployeeDisplayDTO employee) {
        ConfirmedAction.run(tblEmployee, loadingOverlay, employee,
                AppMessages.EMPLOYEE_NO_SELECTION, AppMessages.EMPLOYEE_DELETE_CONFIRM, PermissionKey.EMPLOYEE_DELETE,
                row -> EmployeeService.getInstance().delete(row.getEmployeeId()),
                () -> loadPageData(paginationController.getCurrentPage(), false));
    }

    public void handleEditBtn(EmployeeDisplayDTO employee) {
        if (employee == null) {
            NotificationUtils.showErrorAlert(AppMessages.EMPLOYEE_NO_SELECTION,
                    AppMessages.DIALOG_TITLE);
            return;
        }
        selectedEmployeeTable = employee;
        EmployeeModalController modalController = new ModalBuilder<EmployeeModalController>(
                "/GUI/EmployeeModal.fxml",
                EmployeeModalController.class)
                .modeEdit()
                .configure(c -> c.setData(employee.getEmployeeId()))
                .open();
        if (modalController != null) {
            loadPageData(paginationController.getCurrentPage(), false);
        }
    }

    private void handleDetailView(EmployeeDisplayDTO employee) {
        if (employee == null) {
            return;
        }
        selectedEmployeeTable = employee;
        new ModalBuilder<EmployeeModalController>("/GUI/EmployeeModal.fxml",
                EmployeeModalController.class)
                .setTitle(AppMessages.text("ui.employee.view.information.employee"))
                .modeDetail()
                .configure(c -> c.setData(employee.getEmployeeId()))
                .open();

    }

    private void handleExportExcel() {
        Stage currentStage = (Stage) exportExcel.getScene().getWindow();
        File targetFile = FileDialogUtils.chooseSaveExcel(
                currentStage, AppMessages.text("ui.employee.save.list.employee"), "DanhSachNhanVien.xlsx");
        if (targetFile == null) {
            return;
        }
        TaskUtil.executePublic(loadingOverlay,
                () -> ExcelService.getInstance().exportEmployeeToFileExcel(targetFile),
                result -> {
                    if (result.isSuccess()) {
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.text("excel-file-handler.error.title"));
                    }
                });
    }

    private void handleImportExcel() {
        try {
            // Open file chooser
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle(AppMessages.text("ui.employee.select.excel.import.employee"));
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
                            NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.text("excel-file-handler.error.title"));
                            return;
                        }

                        @SuppressWarnings("unchecked")
                        List<ImportEmployeeExcelDTO> importedData = (List<ImportEmployeeExcelDTO>) result.getData();

                        if (importedData == null || importedData.isEmpty()) {
                            NotificationUtils.showErrorAlert(AppMessages.text("employee-controller.workbook.empty"), AppMessages.text("excel-file-handler.error.title"));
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
            NotificationUtils.showErrorAlert(AppMessages.text("excel-import-service.error.prefix") + e.getMessage(), AppMessages.text("excel-file-handler.error.title"));
        }
    }

    private boolean isNotSelectedEmployee() {
        selectedEmployeeTable = tblEmployee.getSelectionModel().getSelectedItem();
        return selectedEmployeeTable == null;
    }

    private void handleDownloadTemplate() {
        Stage currentStage = (Stage) btnDownloadTemplate.getScene().getWindow();
        File targetFile = FileDialogUtils.chooseSaveExcel(
                currentStage, AppMessages.text("ui.employee.save.template.import.employee"), "MauNhapNhanVien.xlsx");
        if (targetFile == null) {
            return;
        }
        TaskUtil.executePublic(loadingOverlay,
                () -> TemplateGeneratorService.getInstance().generateEmployeeImportTemplate(targetFile),
                result -> {
                    if (result.isSuccess()) {
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.text("excel-file-handler.error.title"));
                    }
                });
    }
}
