package com.legoshop.controller;

import com.legoshop.service.EmployeeService;
import com.legoshop.service.RoleService;
import com.legoshop.service.RolePermissionService;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.RoleDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.enums.PermissionKey;
import com.legoshop.controller.ScreenController;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.component.RowActionCell;
import com.legoshop.ui.component.SearchField;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class RoleController implements ScreenController {
    @FXML
    private AnchorPane mainContent;
    @FXML
    private TableView<RoleDTO> tblRole;
    @FXML
    private TableColumn<RoleDTO, String> tlb_col_id;
    @FXML
    private TableColumn<RoleDTO, String> tlb_col_name;
    @FXML
    private TableColumn<RoleDTO, String> tlb_col_description;
    @FXML
    private TableColumn<RoleDTO, String> tlb_col_salaryCoefficient;
    @FXML
    private TableColumn<RoleDTO, Void> tlb_col_actions;
    @FXML
    private SearchField searchField;
    @FXML
    private Button addBtn, refreshBtn;
    private TextField txtSearch;
    @FXML
    private ComboBox<String> cbSearchBy;
    @FXML
    private ComboBox<String> cbPermissionFilter;
    @FXML
    private ComboBox<String> cbSortFilter;
    @FXML
    private PaginationController paginationController;

    private static final int PAGE_SIZE = 14;
    private List<RoleDTO> filteredRoles = new ArrayList<>();
    private String searchBy = "Tất cả (Mã, Tên & Mô tả)";
    private boolean isResetting = false;
    private String keyword = "";
    private RoleDTO selectedRole;
    private boolean canView = true;
    private boolean canEditRole;
    private boolean canDeleteRole;
    private boolean canAuthorizeRole;

    @FXML
    public void initialize() {
        txtSearch = searchField.getTextField();
        tblRole.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Platform.runLater(() -> tblRole.getSelectionModel().clearSelection());

        hideButtonWithoutPermission();
        if (!canView)
            return;

        loadComboBox();
        setupPagination();
        setupListeners();

        loadTable();
        applyFilters();
    }

    @Override
    public void loadTable() {
        tlb_col_id.setCellValueFactory(cellData -> new SimpleStringProperty(
                String.valueOf(cellData.getValue().getId())));
        tlb_col_name.setCellValueFactory(cellData -> new SimpleStringProperty(
                cellData.getValue().getName()));
        tlb_col_description.setCellValueFactory(cellData -> new SimpleStringProperty(
                cellData.getValue().getDescription() == null ? "" : cellData.getValue().getDescription()));

        // Cột "Số quyền": đếm số quyền được gán cho từng chức vụ
        tlb_col_salaryCoefficient.setCellValueFactory(cellData -> {
            int roleId = cellData.getValue().getId();
            int count = RolePermissionService.getInstance().countByRoleId(roleId);
            return new SimpleStringProperty(String.valueOf(count));
        });

        int currentRoleId = SessionManagerService.getInstance().employeeRoleId();
        RowActionCell.Builder<RoleDTO> actions = RowActionCell.<RoleDTO>builder()
                .onCustom(canAuthorizeRole, "SLIDERS", AppMessages.text("ui.role.permissions"), "row-action-view",
                        row -> row.getId() != currentRoleId,
                        this::handleAuthorize)
                .onEdit(canEditRole, this::handleEdit)
                .onDelete(canDeleteRole,
                        row -> row.getId() > 1 && row.getId() != currentRoleId,
                        this::handleDelete);
        tlb_col_actions.setCellFactory(actions.build());
        tlb_col_actions.setVisible(actions.hasActions());
    }

    private void loadComboBox() {
        cbSearchBy.getItems().addAll("Tất cả (Mã, Tên & Mô tả)", AppMessages.text("ui.role.code.role"), AppMessages.text("ui.role.name.role"));
        cbSearchBy.getSelectionModel().selectFirst();

        if (cbPermissionFilter != null) {
            cbPermissionFilter.getItems().setAll("Tất cả", "Đã gán quyền (> 0)", "Chưa gán quyền (= 0)");
            cbPermissionFilter.getSelectionModel().selectFirst();
        }
        if (cbSortFilter != null) {
            cbSortFilter.getItems().setAll("Mặc định (Mã vai trò)", "Số quyền giảm dần", "Số quyền tăng dần", "Tên A → Z");
            cbSortFilter.getSelectionModel().selectFirst();
        }
    }

    @Override
    public void setupListeners() {
        cbSearchBy.setOnAction(event -> {
            if (!isResetting) handleSearchByChange();
        });
        if (cbPermissionFilter != null) {
            cbPermissionFilter.setOnAction(event -> {
                if (!isResetting) applyFilters();
            });
        }
        if (cbSortFilter != null) {
            cbSortFilter.setOnAction(event -> {
                if (!isResetting) applyFilters();
            });
        }
        txtSearch.textProperty().addListener((observable, oldValue, newValue) -> {
            if (!isResetting) handleKeywordChange();
        });

        refreshBtn.setOnAction(event -> {
            resetFilters();
            NotificationUtils.showInfoAlert(AppMessages.text("general.refresh.success"), AppMessages.text("dialog.title"));
        });

        addBtn.setOnAction(e -> handleAdd());

        tblRole.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            selectedRole = newSel;
        });
    }

    private void handleSearchByChange() {
        searchBy = cbSearchBy.getValue();
        applyFilters();
    }

    private void handleKeywordChange() {
        keyword = txtSearch.getText().trim();
        applyFilters();
    }

    @Override
    public void applyFilters() {
        TaskUtil.executeSecure(null, PermissionKey.ROLE_LIST_VIEW,
                () -> new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS,
                        RoleService.getInstance().getAllForUI()),
                result -> applyRoleFilters(result.getData()));
    }

    private void setupPagination() {
        if (paginationController != null) {
            paginationController.init(0, PAGE_SIZE, this::renderPage);
        }
    }

    private void renderPage(int pageIndex) {
        int pageSize = paginationController != null ? paginationController.getPageSize() : PAGE_SIZE;
        int totalItems = filteredRoles.size();
        int totalPages = (int) Math.ceil((double) totalItems / pageSize);
        if (paginationController != null) {
            paginationController.setPageCount(totalPages > 0 ? totalPages : 1);
        }
        int safePage = paginationController != null ? paginationController.getCurrentPage() : 0;
        int fromIndex = Math.min(safePage * pageSize, totalItems);
        int toIndex = Math.min(fromIndex + pageSize, totalItems);

        tblRole.setItems(FXCollections.observableArrayList(filteredRoles.subList(fromIndex, toIndex)));
        tblRole.getSelectionModel().clearSelection();
        selectedRole = null;
    }

    private void applyRoleFilters(ArrayList<RoleDTO> allRoles) {
        if (allRoles == null) {
            allRoles = new ArrayList<>();
        }

        String kw = keyword.toLowerCase(Locale.ROOT);
        String permMode = (cbPermissionFilter == null || cbPermissionFilter.getValue() == null)
                ? "Tất cả" : cbPermissionFilter.getValue();
        String sortMode = (cbSortFilter == null || cbSortFilter.getValue() == null)
                ? "Mặc định (Mã vai trò)" : cbSortFilter.getValue();

        java.util.Map<Integer, Integer> permCounts = new java.util.HashMap<>();
        for (RoleDTO r : allRoles) {
            permCounts.put(r.getId(), RolePermissionService.getInstance().countByRoleId(r.getId()));
        }

        filteredRoles = allRoles.stream().filter(r -> {
            if (!kw.isEmpty()) {
                boolean match;
                if (AppMessages.text("ui.role.code.role").equals(searchBy)) {
                    match = String.valueOf(r.getId()).contains(kw);
                } else if (AppMessages.text("ui.role.name.role").equals(searchBy)) {
                    String name = r.getName() != null ? r.getName().toLowerCase(Locale.ROOT) : "";
                    match = name.contains(kw);
                } else {
                    String name = r.getName() != null ? r.getName().toLowerCase(Locale.ROOT) : "";
                    String desc = r.getDescription() != null ? r.getDescription().toLowerCase(Locale.ROOT) : "";
                    match = String.valueOf(r.getId()).contains(kw) || name.contains(kw) || desc.contains(kw);
                }
                if (!match) {
                    return false;
                }
            }
            int count = permCounts.getOrDefault(r.getId(), 0);
            if ("Đã gán quyền (> 0)".equals(permMode) && count <= 0) {
                return false;
            }
            if ("Chưa gán quyền (= 0)".equals(permMode) && count != 0) {
                return false;
            }
            return true;
        }).collect(Collectors.toList());

        switch (sortMode) {
            case "Số quyền giảm dần" -> filteredRoles.sort((a, b) -> Integer.compare(
                    permCounts.getOrDefault(b.getId(), 0), permCounts.getOrDefault(a.getId(), 0)));
            case "Số quyền tăng dần" -> filteredRoles.sort((a, b) -> Integer.compare(
                    permCounts.getOrDefault(a.getId(), 0), permCounts.getOrDefault(b.getId(), 0)));
            case "Tên A → Z" -> filteredRoles.sort((a, b) -> {
                String na = a.getName() != null ? a.getName().toLowerCase(Locale.ROOT) : "";
                String nb = b.getName() != null ? b.getName().toLowerCase(Locale.ROOT) : "";
                return na.compareTo(nb);
            });
            default -> filteredRoles.sort(java.util.Comparator.comparingInt(RoleDTO::getId));
        }

        if (paginationController != null && paginationController.getCurrentPage() != 0) {
            paginationController.setCurrentPage(0);
        } else {
            renderPage(0);
        }
    }

    @Override
    public void resetFilters() {
        isResetting = true;
        cbSearchBy.getSelectionModel().selectFirst();
        if (cbPermissionFilter != null) cbPermissionFilter.getSelectionModel().selectFirst();
        if (cbSortFilter != null) cbSortFilter.getSelectionModel().selectFirst();
        txtSearch.clear();
        searchBy = "Tất cả (Mã, Tên & Mô tả)";
        keyword = "";
        applyFilters();
        Platform.runLater(() -> isResetting = false);
    }

    @Override
    public void hideButtonWithoutPermission() {
        SessionManagerService session = SessionManagerService.getInstance();
        canView = session.hasPermission(PermissionKey.ROLE_LIST_VIEW);
        if (!canView) {
            mainContent.setVisible(false);
            mainContent.setManaged(false);
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
            return;
        }

        boolean canAdd = session.hasPermission(PermissionKey.ROLE_INSERT);
        canEditRole = session.hasPermission(PermissionKey.ROLE_UPDATE);
        canDeleteRole = session.hasPermission(PermissionKey.ROLE_DELETE);
        canAuthorizeRole = session.hasPermission(PermissionKey.PERMISSION_UPDATE);

        if (!canAdd) {
            UiUtils.gI().setVisibleItem(addBtn);
        }
    }

    private boolean isNotSelectedRole() {
        if (selectedRole == null) {
            selectedRole = tblRole.getSelectionModel().getSelectedItem();
        }
        return selectedRole == null;
    }

    private void handleAuthorize(RoleDTO role) {
        if (role == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("role-controller.role.selection-required"), AppMessages.text("dialog.title"));
            return;
        }
        selectedRole = role;

        if (role.getId() == SessionManagerService.getInstance().employeeRoleId()) {
            NotificationUtils.showErrorAlert(AppMessages.text("authorize-modal-controller.self-edit.forbidden"), AppMessages.text("dialog.title"));
            return;
        }

        TaskUtil.executeSecure(null, PermissionKey.PERMISSION_UPDATE,
                () -> new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS),
                result -> {
                    AuthorizeModalController modalController = UiUtils.gI().openStageWithController(
                            "/GUI/AuthorizeModal.fxml",
                            controller -> controller.setRole(role),
                            AppMessages.text("ui.role.permissions"));

                    if (modalController != null && modalController.isSaved()) {
                        NotificationUtils.showInfoAlert(AppMessages.text("role-controller.permissions.update.success"), AppMessages.text("dialog.title"));
                        resetFilters();
                    }
                });
    }

    private void handleDelete(RoleDTO role) {
        if (role == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("role-controller.role.selection-required"), AppMessages.text("dialog.title"));
            return;
        }
        selectedRole = role;

        if (role.getId() == SessionManagerService.getInstance().employeeRoleId()) {
            NotificationUtils.showErrorAlert(AppMessages.text("role-controller.self-delete.forbidden"), AppMessages.text("dialog.title"));
            return;
        }

        int employeeCount = EmployeeService.getInstance().countByRoleId(role.getId());
        if (employeeCount > 0) {
            String ask = AppMessages.text("ui.role.available") + employeeCount + AppMessages.text("ui.role.employee.number.role");
            if (!UiUtils.gI().showConfirmAlert(AppMessages.text("role-controller.delete.confirmation") + ask, AppMessages.text("dialog.title.confirm"))) {
                return;
            }
        }

        TaskUtil.executeSecure(null, PermissionKey.ROLE_DELETE,
                () -> RoleService.getInstance().delete(role.getId()),
                result -> {
                    if (result.getCode() == BUSOperationResult.SUCCESS) {
                        NotificationUtils.showInfoAlert(AppMessages.text("role-controller.delete.success"), AppMessages.text("dialog.title"));
                        resetFilters();
                    } else {
                        String message = result.getMessage() != null ? result.getMessage() : AppMessages.text("ui.role.yes.error.delete.position");
                        NotificationUtils.showErrorAlert(message, AppMessages.text("dialog.title"));
                    }
                });
    }

    private void handleAdd() {
        TaskUtil.executeSecure(null, PermissionKey.ROLE_INSERT,
                () -> new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS),
                result -> {
                    RoleModalController modalController = UiUtils.gI().openStageWithController(
                            "/GUI/RoleModal.fxml",
                            controller -> controller.setTypeModal(0),
                            AppMessages.text("ui.role.add.position"));
                    if (modalController != null && modalController.isSaved()) {
                        NotificationUtils.showInfoAlert(AppMessages.text("role-controller.create.success"), AppMessages.text("dialog.title"));
                        resetFilters();
                    }
                });
    }

    private void handleEdit(RoleDTO role) {
        if (role == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("role-controller.role.selection-required"), AppMessages.text("dialog.title"));
            return;
        }
        selectedRole = role;

        TaskUtil.executeSecure(null, PermissionKey.ROLE_UPDATE,
                () -> new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS),
                result -> {
                    RoleModalController modalController = UiUtils.gI().openStageWithController(
                            "/GUI/RoleModal.fxml",
                            controller -> {
                                controller.setRole(role);
                                controller.setTypeModal(1);
                            },
                            AppMessages.text("ui.role.edit.position"));

                    if (modalController != null && modalController.isSaved()) {
                        NotificationUtils.showInfoAlert(AppMessages.text("role-controller.update.success"), AppMessages.text("dialog.title"));
                        applyFilters();
                    }
                });
    }
}

// package GUI;

// import com.legoshop.service.AccountService;
// import com.legoshop.service.EmployeeService;
// import com.legoshop.service.RoleService;
// import com.legoshop.service.RolePermissionService;
// import com.legoshop.dto.RoleDTO;
// import com.legoshop.dto.RolePermissionDTO;
// import com.legoshop.controller.ScreenController;
// import SERVICE.RolePermissionService;
// import com.legoshop.security.SessionManagerService;
// import com.legoshop.ui.notification.NotificationUtils;
// import com.legoshop.ui.UiUtils;
// import com.legoshop.validation.ValidationUtils;
// import javafx.application.Platform;
// import javafx.beans.property.SimpleStringProperty;
// import javafx.collections.FXCollections;
// import javafx.fxml.FXML;
// import javafx.scene.Node;
// import javafx.scene.control.*;
// import javafx.scene.control.cell.PropertyValueFactory;
// import javafx.scene.layout.HBox;

// public class RoleController implements ScreenController {
// @FXML
// private TableView<RoleDTO> tblRole;
// @FXML
// private TableColumn<RoleDTO, Integer> tlb_col_id;
// @FXML
// private TableColumn<RoleDTO, String> tlb_col_name;
// @FXML
// private TableColumn<RoleDTO, String> tlb_col_description;
// @FXML
// private TableColumn<RoleDTO, String> tlb_col_salaryCoefficient;
// @FXML
// private HBox functionBtns;
// @FXML
// private Button addBtn, editBtn, deleteBtn, refreshBtn, authorizeBtn;
// @FXML
// private TextField txtSearch;
// @FXML
// private ComboBox<String> cbSearchBy;
// private String searchBy = "Mã chức vụ";
// private String keyword = "";
// private RoleDTO selectedRole;
// @FXML
// public void initialize() {
// if (AccountService.getInstance().isLocalEmpty())
// AccountService.getInstance().loadLocal();
// tblRole.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
// // Tránh deprecated
// Platform.runLater(() -> tblRole.getSelectionModel().clearSelection());
// hideButtonWithoutPermission();
// loadComboBox();
// setupListeners();

// loadTable();
// applyFilters();
// }

// @Override
// public void loadTable() {
// tlb_col_id.setCellValueFactory(new PropertyValueFactory<>("id"));
// tlb_col_name.setCellValueFactory(new PropertyValueFactory<>("name"));
// tlb_col_description.setCellValueFactory(cellData -> new
// SimpleStringProperty(cellData.getValue().getDescription() == null ? "" :
// cellData.getValue().getDescription()));
// tlb_col_salaryCoefficient.setCellValueFactory(cellData ->
// new
// SimpleStringProperty(ValidationUtils.getInstance().formatCurrency(cellData.getValue().getSalaryCoefficient())));
// tblRole.setItems(FXCollections.observableArrayList(RoleService.getInstance().getAllLocal()));
// }

// private void loadComboBox() {
// cbSearchBy.getItems().addAll("Mã chức vụ", "Tên chức vụ");
// cbSearchBy.getSelectionModel().selectFirst();
// }

// @Override
// public void setupListeners() {
// cbSearchBy.setOnAction(event -> handleSearchByChange());
// txtSearch.textProperty().addListener((observable, oldValue, newValue) ->
// handleKeywordChange());
// refreshBtn.setOnAction(event -> {
// resetFilters();
// NotificationUtils.showInfoAlert("Làm mới thành công", "Thông báo");
// });
// authorizeBtn.setOnAction(event -> handleAuthorize());
// addBtn.setOnAction(e -> handleAdd());
// editBtn.setOnAction(e -> handleEdit());
// deleteBtn.setOnAction(e -> handleDelete());
// }

// private void handleSearchByChange() {
// searchBy = cbSearchBy.getValue();
// applyFilters();
// }

// private void handleKeywordChange() {
// keyword = txtSearch.getText().trim();
// applyFilters();
// }

// @Override
// public void applyFilters() {
// tblRole.setItems(FXCollections.observableArrayList(
// RoleService.getInstance().filterRoles(searchBy, keyword)
// ));
// tblRole.getSelectionModel().clearSelection();

// }

// @Override
// public void resetFilters() {
// cbSearchBy.getSelectionModel().selectFirst();
// txtSearch.clear();

// searchBy = "Mã chức vụ";
// keyword = "";
// applyFilters();
// }

// @Override
// public void hideButtonWithoutPermission() {
// boolean canAdd = SessionManagerService.getInstance().hasPermission(23);
// boolean canEdit = SessionManagerService.getInstance().hasPermission(25);
// boolean canDelete = SessionManagerService.getInstance().hasPermission(24);

// if (!canAdd) functionBtns.getChildren().remove(addBtn);
// if (!canEdit) functionBtns.getChildren().remove(editBtn);
// if (!canDelete) functionBtns.getChildren().remove(deleteBtn);
// }

// private void handleAuthorize() {
// if (isNotSelectedRole()) {
// NotificationUtils.showErrorAlert("Vui lòng chọn chức vụ", "Thông báo");
// return;
// }
// if (selectedRole.getId() ==
// SessionManagerService.getInstance().employeeRoleId()) {
// NotificationUtils.showErrorAlert("Bạn không thể cập nhật phân quyền của chính
// mình.", "Thông báo");
// return;
// }
// AuthorizeModalController modalController =
// UiUtils.gI().openStageWithController(
// "/GUI/AuthorizeModal.fxml",
// controller -> controller.setRole(selectedRole),
// "Phân quyền"
// );

// if (modalController != null && modalController.isSaved()) {
// NotificationUtils.showInfoAlert("Cập nhật phân quyền thành công", "Thông
// báo");
// resetFilters();
// }
// }

// private void handleDelete() {
// if (isNotSelectedRole()) {
// NotificationUtils.showErrorAlert("Vui lòng chọn chức vụ", "Thông báo");
// return;
// }
// if (selectedRole.getId() ==
// SessionManagerService.getInstance().employeeRoleId()) {
// NotificationUtils.showErrorAlert("Bạn không thể xóa chức vụ của chính mình.",
// "Thông báo");
// return;
// }

// int numEmployeeHasRole =
// EmployeeService.getInstance().numEmployeeHasRoleId(selectedRole.getId());
// if (numEmployeeHasRole != 0) {
// String ask = "Hiện có " + numEmployeeHasRole + " nhân viên sở hữu chức vụ
// này!";
// if (!UiUtils.gI().showConfirmAlert("Bạn chắc muốn xóa chức vụ này? " + ask,
// "Thông báo xác nhận")) return;
// }

// int deleteResult =
// RolePermissionService.getInstance().deleteRoleWithPermissions(selectedRole.getId(),SessionManagerService.getInstance().employeeRoleId(),
// SessionManagerService.getInstance().employeeLoginId());

// switch (deleteResult) {
// case 1 ->
// {
// NotificationUtils.showInfoAlert("Xóa chức vụ thành công.", "Thông báo");
// resetFilters();
// }
// case 2 ->
// NotificationUtils.showErrorAlert("Có lỗi khi xóa chức vụ. Vui lòng thử lại.",
// "Thông báo");
// case 3 ->
// NotificationUtils.showErrorAlert("Bạn không thể xóa chức vụ của chính mình.",
// "Thông báo");
// case 4 ->
// NotificationUtils.showErrorAlert("Bạn không có quyền \"Xóa chức vụ\" để thực
// hiện thao tác này.", "Thông báo");
// case 5 ->
// NotificationUtils.showErrorAlert("Bạn không thể xóa chức vụ ngang quyền",
// "Thông báo");
// case 6 ->
// NotificationUtils.showErrorAlert("Xóa chức vụ thất bại. Vui lòng thử lại
// sau.", "Thông báo");
// case 7 ->
// NotificationUtils.showErrorAlert("Chức vụ không hợp lệ hoặc đã bị xóa.",
// "Thông báo");
// default ->
// NotificationUtils.showErrorAlert("Lỗi không xác định, vui lòng thử lại sau.",
// "Thông báo");
// }

// }

// private void handleAdd() {
// RoleModalController modalController = UiUtils.gI().openStageWithController(
// "/GUI/RoleModal.fxml",
// controller -> controller.setTypeModal(0),
// "Thêm chức vụ"
// );
// if (modalController != null && modalController.isSaved()) {
// NotificationUtils.showInfoAlert("Thêm chức vụ thành công", "Thông báo");
// resetFilters();
// }
// }

// private void handleEdit() {
// if (isNotSelectedRole()) {
// NotificationUtils.showErrorAlert("Vui lòng chọn chức vụ", "Thông báo");
// return;
// }
// RoleModalController modalController = UiUtils.gI().openStageWithController(
// "/GUI/RoleModal.fxml",
// controller -> {
// controller.setTypeModal(1);
// controller.setRole(selectedRole);
// },
// "Sửa chức vụ"
// );
// if (modalController != null && modalController.isSaved()) {
// NotificationUtils.showInfoAlert("Sửa chức vụ thành công", "Thông báo");
// applyFilters();
// }
// }

// private boolean isNotSelectedRole() {
// selectedRole = tblRole.getSelectionModel().getSelectedItem();
// return selectedRole == null;
// }
// }
