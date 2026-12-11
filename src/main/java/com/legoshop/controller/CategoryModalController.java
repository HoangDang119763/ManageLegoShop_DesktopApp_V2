package com.legoshop.controller;

import com.legoshop.service.CategoryService;
import com.legoshop.service.StatusService;
import com.legoshop.dto.CategoryDTO;
import com.legoshop.dto.StatusDTO;
import com.legoshop.enums.PermissionKey;
import com.legoshop.enums.StatusType;
import com.legoshop.controller.ModalController;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.component.ModalHeader;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.validation.ValidationUtils;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import lombok.Getter;

import java.util.ArrayList;

public class CategoryModalController implements ModalController {

    // FXML Controls
    @FXML
    private ModalHeader modalHeader;
    public Label modalName;
    @FXML
    public TextField txtCategoryId;
    @FXML
    public TextField txtCategoryName;
    @FXML
    public VBox containerMetadata; // Nên bọc trong HBox để dễ ẩn/hiện
    @FXML
    public HBox containerUpdatedAt;
    @FXML
    public TextField txtCreatedAt;
    @FXML
    public TextField txtUpdatedAt;
    public Button closeBtn;
    @FXML
    public Button saveBtn;
    @FXML
    public ComboBox<StatusDTO> cbSelectStatus;
    @FXML
    public StackPane loadingOverlay;

    // State variables
    @Getter
    private boolean isSaved;
    @Getter
    private String resultMessage; // Lưu message để trả về stage cha
    private int typeModal; // 0: Add, 1: Edit
    private CategoryDTO category;
    private CategoryService categoryBus;
    private StatusService statusBus;
    private ValidationUtils validator;

    @FXML
    public void initialize() {
        modalName = modalHeader.getTitleLabel();
        closeBtn = modalHeader.getCloseButton();
        categoryBus = CategoryService.getInstance();
        statusBus = StatusService.getInstance();
        validator = ValidationUtils.getInstance();

        loadComboBox();
        setupListeners();
    }

    private void setupListeners() {
        saveBtn.setOnAction(e -> handleSave());
        closeBtn.setOnAction(e -> handleClose());
    }

    private void loadComboBox() {
        ArrayList<StatusDTO> statusOptions = statusBus.getAllByType(StatusType.CATEGORY);
        cbSelectStatus.setItems(FXCollections.observableArrayList(statusOptions));
        cbSelectStatus.getSelectionModel().selectFirst();
    }

    public void setTypeModal(int type) {
        if (type != 0 && type != 1) {
            handleClose();
            return;
        }
        typeModal = type;

        if (typeModal == 0) {
            modalName.setText(AppMessages.text("ui.categorymodal.add.category.new"));
            txtCategoryId.setText(String.valueOf(categoryBus.nextId()));
            UiUtils.gI().setVisibleItem(containerMetadata);
        } else {
            if (category == null)
                handleClose();
            modalName.setText(AppMessages.text("ui.category.edit.category"));
        }
    }

    public void setCategory(int categoryId) {
        // Fetch full CategoryDTO from BUS bằng ID
        if (categoryId <= 0) {
            handleClose();
            return;
        }

        this.category = categoryBus.getById(categoryId);

        if (this.category == null) {
            NotificationUtils.showErrorAlert(AppMessages.NOT_FOUND, AppMessages.DIALOG_TITLE);
            handleClose();
            return;
        }

        // Fill form fields
        txtCategoryId.setText(String.valueOf(category.getId()));
        txtCategoryName.setText(category.getName());

        // Chọn Status tương ứng
        StatusDTO statusToSelect = statusBus.getById(category.getStatusId());
        if (statusToSelect != null) {
            cbSelectStatus.getItems().stream()
                    .filter(item -> item.getId() == statusToSelect.getId())
                    .findFirst()
                    .ifPresent(item -> cbSelectStatus.getSelectionModel().select(item));
        }

        // Hiển thị thời gian (đã format)
        txtCreatedAt.setText(validator.formatDateTimeWithHour(category.getCreatedAt()));
        txtUpdatedAt.setText(validator.formatDateTimeWithHour(category.getUpdatedAt()));
    }

    private boolean isValidInput() {
        String name = txtCategoryName.getText().trim();

        // 1. Kiểm tra trống
        if (name.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("category-modal-controller.name.required"), AppMessages.DIALOG_TITLE);
            clearAndFocus(txtCategoryName);
            return false;
        }

        // 2. Kiểm tra độ dài và định dạng (Sử dụng trực tiếp chuỗi mô tả lỗi)
        if (!validator.validateVietnameseText100(name)) {
            NotificationUtils.showErrorAlert(
                    AppMessages.text("category-modal-controller.name.invalid"),
                    AppMessages.DIALOG_TITLE);
            clearAndFocus(txtCategoryName);
            return false;
        }
        return true;
    }

    private void handleSave() {
        if (typeModal == 0) {
            insertCategory();
        } else {
            updateCategory();
        }
    }

    private void insertCategory() {
        if (!isValidInput())
            return;

        // Chuẩn hóa dữ liệu UI
        String name = txtCategoryName.getText().trim();
        int statusId = cbSelectStatus.getValue().getId();

        CategoryDTO temp = new CategoryDTO(-1, name, statusId);

        TaskUtil.executeSecure(loadingOverlay, PermissionKey.CATEGORY_INSERT,
                () -> categoryBus.insert(temp),
                result -> {
                    if (result.isSuccess()) {
                        isSaved = true;
                        resultMessage = result.getMessage();
                        handleClose();
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    private void updateCategory() {
        if (!isValidInput())
            return;

        String name = txtCategoryName.getText().trim();
        int statusId = cbSelectStatus.getValue().getId();

        // Giữ nguyên ID cũ để Update
        CategoryDTO temp = new CategoryDTO(category.getId(), name, statusId);

        TaskUtil.executeSecure(loadingOverlay, PermissionKey.CATEGORY_UPDATE,
                () -> categoryBus.update(temp),
                result -> {
                    if (result.isSuccess()) {
                        isSaved = true;
                        resultMessage = result.getMessage();
                        handleClose();
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    private void handleClose() {
        if (closeBtn.getScene() != null && closeBtn.getScene().getWindow() != null) {
            ((Stage) closeBtn.getScene().getWindow()).close();
        }
    }

    private void clearAndFocus(TextField field) {
        field.requestFocus();
        field.selectAll();
    }
}
