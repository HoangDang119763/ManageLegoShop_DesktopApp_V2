package com.legoshop.controller;

import com.legoshop.ui.component.ConfirmedAction;
import com.legoshop.ui.component.PagedTableSupport;
import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.component.RowActionCell;
import com.legoshop.ui.component.SearchField;
import com.legoshop.ui.component.StatusBadgeCell;

import com.legoshop.service.StatusService;
import com.legoshop.service.SupplierService;
import com.legoshop.service.SupplierWorkbook;
import com.legoshop.dto.SupplierDisplayDTO;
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
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.util.ArrayList;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class SupplierController implements ScreenController {
    @FXML
    private TableView<SupplierDisplayDTO> tblSupplier;
    @FXML
    private TableColumn<SupplierDisplayDTO, Integer> tlb_col_id;
    @FXML
    private TableColumn<SupplierDisplayDTO, String> tlb_col_name;
    @FXML
    private TableColumn<SupplierDisplayDTO, String> tlb_col_phone;
    @FXML
    private TableColumn<SupplierDisplayDTO, String> tlb_col_email;
    @FXML
    private TableColumn<SupplierDisplayDTO, String> tlb_col_address;
    @FXML
    private TableColumn<SupplierDisplayDTO, String> tlb_col_status;
    @FXML
    private TableColumn<SupplierDisplayDTO, Void> tlb_col_actions;
    @FXML
    private SearchField searchField;
    @FXML
    private Button addBtn, refreshBtn, btnDownloadTemplate, btnImportExcel, btnExportExcel;
    private TextField txtSearch;
    private boolean canEditSupplier;
    private boolean canDeleteSupplier;
    @FXML
    private ComboBox<StatusDTO> cbStatusFilter;
    @FXML
    private TextField txtAddressFilter;
    @FXML
    private ComboBox<String> cbImportHistoryFilter;
    @FXML
    private ComboBox<String> cbEmailFilter;
    @FXML
    private PaginationController paginationController;
    @FXML
    private AnchorPane mainContent;
    @FXML
    private StackPane loadingOverlay;

    private PagedTableSupport<SupplierDisplayDTO> pagedTable;
    private final int PAGE_SIZE = 14;
    private SupplierDisplayDTO selectedSupplier;

    // BUS instances - initialized once
    private final SupplierService supplierService;
    private StatusService statusService;

    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    // =====================
    // 1️⃣ LIFECYCLE & INITIALIZATION
    // =====================
    @FXML
    public void initialize() {
        txtSearch = searchField.getTextField();
        statusService = StatusService.getInstance();

        tblSupplier.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Platform.runLater(() -> tblSupplier.getSelectionModel().clearSelection());

        hideButtonWithoutPermission();
        loadComboBox();
        loadTable();
        pagedTable = new PagedTableSupport<>(tblSupplier, paginationController, loadingOverlay,
                PAGE_SIZE, PermissionKey.SUPPLIER_LIST_VIEW,
                (kw, statusId, page, size) -> supplierService.filterSuppliersPagedForManageDisplay(
                        kw, statusId,
                        txtAddressFilter != null ? txtAddressFilter.getText().trim() : "",
                        resolveImportHistoryFilter(), resolveEmailFilter(), page, size));
        pagedTable.bindFilters(txtSearch, cbStatusFilter);
        setupListeners();
        applyFilters();
    }

    // =====================
    // 2️⃣ UI SETUP (LOAD & CONFIG)
    // =====================
    private void loadComboBox() {
        ArrayList<StatusDTO> statusList = statusService.getAllByType(StatusType.SUPPLIER);
        StatusDTO allStatus = new StatusDTO(-1, AppMessages.text("ui.category.all.status"));
        cbStatusFilter.getItems().add(allStatus);
        cbStatusFilter.getItems().addAll(statusList);
        cbStatusFilter.getSelectionModel().selectFirst();

        if (cbImportHistoryFilter != null) {
            cbImportHistoryFilter.getItems().setAll(AppMessages.text("ui.category.all"), AppMessages.text("ui.supplier.completed.purchase"), AppMessages.text("ui.supplier.no.purchase.order"));
            cbImportHistoryFilter.getSelectionModel().selectFirst();
        }
        if (cbEmailFilter != null) {
            cbEmailFilter.getItems().setAll(AppMessages.text("ui.category.all"), AppMessages.text("ui.supplier.yes.email"), AppMessages.text("ui.supplier.no.email"));
            cbEmailFilter.getSelectionModel().selectFirst();
        }
    }

    @Override
    public void loadTable() {
        tlb_col_id.setCellValueFactory(new PropertyValueFactory<>("id"));
        tlb_col_name.setCellValueFactory(new PropertyValueFactory<>("name"));
        tlb_col_phone.setCellValueFactory(new PropertyValueFactory<>("phone"));
        tlb_col_email.setCellValueFactory(new PropertyValueFactory<>("email"));
        tlb_col_address.setCellValueFactory(new PropertyValueFactory<>("address"));

        // Không cần gọi BUS - statusDescription đã có từ JOIN
        tlb_col_status.setCellValueFactory(cellData -> new SimpleStringProperty(
                cellData.getValue().getStatusDescription() != null ? cellData.getValue().getStatusDescription() : ""));

        UiUtils.gI().addTooltipToColumn(tlb_col_name, 22);
        UiUtils.gI().addTooltipToColumn(tlb_col_email, 22);
        UiUtils.gI().addTooltipToColumn(tlb_col_address, 30);
        tlb_col_status.setCellFactory(StatusBadgeCell.forStatus());

        RowActionCell.Builder<SupplierDisplayDTO> actions = RowActionCell.<SupplierDisplayDTO>builder()
                .onEdit(canEditSupplier, this::handleEdit)
                .onDelete(canDeleteSupplier, this::handleDelete);
        tlb_col_actions.setCellFactory(actions.build());
        tlb_col_actions.setVisible(actions.hasActions());
    }

    @Override
    public void setupListeners() {
        if (txtAddressFilter != null) {
            UiUtils.gI().applySearchDebounce(txtAddressFilter, 500, this::applyFilters);
        }
        if (cbImportHistoryFilter != null) {
            cbImportHistoryFilter.setOnAction(e -> applyFilters());
        }
        if (cbEmailFilter != null) {
            cbEmailFilter.setOnAction(e -> applyFilters());
        }

        refreshBtn.setOnAction(event -> {
            resetFilters();
            Stage currentStage = (Stage) refreshBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, AppMessages.GENERAL_REFRESH_SUCCESS);
        });

        addBtn.setOnAction(e -> handleAdd());
        btnDownloadTemplate.setOnAction(e -> handleDownloadTemplate());
        btnImportExcel.setOnAction(e -> handleImportExcel());
        btnExportExcel.setOnAction(e -> handleExportExcel());
    }

    // =====================
    // 3️⃣ CRUD HANDLERS (Add/Edit/Detail/Delete)
    // =====================
    private void handleAdd() {
        SupplierModalController modalController = new ModalBuilder<SupplierModalController>(
                "/GUI/SupplierModal.fxml", SupplierModalController.class)
                .setTitle(AppMessages.text("ui.supforimportmodal.add.supplier"))
                .modeAdd()
                .open();

        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) addBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            pagedTable.refresh();
        }
    }

    private void handleEdit(SupplierDisplayDTO supplier) {
        if (supplier == null) {
            NotificationUtils.showErrorAlert(AppMessages.SUPPLIER_NO_SELECTION, AppMessages.DIALOG_TITLE);
            return;
        }
        selectedSupplier = supplier;

        SupplierModalController modalController = new ModalBuilder<SupplierModalController>(
                "/GUI/SupplierModal.fxml", SupplierModalController.class)
                .setTitle(AppMessages.text("ui.supplier.edit.supplier"))
                .modeEdit()
                .configure(c -> c.setSupplier(supplier.getId()))
                .open();

        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) tblSupplier.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            pagedTable.refresh();
        }
    }

    private void handleDelete(SupplierDisplayDTO supplier) {
        ConfirmedAction.run(tblSupplier, loadingOverlay, supplier,
                AppMessages.SUPPLIER_NO_SELECTION, AppMessages.SUPPLIER_DELETE_CONFIRM, PermissionKey.SUPPLIER_DELETE,
                row -> supplierService.delete(row.getId()), () -> pagedTable.firstPage(false));
    }

    private void handleDownloadTemplate() {
        Stage stage = (Stage) btnDownloadTemplate.getScene().getWindow();
        java.io.File target = FileDialogUtils.chooseSaveExcel(stage, AppMessages.text("ui.supplier.save.template.import.supplier"), "MauNhapNhaCungCap.xlsx");
        if (target == null) return;
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.SUPPLIER_INSERT,
                () -> SupplierWorkbook.writeTemplate(target),
                result -> {
                    if (result.isSuccess()) NotificationUtils.showToast(stage, result.getMessage());
                    else NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                });
    }

    private void handleImportExcel() {
        Stage stage = (Stage) btnImportExcel.getScene().getWindow();
        java.io.File file = FileDialogUtils.chooseOpenExcel(stage, AppMessages.text("ui.supplier.select.excel.import.supplier"));
        if (file == null) return;
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.SUPPLIER_INSERT,
                () -> SupplierWorkbook.importFile(file),
                result -> {
                    if (result.isSuccess()) {
                        NotificationUtils.showToast(stage, result.getMessage());
                        pagedTable.firstPage(false);
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    private void handleExportExcel() {
        Stage stage = (Stage) btnExportExcel.getScene().getWindow();
        java.io.File target = FileDialogUtils.chooseSaveExcel(stage, AppMessages.text("ui.supplier.save.list.supplier"), "DanhSachNhaCungCap.xlsx");
        if (target == null) return;
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.SUPPLIER_LIST_VIEW,
                () -> SupplierWorkbook.export(target),
                result -> {
                    if (result.isSuccess()) NotificationUtils.showToast(stage, result.getMessage());
                    else NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                });
    }

    // =====================
    // 4️⃣ FILTER HANDLERS
    // =====================

    @Override
    public void applyFilters() {
        pagedTable.firstPage(true);
    }

    @Override
    public void resetFilters() {
        pagedTable.resetFilters(() -> {
            if (txtAddressFilter != null) {
                txtAddressFilter.clear();
            }
            if (cbImportHistoryFilter != null) {
                cbImportHistoryFilter.getSelectionModel().selectFirst();
            }
            if (cbEmailFilter != null) {
                cbEmailFilter.getSelectionModel().selectFirst();
            }
        });
    }

    private int resolveImportHistoryFilter() {
        if (cbImportHistoryFilter == null || cbImportHistoryFilter.getValue() == null) {
            return 0;
        }
        return switch (cbImportHistoryFilter.getValue()) {
            case String label when AppMessages.text("ui.supplier.completed.purchase").equals(label) -> 1;
            case String label when AppMessages.text("ui.supplier.no.purchase.order").equals(label) -> 2;
            default -> 0;
        };
    }

    private int resolveEmailFilter() {
        if (cbEmailFilter == null || cbEmailFilter.getValue() == null) {
            return 0;
        }
        return switch (cbEmailFilter.getValue()) {
            case String label when AppMessages.text("ui.supplier.yes.email").equals(label) -> 1;
            case String label when AppMessages.text("ui.supplier.no.email").equals(label) -> 2;
            default -> 0;
        };
    }

    @Override
    public void hideButtonWithoutPermission() {
        SessionManagerService session = SessionManagerService.getInstance();
        boolean canView = session.hasPermission(PermissionKey.SUPPLIER_LIST_VIEW);

        // Block entire view if no permission
        if (!canView) {
            mainContent.setVisible(false);
            mainContent.setManaged(false);
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
            return;
        }

        boolean canAdd = session.hasPermission(PermissionKey.SUPPLIER_INSERT);
        canEditSupplier = session.hasPermission(PermissionKey.SUPPLIER_UPDATE);
        canDeleteSupplier = session.hasPermission(PermissionKey.SUPPLIER_DELETE);

        if (!canAdd) {
            UiUtils.gI().setVisibleItem(addBtn);
            UiUtils.gI().setVisibleItem(btnDownloadTemplate);
            UiUtils.gI().setVisibleItem(btnImportExcel);
        }
    }

    // =====================
    // 5️⃣ UTILITY METHODS
    // =====================
    private boolean isNotSelectedSupplier() {
        selectedSupplier = tblSupplier.getSelectionModel().getSelectedItem();
        return selectedSupplier == null;
    }
}
