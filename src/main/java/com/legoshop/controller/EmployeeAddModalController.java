package com.legoshop.controller;

import com.legoshop.service.DepartmentService;
import com.legoshop.service.EmployeeService;
import com.legoshop.service.PositionService;
import com.legoshop.service.RoleService;
import com.legoshop.service.StatusService;
import com.legoshop.dto.AccountDTO;
import com.legoshop.dto.DepartmentDTO;
import com.legoshop.dto.EmployeeDTO;
import com.legoshop.dto.PositionDTO;
import com.legoshop.dto.RoleDTO;
import com.legoshop.dto.StatusDTO;
import com.legoshop.enums.Gender;
import com.legoshop.enums.PermissionKey;
import com.legoshop.enums.Status;
import com.legoshop.enums.StatusType;
import com.legoshop.controller.ModalController;
import com.legoshop.security.SessionManagerService;
import com.legoshop.service.ImageService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.ui.component.SearchableDropdown;
import com.legoshop.validation.ValidationUtils;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import lombok.Getter;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.time.LocalDate;
import java.util.ArrayList;

/**
 * Controller cho modal thêm nhân viên mới
 * Form đơn giản chứa tất cả thông tin cần thiết
 */
public class EmployeeAddModalController implements ModalController {
    // ==================== TOP SECTION ====================
    @FXML
    private Label modalName;
    @FXML
    private Button closeBtn;

    // ==================== BASIC INFO ====================
    @FXML
    private TextField txtEmployeeId;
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

    // ==================== POSITION & SALARY ====================
    @FXML
    private ComboBox<DepartmentDTO> cbDepartment;
    @FXML
    private ComboBox<PositionDTO> cbPosition;
    @FXML
    private ComboBox<StatusDTO> cbStatus;
    @FXML
    private TextField txtBaseSalary;

    // ==================== INSURANCE & BENEFITS ====================

    // ==================== AVATAR & IMAGE ====================
    @FXML
    private ImageView imgAvatar; // Ảnh đại diện nhân viên
    @FXML
    private Button choseImg; // Nút chọn ảnh
    @FXML
    private Button resetImgBtn; // Nút reset ảnh
    @FXML
    private HBox functionImg; // Container chứa các button ảnh
    private String avatarUrl = null; // Đường dẫn ảnh tạm thời

    // ==================== ACCOUNT INFO ====================
    @FXML
    private TextField txtUsername;
    @FXML
    private ComboBox<StatusDTO> cbAccountStatus;
    @FXML
    private ComboBox<RoleDTO> cbRole;

    // ==================== BUTTONS & OVERLAY ====================
    @FXML
    private Button btnSaveAll;
    @FXML
    private StackPane loadingOverlay;

    @Getter
    private boolean isSaved;
    @Getter
    private String resultMessage = "";

    private final ValidationUtils validator = ValidationUtils.getInstance();

    @FXML
    public void initialize() {
        // Set avatar ImageView properties
        imgAvatar.setPreserveRatio(false);

        setupListeners();
        loadComboBoxData();
        generateEmployeeId();
        setupInitialValues();
    }

    private void setupListeners() {
        closeBtn.setOnAction(e -> handleClose());
        btnSaveAll.setOnAction(e -> handleSaveAll());

        // Auto-fill salary info khi chọn vị trí
        cbDepartment.setOnAction(e -> updateSalaryInfo());
        cbPosition.setOnAction(e -> updateSalaryInfo());

        // Cảnh báo khi chọn phòng ban bị vô hiệu hóa
        attachDepartmentWarning();

        // Avatar button listeners
        choseImg.setOnAction(e -> handleChooseAvatar());
        resetImgBtn.setOnAction(e -> handleResetAvatar());
    }

    private void loadComboBoxData() {
        // Load Gender
        for (Gender gender : Gender.values()) {
            cbGender.getItems().add(gender.getDisplayName());
        }
        cbGender.getSelectionModel().selectFirst();

        // Load Departments - với format inactive items
        setupComboBoxData();

        // Load Positions
        ArrayList<PositionDTO> positions = PositionService.getInstance().getAll();
        cbPosition.setItems(FXCollections.observableArrayList(positions));
        cbPosition.setConverter(new javafx.util.StringConverter<PositionDTO>() {
            @Override
            public String toString(PositionDTO pos) {
                return pos == null ? "" : pos.getName();
            }

            @Override
            public PositionDTO fromString(String string) {
                return null;
            }
        });
        if (!positions.isEmpty()) {
            cbPosition.getSelectionModel().selectFirst();
        }
        SearchableDropdown.attach(cbPosition, PositionDTO::getName);

        // Load Roles for Account
        ArrayList<RoleDTO> roles = RoleService.getInstance().getAll();
        if (SessionManagerService.getInstance().employeeRoleId() != 1)
            roles.removeIf(role -> role.getId() == 1); // Nếu không phải admin thì không cho chọn role admin
        cbRole.setItems(FXCollections.observableArrayList(roles));
        cbRole.getSelectionModel().selectFirst();
        SearchableDropdown.attach(cbRole, RoleDTO::getName);

        // Load Status
        ArrayList<StatusDTO> statuses = StatusService.getInstance().getAllByType(StatusType.EMPLOYEE);
        cbStatus.setItems(FXCollections.observableArrayList(statuses));

        cbStatus.getSelectionModel().selectFirst();

        // Load Account Status
        ArrayList<StatusDTO> accountStatuses = StatusService.getInstance().getAllByType(StatusType.ACCOUNT);
        cbAccountStatus.setItems(FXCollections.observableArrayList(accountStatuses));
        cbAccountStatus.getSelectionModel().selectFirst();
    }

    /**
     * Load department data và format inactive items
     * Áp dụng pattern từ ProductModalController
     */
    private void setupComboBoxData() {
        ArrayList<DepartmentDTO> departments = DepartmentService.getInstance().getAll();
        cbDepartment.setItems(FXCollections.observableArrayList(departments));

        // Format display: ghi lên tên phòng ban với style inactive item (xám, in
        // nghiêng)
        int inactiveDeptId = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.DEPARTMENT, Status.Department.INACTIVE).getId();
        UiUtils.gI().formatInactiveComboBox(
                cbDepartment,
                DepartmentDTO::getName,
                DepartmentDTO::getStatusId,
                inactiveDeptId);

        if (!departments.isEmpty()) {
            cbDepartment.getSelectionModel().selectFirst();
        }
        SearchableDropdown.attach(cbDepartment, DepartmentDTO::getName);
    }

    /**
     * Cảnh báo thông minh khi chọn phòng ban bị vô hiệu hóa
     * (Tương tự attachCategoryWarning trong ProductModalController)
     */
    private void attachDepartmentWarning() {
        int inactiveDeptId = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.DEPARTMENT, Status.Department.INACTIVE).getId();
        UiUtils.gI().addSmartInactiveWarningListener(
                cbDepartment,
                DepartmentDTO::getId,
                DepartmentDTO::getStatusId,
                inactiveDeptId,
                -1,
                AppMessages.DEPARTMENT_DELETED_WARNING);
    }

    private void setupInitialValues() {
        // Default values
        dpDateOfBirth.setValue(LocalDate.now().minusYears(25));
        updateSalaryInfo();
    }

    private void generateEmployeeId() {
        // Lấy ID tiếp theo từ BUS
        int nextId = EmployeeService.getInstance().nextId();
        txtEmployeeId.setText(String.valueOf(nextId));
    }

    private void updateSalaryInfo() {
        PositionDTO position = cbPosition.getValue();

        if (position != null) {
            txtBaseSalary.setText(validator.formatCurrency(position.getWage()));
        } else {
            txtBaseSalary.setText("");
        }
    }

    private void handleSaveAll() {
        if (!isValidInput()) {
            return;
        }

        String firstName = txtFirstName.getText().trim();
        String lastName = txtLastName.getText().trim();
        String phone = txtPhone.getText().trim();
        String email = txtEmail.getText().trim();
        LocalDate dob = dpDateOfBirth.getValue();
        String gender = cbGender.getValue() != null ? cbGender.getValue().toString() : null;

        Integer deptId = cbDepartment.getValue() != null ? cbDepartment.getValue().getId() : null;
        Integer positionId = cbPosition.getValue() != null ? cbPosition.getValue().getId() : null;
        int statusId = cbStatus.getValue().getId();

        // Xử lý Avatar (tùy chọn - không bắt buộc)
        String finalAvatarUrl = null;
        if (avatarUrl != null && !avatarUrl.trim().isEmpty()) {
            try {
                finalAvatarUrl = ImageService.gI().saveEmployeeAvatar(txtEmployeeId.getText().trim(), avatarUrl);
            } catch (IOException ex) {
                NotificationUtils.showErrorAlert(AppMessages.text("employee-modal-controller.loi-luu-anh") + ex.getMessage(), AppMessages.DIALOG_TITLE);
                return;
            }
        }

        // Khởi tạo EmployeeDTO với constructor đầy đủ
        EmployeeDTO tempEmployee = new EmployeeDTO(
                0, // id
                firstName,
                lastName,
                phone,
                email,
                dob,
                deptId,
                statusId,
                gender,
                null, // account_id
                finalAvatarUrl,
                positionId,
                null, // legacy insurance fields
                null,
                null,
                false,
                false,
                false,
                0,
                null, // created_at
                null // updated_at
        );

        AccountDTO tempAccount = new AccountDTO(-1, txtUsername.getText().trim(), "",
                cbAccountStatus.getValue().getId(), cbRole.getValue().getId());

        // Hiển thị loading
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.EMPLOYEE_INSERT,
                () -> EmployeeService.getInstance().insertEmployeeFull(tempEmployee, tempAccount), result -> {
                    if (result.isSuccess()) {
                        this.isSaved = true;
                        this.resultMessage = result.getMessage();
                        handleClose();
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    private boolean isValidInput() {
        ValidationUtils validator = ValidationUtils.getInstance();

        // 1. Kiểm tra Họ đệm (Bắt buộc)
        String firstName = txtFirstName.getText().trim();
        if (firstName.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-add-modal-controller.ho-dem-khong-duoc-de-trong"), AppMessages.text("dialog.title"));
            clearAndFocus(txtFirstName);
            return false;
        }
        if (!validator.validateVietnameseText100(firstName)) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-add-modal-controller.ho-dem-khong-hop-le-toi-da-100"), AppMessages.text("dialog.title"));
            clearAndFocus(txtFirstName);
            return false;
        }

        // 2. Kiểm tra Tên (Bắt buộc)
        String lastName = txtLastName.getText().trim();
        if (lastName.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-add-modal-controller.ten-khong-duoc-de-trong"), AppMessages.text("dialog.title"));
            clearAndFocus(txtLastName);
            return false;
        }
        if (!validator.validateVietnameseText100(lastName)) {
            NotificationUtils.showErrorAlert(AppMessages.text("customer-modal-controller.ten-khong-hop-le-toi-da-100-ky"), AppMessages.text("dialog.title"));
            clearAndFocus(txtLastName);
            return false;
        }

        // 3. Kiểm tra Số điện thoại (Bắt buộc theo UI của bạn có dấu *)
        String phone = txtPhone.getText().trim();
        if (phone.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("customer-modal-controller.so-dien-thoai-khong-duoc-de-trong"), AppMessages.text("dialog.title"));
            clearAndFocus(txtPhone);
            return false;
        }
        if (!validator.validateVietnamesePhoneNumber(phone)) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-add-modal-controller.so-dien-thoai-khong-hop-le-10-11"), AppMessages.text("dialog.title"));
            clearAndFocus(txtPhone);
            return false;
        }

        // 4. Kiểm tra Email (BẮT BUỘC ĐIỀN)
        String email = txtEmail.getText().trim();
        if (email.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-add-modal-controller.email-khong-duoc-de-trong"), AppMessages.text("dialog.title"));
            clearAndFocus(txtEmail);
            return false;
        }
        if (!validator.validateEmail(email)) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-add-modal-controller.dinh-dang-email-khong-hop-le"), AppMessages.text("dialog.title"));
            clearAndFocus(txtEmail);
            return false;
        }

        // 5. Kiểm tra Ngày sinh (BẮT BUỘC CHỌN)
        LocalDate dob = dpDateOfBirth.getValue();
        if (dob == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-add-modal-controller.vui-long-chon-ngay-sinh"), AppMessages.text("dialog.title"));
            dpDateOfBirth.requestFocus();
            return false;
        }
        // Validate logic nghiệp vụ (Ví dụ: phải đủ 18 tuổi hoặc chỉ cần trước ngày hiện
        // tại)
        if (!validator.validateDateOfBirth(dob)) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-add-modal-controller.ngay-sinh-khong-hop-le-phai-du-18"),
                    AppMessages.text("dialog.title"));
            return false;
        }

        // 8. Kiểm tra Username (Bắt buộc)
        String username = txtUsername.getText().trim();
        if (username.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-add-modal-controller.ten-dang-nhap-khong-duoc-de-trong"), AppMessages.text("dialog.title"));
            clearAndFocus(txtUsername);
            return false;
        } else if (!validator.validateUsername(username, 4, 50)) {
            NotificationUtils.showErrorAlert(AppMessages.text("employee-add-modal-controller.ten-dang-nhap-khong-hop-le-4-50"),
                    AppMessages.text("dialog.title"));
            clearAndFocus(txtUsername);
            return false;
        }

        return true;
    }

    private void clearAndFocus(TextField textField) {
        textField.requestFocus();
        textField.selectAll();
    }

    @Override
    public void setTypeModal(int type) {
        // Không dùng trong Add Modal
    }

    private void handleClose() {
        if (closeBtn.getScene() != null && closeBtn.getScene().getWindow() != null) {
            Stage stage = (Stage) closeBtn.getScene().getWindow();
            stage.close();
        }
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
        if (!UiUtils.gI().showConfirmAlert(AppMessages.text("employee-add-modal-controller.ban-co-chac-muon-reset-anh-dai-dien"), AppMessages.DIALOG_TITLE_CONFIRM)) {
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
            avatarUrl = null;
            NotificationUtils.showInfoAlert(AppMessages.text("employee-add-modal-controller.anh-dai-dien-da-duoc-reset"), AppMessages.DIALOG_TITLE);
        }
    }

}
