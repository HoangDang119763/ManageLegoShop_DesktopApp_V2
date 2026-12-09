package com.legoshop.controller;

import com.legoshop.ui.component.PaginationController;

import com.legoshop.service.AccountService;
import com.legoshop.service.DepartmentService;
import com.legoshop.service.EmployeeService;
import com.legoshop.service.PositionService;
import com.legoshop.service.RoleService;
import com.legoshop.service.StatusService;
import com.legoshop.dto.DepartmentDTO;
import com.legoshop.dto.EmployeeDTO;
import com.legoshop.dto.EmployeePersonalInfoDTO;
import com.legoshop.dto.EmployeeAccountInfoDTO;
import com.legoshop.dto.EmployeeJobInfoDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.dto.PositionDTO;
import com.legoshop.dto.RoleDTO;
import com.legoshop.dto.StatusDTO;
import com.legoshop.enums.PermissionKey;
import com.legoshop.enums.StatusType;
import com.legoshop.enums.Gender;
import com.legoshop.enums.Status;
import com.legoshop.controller.ModalController;
import com.legoshop.security.SessionManagerService;
import com.legoshop.service.ImageService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.ui.component.SearchableDropdown;
import com.legoshop.validation.ValidationUtils;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import lombok.Getter;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;

/**
 * Controller cho modal thêm/sửa/xem thông tin nhân viên
 * typeModal: 0 = Add, 1 = Edit, 2 = View (readonly)
 */
public class EmployeeModalController implements ModalController {
    // ==================== TOP SECTION ====================
    @FXML
    private Label modalName;

    // ==================== TAB PANE ====================
    @FXML
    private TabPane tabPaneEmployee;
    @FXML
    private Tab tabPersonal;
    @FXML
    private Tab tabAccount;
    @FXML
    private Tab tabJob;

    // ==================== TAB 1: PERSONAL INFO ====================
    @FXML
    private TextField txtEmployeeId;
    @FXML
    private ComboBox<StatusDTO> cbStatus;
    @FXML
    private TextField txtFirstName;
    @FXML
    private TextField txtLastName;
    @FXML
    private DatePicker dpDateOfBirth;
    @FXML
    private ComboBox<String> cbGender;
    @FXML
    private TextField txtPhone;
    @FXML
    private TextField txtEmail;
    @FXML
    private Button savePersonalBtn;

    // ==================== TAB 1: AVATAR ====================
    @FXML
    private ImageView imgAvatar; // Ảnh đại diện nhân viên
    @FXML
    private Button choseImg; // Nút chọn ảnh
    @FXML
    private Button resetImgBtn; // Nút reset ảnh
    private String avatarUrl = null; // Đường dẫn ảnh tạm thời

    // ==================== TAB 2: ACCOUNT INFO ====================
    @FXML
    private TextField txtUsername;
    @FXML
    private ComboBox<RoleDTO> cbRole;
    @FXML
    private ComboBox<StatusDTO> cbAccountStatus;
    @FXML
    private Label lblLastLogin;
    @FXML
    private Button btnResetPassword;
    @FXML
    private Button saveAccountBtn;
    @FXML
    private HBox detailPassword;

    // ==================== TAB 3: JOB INFO ====================
    @FXML
    private ComboBox<DepartmentDTO> cbDepartment;
    @FXML
    private ComboBox<PositionDTO> cbPosition;
    @FXML
    private Button saveJobBtn;


    // ==================== BOTTOM SECTION ====================
    @FXML
    private Label lblCreatedAt;
    @FXML
    private Label lblUpdatedAt;
    @FXML
    private Button closeBtn, headerCloseBtn;
    @FXML
    private StackPane loadingOverlay;

    @Getter
    private String resultMessage = "";
    private int typeModal; // 0=Add, 1=Edit, 2=View
    private EmployeeDTO employee;
    private int currentEmployeeId; // Store employee ID for lazy loading
    private RoleService roleService;
    private StatusService statusService;
    private DepartmentService departmentService;
    private PositionService positionService;
    private EmployeeService employeeService;
    private SessionManagerService session;
    private ValidationUtils validationUtils;
    private AccountService accountService;
    // Permission flags per tab
    private boolean canViewPersonal;
    private boolean canUpdatePersonal;
    private boolean canViewAccount;
    private boolean canUpdateAccount;
    private boolean canResetPassword;
    private boolean canViewJob;
    private boolean canUpdateJob;

    @FXML
    public void initialize() {
        // Load BUS instances
        roleService = RoleService.getInstance();
        statusService = StatusService.getInstance();
        departmentService = DepartmentService.getInstance();
        positionService = PositionService.getInstance();
        employeeService = EmployeeService.getInstance();
        session = SessionManagerService.getInstance();
        validationUtils = ValidationUtils.getInstance();
        accountService = AccountService.getInstance();

        // Set avatar ImageView properties
        imgAvatar.setPreserveRatio(false);

        // Load initial data
        loadGenderComboBox();
        setupDepartmentComboBox();
        setupPositionComboBox();
        loadRoleComboBox();
        loadStatusComboBox();
        loadAccountStatusComboBox();
        setupPermissions();
        hideTabWithoutPermission();
        // Setup listeners
        setupListeners();
        setupTabLoadingListeners();
    }

    /**
     * Setup permission flags for each tab
     */
    private void setupPermissions() {
        canViewPersonal = session.hasPermission(PermissionKey.EMPLOYEE_PERSONAL_VIEW);
        canUpdatePersonal = session.hasPermission(PermissionKey.EMPLOYEE_PERSONAL_UPDATE);
        canViewAccount = session.hasPermission(PermissionKey.EMPLOYEE_ACCOUNT_VIEW);
        canUpdateAccount = session.hasPermission(PermissionKey.EMPLOYEE_ACCOUNT_UPDATE_STATUS);
        canResetPassword = session.hasPermission(PermissionKey.EMPLOYEE_ACCOUNT_RESET_PASSWORD);
        canViewJob = session.hasPermission(PermissionKey.EMPLOYEE_JOB_VIEW);
        canUpdateJob = session.hasPermission(PermissionKey.EMPLOYEE_JOB_UPDATE);
    }

    /**
     * Thiết lập listener cho tab selection để lazy load dữ liệu
     * Mỗi tab chỉ tải dữ liệu khi người dùng click vào tab
     */
    private void setupTabLoadingListeners() {
        tabPaneEmployee.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            if (newTab == null || currentEmployeeId <= 0)
                return;

            // Tab 1: Thông tin cá nhân (Personal Info)
            if (newTab == tabPersonal) {
                loadTabPersonal();
            }

            // Tab 2: Tài khoản hệ thống (Account System)
            else if (newTab == tabAccount) {
                loadTabAccount();
            }

            // Tab 3: Đơn vị công tác (Job/Work Unit)
            else if (newTab == tabJob) {
                loadTabJob();
            }

        });
    }

    /**
     * Ẩn các tab mà user không có quyền xem
     */
    private void hideTabWithoutPermission() {
        // Tab 1: Personal Info
        if (!canViewPersonal) {
            tabPaneEmployee.getTabs().remove(tabPersonal);
        }

        // Tab 2: Account System
        if (!canViewAccount) {
            tabPaneEmployee.getTabs().remove(tabAccount);
        }

        // Tab 3: Job/Work Unit
        if (!canViewJob) {
            tabPaneEmployee.getTabs().remove(tabJob);
        }

    }

    private void loadGenderComboBox() {
        for (Gender gender : Gender.values()) {
            cbGender.getItems().add(gender.getDisplayName());
        }
        cbGender.getSelectionModel().selectFirst();
    }

    /**
     * Setup Department ComboBox với formatting cho inactive items
     */
    private void setupDepartmentComboBox() {
        ArrayList<DepartmentDTO> departmentOptions = departmentService.getAll();
        cbDepartment.setItems(FXCollections.observableArrayList(departmentOptions));
        SearchableDropdown.attach(cbDepartment, DepartmentDTO::getName);

        // Format inactive departments (màu xám, in nghiêng)
        int inactiveDeptId = statusService
                .getByTypeAndStatusName(StatusType.DEPARTMENT, Status.Department.INACTIVE).getId();

        UiUtils.gI().formatInactiveComboBox(
                cbDepartment,
                DepartmentDTO::getName,
                DepartmentDTO::getStatusId,
                inactiveDeptId);
    }

    /**
     * Attach warning listener cho Department khi chọn inactive item
     */
    private void attachDepartmentWarning(int initialDeptId) {
        int inactiveDeptId = statusService
                .getByTypeAndStatusName(StatusType.DEPARTMENT, Status.Department.INACTIVE).getId();

        UiUtils.gI().addSmartInactiveWarningListener(
                cbDepartment,
                DepartmentDTO::getId,
                DepartmentDTO::getStatusId,
                inactiveDeptId,
                initialDeptId,
                AppMessages.DEPARTMENT_DELETED_WARNING);
    }

    /**
     * Setup Position ComboBox
     */
    private void setupPositionComboBox() {
        ArrayList<PositionDTO> positions = positionService.getAll();
        cbPosition.setItems(FXCollections.observableArrayList(positions));
        SearchableDropdown.attach(cbPosition, PositionDTO::getName);
    }

    private void loadRoleComboBox() {
        ArrayList<RoleDTO> roles = RoleService.getInstance().getAll();
        if (SessionManagerService.getInstance().employeeRoleId() != 1)
            roles.removeIf(role -> role.getId() == 1);
        cbRole.getItems().addAll(roles);
        SearchableDropdown.attach(cbRole, RoleDTO::getName);
    }

    private void loadStatusComboBox() {
        ArrayList<StatusDTO> statusList = statusService.getAllByType(StatusType.EMPLOYEE);
        cbStatus.getItems().addAll(statusList);
    }

    private void loadAccountStatusComboBox() {
        ArrayList<StatusDTO> statusList = statusService.getAllByType(StatusType.ACCOUNT);
        cbAccountStatus.getItems().addAll(statusList);
    }

    /**
     * Setup job history table columns
     */
    private void setupListeners() {
        savePersonalBtn.setOnAction(e -> handleSavePersonal());
        saveAccountBtn.setOnAction(e -> handleSaveAccount());
        saveJobBtn.setOnAction(e -> handleSaveJob());
        btnResetPassword.setOnAction(e -> handleResetPassword());
        closeBtn.setOnAction(e -> handleClose());
        if (headerCloseBtn != null) {
            headerCloseBtn.setOnAction(e -> handleClose());
        }

        // Avatar button listeners
        choseImg.setOnAction(e -> handleChooseAvatar());
        resetImgBtn.setOnAction(e -> handleResetAvatar());
    }

    public void setTypeModal(int type) {
        typeModal = type;

        if (typeModal == 0) {
            modalName.setText("Thêm nhân viên");
            txtEmployeeId.setText("Hệ thống tự tạo");
        } else if (typeModal == 1) {
            modalName.setText("Sửa nhân viên");
        } else if (typeModal == 2) {
            modalName.setText("Xem thông tin nhân viên");
            setReadOnly();
        }
    }

    /**
     * Set employee ID and select initial tab dựa vào quyền
     */
    public void setData(int empId) {
        currentEmployeeId = empId;

        // Chọn tab đầu tiên mà user có quyền xem
        if (canViewPersonal) {
            tabPaneEmployee.getSelectionModel().select(tabPersonal);
            loadTabPersonal();
        } else if (canViewAccount) {
            tabPaneEmployee.getSelectionModel().select(tabAccount);
            loadTabAccount();
        } else if (canViewJob) {
            tabPaneEmployee.getSelectionModel().select(tabJob);
            loadTabJob();
        }
    }

    /**
     * Load dữ liệu cho Tab 1: Thông tin cá nhân (Async)
     */
    private void loadTabPersonal() {
        if (!canViewPersonal) {
            return;
        }

        TaskUtil.executePublic(
                loadingOverlay,
                () -> employeeService.getPersonalInfo(currentEmployeeId),
                result -> {
                    EmployeePersonalInfoDTO personalInfo = result.getData();
                    displayPersonalInfo(personalInfo);
                });
    }

    /**
     * Load dữ liệu cho Tab 2: Tài khoản hệ thống (Async)
     */
    private void loadTabAccount() {
        if (!canViewAccount) {
            return;
        }

        TaskUtil.executePublic(
                loadingOverlay,
                () -> employeeService.getAccountInfo(currentEmployeeId),
                result -> {
                    EmployeeAccountInfoDTO accountInfo = result.getData();
                    displayAccountInfo(accountInfo);
                });
    }

    /**
     * Load dữ liệu cho Tab 3: Đơn vị công tác (Async)
     */
    private void loadTabJob() {
        if (!canViewJob) {
            return;
        }

        TaskUtil.executePublic(
                loadingOverlay,
                () -> employeeService.getJobInfo(currentEmployeeId),
                result -> {
                    EmployeeJobInfoDTO jobInfo = result.getData();
                    displayJobInfo(jobInfo);
                });
    }

    /**
     * Load dữ liệu cho Tab 4: Bảo hiểm & Phúc lợi (Async)
     */
    /**
     * Display personal info on Tab 1
     */
    private void displayPersonalInfo(EmployeePersonalInfoDTO personalInfo) {
        if (personalInfo == null)
            return;

        txtEmployeeId.setText(String.valueOf(personalInfo.getEmployeeId()));
        txtFirstName.setText(personalInfo.getFirstName() != null ? personalInfo.getFirstName() : "");
        txtLastName.setText(personalInfo.getLastName() != null ? personalInfo.getLastName() : "");
        dpDateOfBirth.setValue(personalInfo.getDateOfBirth() != null ? personalInfo.getDateOfBirth() : null);
        cbGender.getSelectionModel().select(personalInfo.getGender() != null ? personalInfo.getGender() : "");
        txtPhone.setText(personalInfo.getPhone() != null ? personalInfo.getPhone() : "");
        txtEmail.setText(personalInfo.getEmail() != null ? personalInfo.getEmail() : "");

        // Load status
        if (personalInfo.getStatusId() != null) {
            for (StatusDTO status : cbStatus.getItems()) {
                if (status.getId() == personalInfo.getStatusId()) {
                    cbStatus.getSelectionModel().select(status);
                    break;
                }
            }
        }

        // Load avatar
        avatarUrl = personalInfo.getAvatarUrl();
        loadEmployeeAvatar(avatarUrl);

        lblCreatedAt.setText(validationUtils.formatDateTimeWithHour(personalInfo.getCreatedAt()));
        lblUpdatedAt.setText(validationUtils.formatDateTimeWithHour(personalInfo.getUpdatedAt()));

        if (!canUpdatePersonal) {
            txtFirstName.setEditable(false);
            txtLastName.setEditable(false);
            dpDateOfBirth.setDisable(true);
            cbGender.setDisable(true);
            txtPhone.setEditable(false);
            txtEmail.setEditable(false);
            cbStatus.setDisable(true);
            savePersonalBtn.setDisable(true);
            choseImg.setDisable(true);
            resetImgBtn.setDisable(true);
        } else if (typeModal != 1) {
            // Chỉ cho sửa avatar khi typeModal = 1 (Edit)
            choseImg.setDisable(true);
            resetImgBtn.setDisable(true);
        }
    }

    /**
     * Display account info on Tab 2
     */
    private void displayAccountInfo(EmployeeAccountInfoDTO accountInfo) {
        if (accountInfo == null)
            return;

        txtUsername.setText(accountInfo.getUsername() != null ? accountInfo.getUsername() : "");
        lblLastLogin.setText(accountInfo.getLastLogin() != null
                ? validationUtils.formatDateTimeWithHour(accountInfo.getLastLogin())
                : "Chưa có lần đăng nhập");

        // Set role
        if (accountInfo.getRoleId() != null && accountInfo.getRoleId() > 0) {
            for (RoleDTO role : cbRole.getItems()) {
                if (role.getId() == accountInfo.getRoleId()) {
                    cbRole.getSelectionModel().select(role);
                    break;
                }
            }
        }

        // Set account status
        if (accountInfo.getAccountStatusId() != null && accountInfo.getAccountStatusId() > 0) {
            StatusDTO accountStatus = statusService.getById(accountInfo.getAccountStatusId());
            if (accountStatus != null) {
                cbAccountStatus.getSelectionModel().select(accountStatus);
            }
        }

        // Set created/updated time
        lblCreatedAt.setText(validationUtils.formatDateTimeWithHour(accountInfo.getCreatedAt()));
        lblUpdatedAt.setText(validationUtils.formatDateTimeWithHour(accountInfo.getUpdatedAt()));

        if (!canUpdateAccount && !canResetPassword) {
            cbRole.setDisable(true);
            cbAccountStatus.setDisable(true);
            btnResetPassword.setDisable(true);
            saveAccountBtn.setDisable(true);
        } else if (!canResetPassword) {
            btnResetPassword.setDisable(true);
        }
    }

    /**
     * Display job info on Tab 3
     */
    private void displayJobInfo(EmployeeJobInfoDTO jobInfo) {
        if (jobInfo == null)
            return;

        // Set department and attach warning listener
        int initialDeptId = jobInfo.getDepartmentId() != null ? jobInfo.getDepartmentId() : -1;
        attachDepartmentWarning(initialDeptId);

        if (jobInfo.getDepartmentId() != null) {
            DepartmentDTO dept = departmentService.getById(jobInfo.getDepartmentId());
            if (dept != null) {
                cbDepartment.getSelectionModel().select(dept);
            }
        }

        // Set position
        if (jobInfo.getPositionId() != null) {
            PositionDTO position = positionService.getById(jobInfo.getPositionId());
            if (position != null) {
                cbPosition.getSelectionModel().select(position);
            }
        }

        // Set created/updated time
        lblCreatedAt.setText(validationUtils.formatDateTimeWithHour(jobInfo.getCreatedAt()));
        lblUpdatedAt.setText(validationUtils.formatDateTimeWithHour(jobInfo.getUpdatedAt()));


        if (!canUpdateJob) {
            cbDepartment.setDisable(true);
            cbPosition.setDisable(true);
            saveJobBtn.setDisable(true);
        }
    }

    /**
     * Handle save personal info (Tab 1)
     * Cập nhật: firstName, lastName, dateOfBirth, gender, phone, email
     */
    private void setReadOnly() {
        // Disable all input controls
        txtFirstName.setEditable(false);
        txtLastName.setEditable(false);
        txtPhone.setEditable(false);
        txtEmail.setEditable(false);

        UiUtils.gI().setReadOnlyComboBox(cbAccountStatus);
        UiUtils.gI().setReadOnlyItem(dpDateOfBirth);
        UiUtils.gI().setReadOnlyComboBox(cbGender);
        UiUtils.gI().setReadOnlyComboBox(cbDepartment);
        UiUtils.gI().setReadOnlyComboBox(cbPosition);
        UiUtils.gI().setReadOnlyComboBox(cbRole);
        UiUtils.gI().setReadOnlyComboBox(cbStatus);
        UiUtils.gI().setVisibleItem(detailPassword);
        // Hide all save buttons
        UiUtils.gI().setReadOnlyItem(savePersonalBtn);
        UiUtils.gI().setReadOnlyItem(saveAccountBtn);
        UiUtils.gI().setReadOnlyItem(saveJobBtn);
        UiUtils.gI().setReadOnlyItem(btnResetPassword);
        choseImg.setVisible(false);
        resetImgBtn.setVisible(false);
    }

    private void handleSavePersonal() {
        // Validation
        if (txtFirstName.getText().trim().isEmpty() || txtLastName.getText().trim().isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.ho-ten-khong-duoc-de-trong"), AppMessages.DIALOG_TITLE);
            return;
        }

        if (dpDateOfBirth.getValue() == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.ngay-sinh-khong-duoc-de-trong"), AppMessages.DIALOG_TITLE);
            return;
        }

        if (cbGender.getSelectionModel().getSelectedItem() == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.gioi-tinh-khong-duoc-de-trong"), AppMessages.DIALOG_TITLE);
            return;
        }

        if (txtPhone.getText().trim().isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.so-dien-thoai-khong-duoc-de-trong"), AppMessages.DIALOG_TITLE);
            return;
        }

        if (cbStatus.getSelectionModel().getSelectedItem() == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.trang-thai-khong-duoc-de-trong"), AppMessages.DIALOG_TITLE);
            return;
        }

        // Xử lý Avatar (tùy chọn - không bắt buộc)
        String finalAvatarUrl = null;
        if (typeModal == 1 && avatarUrl != null && !avatarUrl.trim().isEmpty()) {
            try {
                // Nếu avatarUrl khác với đường dẫn cũ (có chọn ảnh mới)
                if (!avatarUrl.equals(txtEmployeeId.getText()) && !avatarUrl.startsWith("images/")) {
                    finalAvatarUrl = ImageService.gI().saveEmployeeAvatar(String.valueOf(currentEmployeeId), avatarUrl);
                } else {
                    // Giữ nguyên avatar cũ hoặc reset thành null
                    finalAvatarUrl = avatarUrl.startsWith("images/") ? avatarUrl : null;
                }
            } catch (IOException ex) {
                NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.loi-luu-anh") + ex.getMessage(), AppMessages.DIALOG_TITLE);
                return;
            }
        }

        // Build EmployeeDTO with personal info
        EmployeeDTO personal = new EmployeeDTO();
        personal.setId(currentEmployeeId);
        personal.setFirstName(txtFirstName.getText().trim());
        personal.setLastName(txtLastName.getText().trim());
        personal.setDateOfBirth(dpDateOfBirth.getValue());
        personal.setGender(cbGender.getValue());
        personal.setPhone(txtPhone.getText().trim());
        personal.setEmail(txtEmail.getText().trim());
        personal.setStatusId(cbStatus.getSelectionModel().getSelectedItem().getId());
        personal.setAvatarUrl(finalAvatarUrl);

        // Save to database
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.EMPLOYEE_PERSONAL_UPDATE,
                () -> employeeService.updatePersonalInfoByAdmin(personal),
                result -> {
                    if (result.isSuccess()) {
                        Stage currentStage = (Stage) savePersonalBtn.getScene().getWindow();
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    /**
     * Handle save account info (Tab 2)
     * Cập nhật: role, account status
     */
    private void handleSaveAccount() {
        if (currentEmployeeId <= 0) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.thong-tin-nhan-vien-khong-hop-le"), AppMessages.DIALOG_TITLE);
            return;
        }

        RoleDTO selectedRole = cbRole.getSelectionModel().getSelectedItem();
        if (selectedRole == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.vai-tro-he-thong-khong-duoc-de-trong"), AppMessages.DIALOG_TITLE);
            return;
        }

        StatusDTO selectedStatus = cbAccountStatus.getSelectionModel().getSelectedItem();
        if (selectedStatus == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.trang-thai-tai-khoan-khong-duoc-de-trong"), AppMessages.DIALOG_TITLE);
            return;
        }

        // Update account role and status
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.EMPLOYEE_ACCOUNT_UPDATE_STATUS,
                () -> employeeService.updateAccountRoleAndStatus(currentEmployeeId, selectedRole.getId(),
                        selectedStatus.getId()),
                result -> {
                    if (result.isSuccess()) {
                        Stage currentStage = (Stage) saveAccountBtn.getScene().getWindow();
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    /**
     * Handle save job info (Tab 3)
     * Cập nhật: department
     */
    private void handleSaveJob() {
        // Validation
        DepartmentDTO selectedDept = cbDepartment.getSelectionModel().getSelectedItem();
        if (selectedDept == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.phong-ban-khong-duoc-de-trong"), AppMessages.DIALOG_TITLE);
            return;
        }

        PositionDTO selectedPosition = cbPosition.getSelectionModel().getSelectedItem();
        if (selectedPosition == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.vi-tri-khong-duoc-de-trong"), AppMessages.DIALOG_TITLE);
            return;
        }

        // Build EmployeeDTO with job info
        EmployeeDTO jobInfo = new EmployeeDTO();
        jobInfo.setId(currentEmployeeId);
        jobInfo.setDepartmentId(selectedDept.getId());
        jobInfo.setPositionId(selectedPosition.getId());

        // Save to database
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.EMPLOYEE_JOB_UPDATE,
                () -> employeeService.updateJobInfo(jobInfo),
                result -> {
                    if (result.isSuccess()) {
                        Stage currentStage = (Stage) saveJobBtn.getScene().getWindow();
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    /**
     * Handle reset password (Button on Tab 2)
     * Reset mật khẩu thành 123456 và ép user phải đăng nhập lại
     */
    private void handleResetPassword() {
        if (currentEmployeeId <= 0) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.thong-tin-nhan-vien-khong-hop-le"), AppMessages.DIALOG_TITLE);
            return;
        }

        // Confirm before reset
        boolean confirmed = UiUtils.gI().showConfirmAlert(
                AppMessages.text("employee-modal-controller.ban-chac-chan-muon-reset-mat-khau-nhan"),
                AppMessages.DIALOG_TITLE);

        if (!confirmed)
            return;

        // Reset password
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.EMPLOYEE_ACCOUNT_RESET_PASSWORD,
                () -> employeeService.resetAccountPassword(currentEmployeeId),
                result -> {
                    if (result.isSuccess()) {
                        Stage currentStage = (Stage) btnResetPassword.getScene().getWindow();
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    private void handleClose() {
        Stage stage = (Stage) closeBtn.getScene().getWindow();
        stage.close();
    }

    // ==================== 🖼️ AVATAR HANDLERS ====================
    /**
     * Chọn ảnh đại diện từ hệ thống tệp
     */
    private void handleChooseAvatar() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.getExtensionFilters()
                .add(new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));

        File file = fileChooser.showOpenDialog(null);
        if (file != null) {
            Image image = new Image(file.toURI().toString());
            imgAvatar.setImage(image);
            // Force fill ImageView bằng cách reload properties
            imgAvatar.setPreserveRatio(false);
            avatarUrl = file.toURI().toString();
        }
    }

    /**
     * Reset ảnh đại diện về mặc định
     */
    private void handleResetAvatar() {
        if (!UiUtils.gI().showConfirmAlert(AppMessages.text("employee-modal-controller.ban-co-chac-muon-xoa-anh-dai-dien"), AppMessages.DIALOG_TITLE_CONFIRM)) {
            return;
        }

        Image image = null;
        URL resource = getClass().getResource("/images/default/default.png");
        if (resource != null) {
            image = new Image(resource.toExternalForm());
        } else {
            System.err.println("Resource not found: /images/default/default.png");
        }

        if (image != null) {
            imgAvatar.setImage(image);
            // Force fill ImageView bằng cách reload properties
            imgAvatar.setPreserveRatio(false);
            avatarUrl = null; // Set null để xóa avatar
            NotificationUtils.showInfoAlert(AppMessages.text("employee-modal-controller.anh-dai-dien-da-duoc-xoa"), AppMessages.DIALOG_TITLE);
        }
    }

    /**
     * Load và hiển thị ảnh đại diện
     */
    private void loadEmployeeAvatar(String avatarUrlPath) {
        File imageFile = null;
        Image image = null;

        if (avatarUrlPath != null && !avatarUrlPath.isEmpty()) {
            imageFile = new File(avatarUrlPath);
        }

        if (imageFile != null && imageFile.exists()) {
            image = new Image(imageFile.toURI().toString());
        } else {
            URL resource = getClass().getResource("/images/default/default.png");
            if (resource != null) {
                image = new Image(resource.toExternalForm());
            } else {
                System.err.println("Resource not found: /images/default/default.png");
            }
        }

        if (image != null && imgAvatar != null) {
            imgAvatar.setImage(image);
            // Force fill ImageView bằng cách reload properties
            imgAvatar.setPreserveRatio(false);
        }
    }
}
