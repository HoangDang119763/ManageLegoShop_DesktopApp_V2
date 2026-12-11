package com.legoshop.controller;

import com.legoshop.util.AppMessages;

import com.legoshop.service.RoleService;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.RoleDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.validation.ValidationUtils;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import lombok.Getter;

public class RoleModalController {
    @FXML
    private Label modalName;
    @FXML
    private TextField txtRoleName;
    @FXML
    private TextField txtDescription;
    @FXML
    private Button saveBtn, closeBtn, headerCloseBtn;
    @Getter
    private boolean isSaved;
    private int typeModal; // 0: add, 1: edit
    private RoleDTO role;

    @FXML
    public void initialize() {
        setupListeners();
    }

    private void setupListeners() {
        saveBtn.setOnAction(e -> handleSave());
        closeBtn.setOnAction(e -> handleClose());
        if (headerCloseBtn != null) {
            headerCloseBtn.setOnAction(e -> handleClose());
        }
    }

    public void setTypeModal(int type) {
        if (type != 0 && type != 1) {
            handleClose();
            return;
        }
        typeModal = type;
        if (typeModal == 0) {
            modalName.setText(AppMessages.text("ui.rolemodal.add.role"));
        } else {
            modalName.setText(AppMessages.text("ui.rolemodal.edit.role"));
            if (role != null) {
                bindRoleToForm();
            }
        }
    }

    public void setRole(RoleDTO role) {
        this.role = role;
        if (typeModal == 1) {
            bindRoleToForm();
        }
    }

    private void bindRoleToForm() {
        txtRoleName.setText(role.getName());
        txtDescription.setText(role.getDescription() == null ? "" : role.getDescription());
    }

    private boolean isValidInput() {
        boolean isValid = true;
        String roleName = txtRoleName.getText().trim();
        String description = txtDescription.getText().trim();

        ValidationUtils validator = ValidationUtils.getInstance();

        if (roleName.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("role-modal-controller.name.required"), AppMessages.text("dialog.title"));
            txtRoleName.requestFocus();
            isValid = false;
        } else if (!validator.validateVietnameseText50(roleName)) {
            NotificationUtils.showErrorAlert(
                    AppMessages.text("role-modal-controller.name.invalid"),
                    AppMessages.text("dialog.title"));
            txtRoleName.requestFocus();
            isValid = false;
        }

        if (isValid && !description.isEmpty() && !validator.validateVietnameseText255(description)) {
            NotificationUtils.showErrorAlert(
                    AppMessages.text("role-modal-controller.description.invalid"),
                    AppMessages.text("dialog.title"));
            txtDescription.requestFocus();
            isValid = false;
        }

        return isValid;
    }

    private void handleSave() {
        if (!isValidInput()) {
            return;
        }

        RoleService roleService = RoleService.getInstance();
        BUSResult result;

        if (typeModal == 0) {
            RoleDTO toInsert = new RoleDTO(0, txtRoleName.getText().trim(),
                    txtDescription.getText().trim(), null, null);
            result = roleService.insert(toInsert);
        } else {
            RoleDTO toUpdate = new RoleDTO(role.getId(), txtRoleName.getText().trim(),
                    txtDescription.getText().trim(), role.getCreatedAt(), role.getUpdatedAt());
            result = roleService.update(toUpdate);
        }

        if (result.getCode() == BUSOperationResult.SUCCESS) {
            isSaved = true;
            handleClose();
        } else {
            NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.text("dialog.title"));
        }
    }

    private void handleClose() {
        if (closeBtn.getScene() != null && closeBtn.getScene().getWindow() != null) {
            Stage stage = (Stage) closeBtn.getScene().getWindow();
            stage.close();
        }
    }
}
