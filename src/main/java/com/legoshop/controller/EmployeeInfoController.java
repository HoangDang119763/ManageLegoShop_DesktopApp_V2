package com.legoshop.controller;

import com.legoshop.ui.component.PaginationController;

import com.legoshop.service.EmployeeService;
import com.legoshop.service.AccountService;
import com.legoshop.service.DepartmentService;
import com.legoshop.service.RoleService;
import com.legoshop.service.StatusService;
import com.legoshop.dto.EmployeeDTO;
import com.legoshop.dto.EmployeeAccountInfoDTO;
import com.legoshop.dto.EmployeeJobInfoDTO;
import com.legoshop.dto.EmployeePersonalInfoBundle;
import com.legoshop.dto.EmployeePersonalInfoDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.validation.ValidationUtils;
import com.legoshop.security.SessionManagerService;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.net.URL;

/**
 * Controller quản lý màn hình thông tin nhân viên (Employee Info)
 * Chức năng:
 * - Hiển thị thông tin cá nhân của nhân viên (bên trái)
 * - Cho phép đổi mật khẩu (bên phải)
 */
@Slf4j
public class EmployeeInfoController {
    // ==================== TAB PANE ====================
    @FXML
    private TabPane tabPaneInfo; // Tab pane chính
    @FXML
    private Tab tabPersonalInfo; // Tab Hồ sơ nhân viên
    @FXML
    private Tab tabAccountSecurity; // Tab Bảo mật tài khoản

    // ==================== PHẦN HIỂN THỊ THÔNG TIN (Left Panel)
    // ====================
    // Profile Info Section
    @FXML
    private TextField lblEmployeeId; // Mã nhân viên (readonly)
    @FXML
    private TextField lblGender; // Giới tính (readonly)
    @FXML
    private TextField lblDepartmentName; // Phòng ban (readonly)
    @FXML
    private TextField lblRoleName; // Vai trò (readonly)
    @FXML
    private TextField lblStatus; // Trạng thái (readonly)
    @FXML
    private TextField lblPositionName; // Tên vị trí (readonly)

    // Contact Info Section
    @FXML
    private TextField lblFirstName; // Họ đệm
    @FXML
    private TextField lblLastName; // Tên
    @FXML
    private DatePicker dpDateOfBirth; // Ngày sinh
    @FXML
    private TextField lblPhone; // Điện thoại
    @FXML
    private TextField lblEmail; // Email
    // Role + Department Section
    // Benefits Section

    // Metadata
    @FXML
    private Label lblCreatedAt; // Ngày tạo hồ sơ (readonly)
    @FXML
    private Label lblUpdatedAt; // Cập nhật cuối (readonly)
    @FXML
    private Button btnUpdateInfo; // Nút lưu thông tin

    // ==================== PHẦN ĐỔI MẬT KHẨU (Right Panel) ====================
    @FXML
    private TextField lblUsername; // Tên tài khoản (readonly)
    @FXML
    private PasswordField txtOldPassword; // Mật khẩu cũ
    @FXML
    private PasswordField txtNewPassword; // Mật khẩu mới
    @FXML
    private PasswordField txtConfirmPassword; // Xác nhận mật khẩu mới
    @FXML
    private Button btnChangePassword; // Nút đổi mật khẩu
    @FXML
    private Button btnClear; // Nút xóa form
    @FXML
    private VBox vboxPersonalInfo; // Container thông tin cá nhân
    @FXML
    private ImageView imgAvatar; // Ảnh đại diện nhân viên
    @FXML
    private Label lblLastLogin;
    @FXML
    private StackPane loadingOverlay;

    // ==================== TAB CONTROLLERS ====================

    // ==================== LƯƠNG & CÔNG TÁC TAB (Salary & Work History)
    // ====================
    // Gán một lần trong initialize() để tránh gọi getInstance() nhiều lần
    private EmployeeService employeeService;
    private AccountService accountService;
    private DepartmentService departmentService;
    private RoleService roleService;
    private StatusService statusService;
    public SessionManagerService sessionManagerService;

    // ==================== 📍 LIFECYCLE & INITIALIZATION ====================

    @FXML
    public void initialize() {
        // Khởi tạo BUS instances một lần
        employeeService = EmployeeService.getInstance();
        accountService = AccountService.getInstance();
        departmentService = DepartmentService.getInstance();
        roleService = RoleService.getInstance();
        statusService = StatusService.getInstance();
        sessionManagerService = SessionManagerService.getInstance();

        // Set avatar ImageView properties
        imgAvatar.setPreserveRatio(false);

        setupListeners();
        setupTabLoadingListeners();

        // if (sessionManagerService.employeeRoleId() == 1) {
        // loadTabAccountSecurity();
        // } else {
        loadTabPersonalInfo();
        // }
    }

    /**
     * Thiết lập listener cho tab selection để lazy load dữ liệu
     * Mỗi tab chỉ tải dữ liệu khi người dùng click vào tab
     */
    private void setupTabLoadingListeners() {
        tabPaneInfo.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            if (newTab == null)
                return;

            // Tab 1: Hồ sơ nhân viên (Personal Info)
            if (newTab == tabPersonalInfo) {
                loadTabPersonalInfo();
            }

            // Tab 3: Bảo mật tài khoản (Account Security)
            else if (newTab == tabAccountSecurity) {
                loadTabAccountSecurity();
            }
        });
    }

    /**
     * Load dữ liệu cho Tab 1: Hồ sơ nhân viên (Async)
     */
    private void loadTabPersonalInfo() {
        int empId = sessionManagerService.employeeLoginId();

        TaskUtil.executePublic(
                loadingOverlay,
                () -> employeeService.getPersonalInfoComplete(empId),
                bundleResult -> {
                    EmployeePersonalInfoBundle bundle = bundleResult.getData();
                    EmployeePersonalInfoDTO personalInfo = bundle.getPersonalInfo();
                    EmployeeJobInfoDTO jobInfo = bundle.getJobInfo();

                    // // Nếu là IT Admin hệ thống -> ẩn hồ sơ cá nhân
                    // if (jobInfo.getRoleId() != null && jobInfo.getRoleId() == 1) {
                    // return;
                    // }
                    displayPersonalInfo(personalInfo, jobInfo);
                });
    }

    /**
     * Load dữ liệu cho Tab 2: Thông tin lương & công tác (Async)
     * Luôn lấy dữ liệu mới từ DB để đảm bảo dữ liệu không bị cũ
     */
    /**
     * Load dữ liệu cho Tab 3: Bảo mật tài khoản (Async)
     * Luôn lấy dữ liệu mới từ DB để đảm bảo dữ liệu không bị cũ
     */
    private void loadTabAccountSecurity() {
        int empId = sessionManagerService.employeeLoginId();

        TaskUtil.executePublic(
                loadingOverlay,
                () -> employeeService.getAccountInfo(empId),
                accountInfoResult -> {
                    EmployeeAccountInfoDTO accountInfo = accountInfoResult.getData();
                    displayAccountSecurityInfo(accountInfo);
                });
    }

    // ==================== 🎨 UI SETUP & DATA LOADING ====================
    /**
     * Thiết lập sự kiện cho các nút
     */
    private void setupListeners() {
        btnChangePassword.setOnAction(e -> handleChangePassword());
        btnClear.setOnAction(e -> handleClear());
        btnUpdateInfo.setOnAction(e -> handleUpdateInfo());
    }

    /**
     * Ẩn thông tin nhân viên khỏi UI
     */
    // Tab 1: Hiển thị thông tin nhân viên
    private void displayPersonalInfo(EmployeePersonalInfoDTO personalInfo, EmployeeJobInfoDTO jobInfo) {
        if (personalInfo == null)
            return;

        // Profile Info
        lblEmployeeId.setText(String.valueOf(personalInfo.getEmployeeId()));
        lblGender.setText(personalInfo.getGender() != null ? personalInfo.getGender() : "");
        lblDepartmentName.setText(jobInfo != null ? jobInfo.getDepartmentName() : "");
        lblPositionName.setText(
                sessionManagerService.getPositionName() != null ? sessionManagerService.getPositionName() : "");
        // Role is managed in account, not in job info
        lblRoleName.setText(sessionManagerService.getRoleName() != null ? sessionManagerService.getRoleName() : "");
        lblStatus.setText(jobInfo.getStatusDescription() != null ? jobInfo.getStatusDescription() : "");

        // Contact Info
        lblFirstName.setText(personalInfo.getFirstName() != null ? personalInfo.getFirstName() : "");
        lblLastName.setText(personalInfo.getLastName() != null ? personalInfo.getLastName() : "");
        dpDateOfBirth.setValue(
                personalInfo.getDateOfBirth() != null ? personalInfo.getDateOfBirth() : null);
        lblPhone.setText(personalInfo.getPhone() != null ? personalInfo.getPhone() : "");
        lblEmail.setText(personalInfo.getEmail() != null ? personalInfo.getEmail() : "");

        // Avatar
        loadEmployeeAvatar(personalInfo.getAvatarUrl());

        // Metadata
        lblCreatedAt.setText(ValidationUtils.getInstance().formatDateTimeWithHour(personalInfo.getCreatedAt()));
        lblUpdatedAt.setText(ValidationUtils.getInstance().formatDateTimeWithHour(personalInfo.getUpdatedAt()));
    }

    private void displayAccountSecurityInfo(EmployeeAccountInfoDTO accountInfo) {
        if (accountInfo == null) {
            lblUsername.setText("");
            return;
        }

        lblUsername.setText(accountInfo.getUsername() != null ? accountInfo.getUsername() : "");

        // Nếu DTO Account có trường lastLogin, hiển thị tại đây
        lblLastLogin.setText(ValidationUtils.getInstance().formatDateTimeWithHour(accountInfo.getLastLogin()));
    }

    // ==================== 👤 EMPLOYEE INFO HANDLERS ====================

    /**
     * Xử lý cập nhật thông tin cá nhân của nhân viên
     * Validate input trước khi gửi request cập nhật
     */
    private void handleUpdateInfo() {
        // Validate input trước
        String validationError = validateUpdateInfoFields();
        if (validationError != null) {
            NotificationUtils.showErrorAlert(validationError, AppMessages.DIALOG_TITLE);
            return;
        }

        EmployeeDTO employee = new EmployeeDTO();

        // Cập nhật các trường từ UI
        employee.setId(sessionManagerService.employeeLoginId());
        employee.setFirstName(lblFirstName.getText().trim());
        employee.setLastName(lblLastName.getText().trim());
        employee.setDateOfBirth(dpDateOfBirth.getValue());
        employee.setPhone(lblPhone.getText().trim());
        employee.setEmail(lblEmail.getText().trim());

        TaskUtil.executePublic(
                loadingOverlay,
                // 1. Chỉ truyền logic BUS thuần túy
                () -> EmployeeService.getInstance().updatePersonalInfoBySelf(employee),

                // 2. Xử lý khi thành công (Chạy trên UI Thread)
                result -> {
                    loadTabPersonalInfo(); // Reload personal info tab
                    Stage stage = (Stage) btnUpdateInfo.getScene().getWindow();
                    NotificationUtils.showToast(
                            stage,
                            result.getMessage());

                });
    }

    private String validateUpdateInfoFields() {
        ValidationUtils validator = ValidationUtils.getInstance();

        // 1. Kiểm tra Họ đệm
        String firstName = lblFirstName.getText().trim();
        if (firstName.isEmpty()) {
            focus(lblFirstName);
            return AppMessages.text("ui.employeeinfo.middle.name.required");
        }
        if (!validator.validateVietnameseText100(firstName)) {
            focus(lblFirstName);
            return AppMessages.text("ui.employeeinfo.middle.name.pending.and.no");
        }

        // 2. Kiểm tra Tên
        String lastName = lblLastName.getText().trim();
        if (lastName.isEmpty()) {
            focus(lblLastName);
            return AppMessages.text("ui.employeeinfo.name.required");
        }
        if (!validator.validateVietnameseText100(lastName)) {
            focus(lblLastName);
            return AppMessages.text("ui.employeeinfo.name.pending.and.no");
        }

        // 3. Kiểm tra Ngày sinh
        if (dpDateOfBirth.getValue() == null) {
            dpDateOfBirth.requestFocus();
            return AppMessages.text("ui.employeeinfo.birth.date.required");
        }
        if (!validator.validateDateOfBirth(dpDateOfBirth.getValue())) {
            dpDateOfBirth.requestFocus();
            return AppMessages.text("ui.employeeinfo.birth.date.invalid.or");
        }

        // 4. Kiểm tra Điện thoại
        String phone = lblPhone.getText().trim();
        if (phone.isEmpty()) {
            focus(lblPhone);
            return AppMessages.text("ui.employeeinfo.phone.required");
        }
        if (!phone.isEmpty() && !validator.validateVietnamesePhoneNumber(phone)) {
            focus(lblPhone);
            return AppMessages.text("ui.employeeinfo.phone.invalid.0912345678");
        }

        // 5. Kiểm tra Email
        String email = lblEmail.getText().trim();
        if (email.isEmpty()) {
            focus(lblEmail);
            return AppMessages.text("ui.employeeinfo.email.required");
        }
        if (!email.isEmpty() && !validator.validateEmail(email)) {
            focus(lblEmail);
            return AppMessages.text("ui.employeeinfo.email.invalid.user");
        }

        return null; // Hợp lệ
    }

    // ==================== 🔐 PASSWORD CHANGE HANDLERS ====================

    private void handleChangePassword() {
        // ===== BƯỚC 1: KIỂM TRA DỮ LIỆU ĐẦU VÀO =====
        if (!validatePasswordInput()) {
            return; // Nếu validation thất bại, dừng lại
        }

        String username = lblUsername.getText();
        String oldPassword = txtOldPassword.getText().trim();
        String newPassword = txtNewPassword.getText().trim();
        TaskUtil.executePublic(
                loadingOverlay,
                // 1. Chỉ truyền logic BUS thuần túy
                () -> accountService.changePasswordBySelf(username, oldPassword, newPassword),

                // 2. Xử lý khi thành công (Chạy trên UI Thread)
                result -> {

                    SessionManagerService.getInstance().forceLogout(result.getMessage());
                });
    }

    /**
     * Validate dữ liệu đầu vào cho form đổi mật khẩu
     * Các điều kiện kiểm tra:
     * - Mật khẩu cũ không được để trống
     * - Mật khẩu mới không được để trống và hợp lệ
     * - Xác nhận mật khẩu không được để trống và khớp với mật khẩu mới
     * - Mật khẩu mới phải khác mật khẩu cũ
     * 
     * @return true nếu hợp lệ, false nếu lỗi
     */
    private boolean validatePasswordInput() {
        boolean isValid = true;
        String oldPassword = txtOldPassword.getText().trim();
        String newPassword = txtNewPassword.getText().trim();
        String confirmPassword = txtConfirmPassword.getText().trim();

        ValidationUtils validator = ValidationUtils.getInstance();

        // 1. Kiểm tra mật khẩu cũ
        if (oldPassword.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-info-controller.current-password.required"), AppMessages.text("dialog.title"));
            clearAndFocus(txtOldPassword);
            isValid = false;
        }

        // 2. Kiểm tra mật khẩu mới (Bắt buộc & Định dạng)
        if (isValid && newPassword.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-info-controller.new-password.required"), AppMessages.text("dialog.title"));
            clearAndFocus(txtNewPassword);
            isValid = false;
        } else if (isValid && !validator.validatePassword(newPassword, 6, 255)) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-info-controller.new-password.invalid"), AppMessages.text("dialog.title"));
            clearAndFocus(txtNewPassword);
            isValid = false;
        }

        // 3. Kiểm tra xác nhận mật khẩu
        if (isValid && confirmPassword.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-info-controller.confirmation.required"), AppMessages.text("dialog.title"));
            clearAndFocus(txtConfirmPassword);
            isValid = false;
        } else if (isValid && !confirmPassword.equals(newPassword)) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-info-controller.confirmation.mismatch"), AppMessages.text("dialog.title"));
            clearAndFocus(txtConfirmPassword);
            isValid = false;
        }

        // 4. Kiểm tra logic nghiệp vụ: Mới phải khác Cũ
        if (isValid && newPassword.equals(oldPassword)) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-info-controller.new-password.must-differ"), AppMessages.text("dialog.title"));
            clearAndFocus(txtNewPassword);
            isValid = false;
        }

        return isValid;
    }

    /**
     * Xóa tất cả dữ liệu trong form đổi mật khẩu
     */
    private void handleClear() {
        txtOldPassword.clear();
        txtNewPassword.clear();
        txtConfirmPassword.clear();
        txtOldPassword.requestFocus();
    }

    // ==================== 🛠️ UTILITY METHODS ====================

    /**
     * Xóa content của TextField và focus vào nó
     */
    private void clearAndFocus(TextField textField) {
        textField.clear();
        textField.requestFocus();
    }

    /**
     * Focus vào một TextField cụ thể
     */
    private void focus(TextField textField) {
        textField.requestFocus();
    }

    // ==================== 📋 HISTORY & PAGINATION ====================

    /**
     * Thiết lập pagination cho lịch sử công tác
     * Load dữ liệu từ BUS và hiển thị trong TableView
     */
    /**
     * Load dữ liệu lịch sử công tác từ BUS với phân trang
     */
    // ==================== 🖼️ AVATAR LOADER ====================
    /**
     * Load và hiển thị ảnh đại diện của nhân viên
     * Tham khảo logic từ ProductModalController
     */
    private void loadEmployeeAvatar(String avatarUrl) {
        File imageFile = null;
        Image image = null;

        if (avatarUrl != null && !avatarUrl.isEmpty()) {
            imageFile = new File(avatarUrl);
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
