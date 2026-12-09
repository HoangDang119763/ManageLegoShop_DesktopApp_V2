package com.legoshop.controller;

import com.legoshop.dto.BUSResult;
import com.legoshop.dto.ModuleDTO;
import com.legoshop.dto.PermissionDTO;
import com.legoshop.dto.RoleDTO;
import com.legoshop.dto.RolePermissionDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.service.ModuleService;
import com.legoshop.service.PermissionService;
import com.legoshop.service.RolePermissionService;
import com.legoshop.ui.UiUtils;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.util.AppMessages;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import lombok.Getter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AuthorizeModalController {
    @Getter
    private boolean isSaved;
    @FXML
    private VBox permissionTableBody;
    @FXML
    private Button saveBtn, closeBtn, headerCloseBtn;
    @FXML
    private Label roleName;

    private RoleDTO role;
    private ArrayList<RolePermissionDTO> allRolePermissionByRoleId;
    private final List<CheckBox> allPermissionCheckBoxes = new ArrayList<>();

    @FXML
    public void initialize() {
        loadRoleData();
        setupListeners();
    }

    private void loadRoleData() {
        if (role != null) {
            roleName.setText(role.getName());
        } else {
            handleClose();
        }
    }

    private void setupListeners() {
        saveBtn.setOnAction(e -> handleSave());
        closeBtn.setOnAction(e -> handleClose());
        if (headerCloseBtn != null) {
            headerCloseBtn.setOnAction(e -> handleClose());
        }
    }

    public void setRole(RoleDTO role) {
        this.role = role;
        loadRolePermissions();
        buildPermissionTable();
    }

    private void loadRolePermissions() {
        if (role == null) {
            return;
        }
        roleName.setText(role.getName());
        RolePermissionService rolePermissionBus = RolePermissionService.getInstance();
        allRolePermissionByRoleId = rolePermissionBus.getAllByRoleId(role.getId());
    }

    private void buildPermissionTable() {
        ModuleService moduleBus = ModuleService.getInstance();
        PermissionService permissionBus = PermissionService.getInstance();

        ArrayList<ModuleDTO> arrModule = moduleBus.getAll();
        ArrayList<PermissionDTO> arrPermission = permissionBus.getAll();

        permissionTableBody.getChildren().clear();
        allPermissionCheckBoxes.clear();

        Set<Integer> activePermissionIds = new HashSet<>();
        if (allRolePermissionByRoleId != null) {
            for (RolePermissionDTO rp : allRolePermissionByRoleId) {
                activePermissionIds.add(rp.getPermissionId());
            }
        }

        int rowIndex = 0;
        for (ModuleDTO module : arrModule) {
            List<PermissionDTO> modulePermissions = new ArrayList<>();
            for (PermissionDTO permission : arrPermission) {
                if (permission.getModule_id() == module.getId()) {
                    modulePermissions.add(permission);
                }
            }
            if (modulePermissions.isEmpty()) {
                continue;
            }

            HBox row = new HBox(16);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("perm-row");
            if (rowIndex % 2 == 1) {
                row.getStyleClass().add("perm-row-alt");
            }
            rowIndex++;

            // Column 1: Module toggle checkbox
            CheckBox checkModuleBox = new CheckBox(module.getName());
            checkModuleBox.getStyleClass().add("perm-module-check");
            checkModuleBox.setMinWidth(260);
            checkModuleBox.setPrefWidth(260);
            checkModuleBox.setWrapText(true);

            // Column 2: Permission checkboxes in a wrapping FlowPane (no text truncation)
            FlowPane permissionsPane = new FlowPane(16, 8);
            permissionsPane.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(permissionsPane, Priority.ALWAYS);

            // Column 3: Selected count pill badge
            Label countBadge = new Label();
            countBadge.getStyleClass().add("badge");
            countBadge.setMinWidth(60);
            countBadge.setAlignment(Pos.CENTER);

            final List<CheckBox> permissionCheckBoxes = new ArrayList<>();
            CheckBox tempViewCheckBox = null;
            final boolean requireViewBeforeOthers = shouldRequireViewBeforeOthers(module.getName());

            // Put primary View permission first so the dependency is visually intuitive
            modulePermissions.sort((a, b) -> {
                boolean aView = isPrimaryViewPermission(module.getName(), a.getName());
                boolean bView = isPrimaryViewPermission(module.getName(), b.getName());
                return Boolean.compare(bView, aView);
            });

            for (PermissionDTO permission : modulePermissions) {
                String permName = permission.getName() != null ? permission.getName().trim() : "";
                CheckBox checkBox = new CheckBox(permName);
                checkBox.setUserData(permission.getId());
                checkBox.getStyleClass().add("perm-item-check");

                boolean isPrimaryView = isPrimaryViewPermission(module.getName(), permName);
                if (isPrimaryView) {
                    checkBox.getStyleClass().add("perm-item-view");
                    tempViewCheckBox = checkBox;
                }

                Tooltip tooltip = new Tooltip(permName);
                checkBox.setTooltip(tooltip);

                if (activePermissionIds.contains(permission.getId())) {
                    checkBox.setSelected(true);
                }

                permissionCheckBoxes.add(checkBox);
                allPermissionCheckBoxes.add(checkBox);
                permissionsPane.getChildren().add(checkBox);
            }

            final CheckBox viewPermissionCheckBox = tempViewCheckBox;

            Runnable syncRowState = () -> {
                int selectedCount = 0;
                for (CheckBox cb : permissionCheckBoxes) {
                    if (cb.isSelected()) {
                        selectedCount++;
                    }
                }
                int total = permissionCheckBoxes.size();
                checkModuleBox.setSelected(selectedCount == total);
                checkModuleBox.setIndeterminate(selectedCount > 0 && selectedCount < total);

                countBadge.setText(selectedCount + " / " + total);
                countBadge.getStyleClass().removeAll("badge-success", "badge-warning", "badge-neutral");
                if (selectedCount == total) {
                    countBadge.getStyleClass().add("badge-success");
                } else if (selectedCount > 0) {
                    countBadge.getStyleClass().add("badge-warning");
                } else {
                    countBadge.getStyleClass().add("badge-neutral");
                }
            };

            // Enforce "must enable View before other permissions" rule
            if (requireViewBeforeOthers && viewPermissionCheckBox != null) {
                for (CheckBox cb : permissionCheckBoxes) {
                    if (cb != viewPermissionCheckBox && !viewPermissionCheckBox.isSelected()) {
                        cb.setSelected(false);
                        cb.setDisable(true);
                    }
                }

                viewPermissionCheckBox.selectedProperty().addListener((obs, wasSelected, isNowSelected) -> {
                    for (CheckBox cb : permissionCheckBoxes) {
                        if (cb == viewPermissionCheckBox) {
                            continue;
                        }
                        if (!isNowSelected) {
                            cb.setSelected(false);
                            cb.setDisable(true);
                        } else {
                            cb.setDisable(false);
                        }
                    }
                    syncRowState.run();
                });
            }

            for (CheckBox cb : permissionCheckBoxes) {
                cb.setOnAction(e -> {
                    if (requireViewBeforeOthers && viewPermissionCheckBox != null
                            && cb != viewPermissionCheckBox && !viewPermissionCheckBox.isSelected()) {
                        NotificationUtils.showErrorAlert(
                                AppMessages.text("authorize-modal-controller.vui-long-bat-quyen-xem-truoc-khi-chon"),
                                AppMessages.text("dialog.title"));
                        cb.setSelected(false);
                        return;
                    }
                    syncRowState.run();
                });
            }

            checkModuleBox.setOnAction(e -> {
                boolean selectAll = checkModuleBox.isSelected();
                if (requireViewBeforeOthers && viewPermissionCheckBox != null && selectAll
                        && !viewPermissionCheckBox.isSelected()) {
                    viewPermissionCheckBox.setSelected(true);
                }
                for (CheckBox cb : permissionCheckBoxes) {
                    cb.setSelected(selectAll);
                }
                syncRowState.run();
            });

            syncRowState.run();

            row.getChildren().addAll(checkModuleBox, permissionsPane, countBadge);
            permissionTableBody.getChildren().add(row);
        }
    }

    private boolean shouldRequireViewBeforeOthers(String moduleName) {
        if (moduleName == null) {
            return true;
        }
        String trimmed = moduleName.trim();
        return !trimmed.equalsIgnoreCase("Quản lý nhân sự & Tài khoản");
    }

    private boolean isPrimaryViewPermission(String moduleName, String permissionName) {
        if (permissionName == null) {
            return false;
        }
        String pn = permissionName.trim();
        if (moduleName != null && moduleName.trim().equalsIgnoreCase("Quản lý chức vụ")) {
            return pn.equalsIgnoreCase("Xem danh sách chức vụ");
        }
        return pn.startsWith("Xem");
    }

    private void handleSave() {
        if (!UiUtils.gI().showConfirmAlert(
                AppMessages.text("authorize-modal-controller.ban-chac-chan-luu-phan-quyen-nay"),
                AppMessages.text("dialog.title.confirm"))) {
            return;
        }

        if (role == null) {
            NotificationUtils.showErrorAlert(
                    AppMessages.text("authorize-modal-controller.chuc-vu-khong-hop-le"),
                    AppMessages.text("dialog.title"));
            return;
        }

        Set<Integer> selectedPermissionIds = new HashSet<>();
        for (CheckBox cb : allPermissionCheckBoxes) {
            if (cb.isSelected() && cb.getUserData() instanceof Integer permId) {
                selectedPermissionIds.add(permId);
            }
        }

        RolePermissionService rpBus = RolePermissionService.getInstance();
        BUSResult result = rpBus.updateRolePermissions(role.getId(), selectedPermissionIds);

        if (result.getCode() == BUSOperationResult.SUCCESS) {
            isSaved = true;
            handleClose();
        } else {
            NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.text("dialog.title"));
        }
    }

    private void handleClose() {
        if (closeBtn != null && closeBtn.getScene() != null && closeBtn.getScene().getWindow() != null) {
            Stage stage = (Stage) closeBtn.getScene().getWindow();
            stage.close();
        }
    }
}
