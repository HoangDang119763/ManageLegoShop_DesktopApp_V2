package com.legoshop.controller;

import java.util.ArrayList;

import com.legoshop.service.SupplierService;
import com.legoshop.dto.SupplierForImportDTO;
import com.legoshop.enums.PermissionKey;
import com.legoshop.controller.ModalController;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.dialog.ModalBuilder;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import lombok.Getter;

/**
 * Controller cho SupForImportModal.fxml
 * Hiển thị danh sách nhà cung cấp để chọn khi nhập hàng
 * Hỗ trợ tìm kiếm theo tên hoặc SĐT (không phân trang)
 */
public class SupForImportModalController implements ModalController {

    // ==================== UI COMPONENTS ====================
    @FXML
    private AnchorPane acSupplierContainer;

    // Search & Filter
    @FXML
    private TextField txtSearchSupplier;
    @FXML
    private TextField txtAddressFilter;
    @FXML
    private ComboBox<String> cbSortFilter;
    @FXML
    private Button btnRefreshFilter;
    @FXML
    private Button addBtn, btnSubmitImport;

    // Table & Columns
    @FXML
    private TableView<SupplierForImportDTO> tblSupplier;
    @FXML
    private TableColumn<SupplierForImportDTO, String> tlb_col_name;
    @FXML
    private TableColumn<SupplierForImportDTO, String> tlb_col_phone;
    @FXML
    private TableColumn<SupplierForImportDTO, String> tlb_col_address;
    @FXML
    private StackPane loadingOverlay;
    // Buttons
    @FXML
    private Button btnExitGetSupplier;
    @FXML
    private Button btnSubmitSupplier;

    // ==================== STATE ====================
    private SupplierService supplierService;
    @Getter
    private SupplierForImportDTO selectedSupplier = null;
    private SessionManagerService session;
    private boolean isResetting = false;

    // ==================== LIFECYCLE ====================
    @FXML
    public void initialize() {
        supplierService = SupplierService.getInstance();
        session = SessionManagerService.getInstance();
        // Setup table columns
        setupTableColumns();
        loadFilterCombos();

        // Setup listeners
        setupListeners();
        hideButtonWithoutPermission();

        // Auto-load active suppliers on open
        javafx.application.Platform.runLater(this::handleSearch);
    }

    private void loadFilterCombos() {
        if (cbSortFilter != null) {
            cbSortFilter.getItems().setAll("Mặc định", "Tên A → Z", "Tên Z → A");
            cbSortFilter.getSelectionModel().selectFirst();
        }
    }

    public void hideButtonWithoutPermission() {
        boolean canAdd = session.hasPermission(PermissionKey.SUPPLIER_INSERT);
        if (!canAdd)
            UiUtils.gI().setVisibleItem(addBtn);
    }

    /**
     * Setup table column value factories và tooltips
     */
    private void setupTableColumns() {
        tlb_col_name.setCellValueFactory(new PropertyValueFactory<>("name"));
        tlb_col_phone.setCellValueFactory(new PropertyValueFactory<>("phone"));
        tlb_col_address.setCellValueFactory(new PropertyValueFactory<>("address"));

        // Add tooltips for long text
        UiUtils.gI().addTooltipToColumn(tlb_col_name, 25);
        UiUtils.gI().addTooltipToColumn(tlb_col_phone, 15);
        UiUtils.gI().addTooltipToColumn(tlb_col_address, 20);
    }

    /**
     * Setup button & search listeners
     */
    private void setupListeners() {
        // Search input - real-time filtering without pagination
        txtSearchSupplier.setOnAction(e -> handleSearch());
        UiUtils.gI().applySearchDebounce(txtSearchSupplier, 400, () -> {
            if (!isResetting) handleSearch();
        });
        if (txtAddressFilter != null) {
            UiUtils.gI().applySearchDebounce(txtAddressFilter, 400, () -> {
                if (!isResetting) handleSearch();
            });
        }
        if (cbSortFilter != null) {
            cbSortFilter.setOnAction(e -> {
                if (!isResetting) handleSearch();
            });
        }

        // Refresh filter button - clear search and reset table
        btnRefreshFilter.setOnAction(e -> handleRefreshFilter());

        // Exit button
        btnExitGetSupplier.setOnAction(e -> handleClose());

        // Submit button - confirm selected supplier
        btnSubmitSupplier.setOnAction(e -> handleSubmitSupplier());

        // Add button - open supplier creation modal
        addBtn.setOnAction(e -> handleAddSupplier());
    }

    /**
     * Search suppliers by name or phone (no pagination)
     * Tìm kiếm nhà cung cấp theo tên hoặc SĐT (không phân trang)
     */
    private void handleSearch() {
        String keyword = txtSearchSupplier.getText().trim();
        String addrKw = (txtAddressFilter == null || txtAddressFilter.getText() == null)
                ? "" : txtAddressFilter.getText().trim().toLowerCase(java.util.Locale.ROOT);
        String sortMode = (cbSortFilter == null || cbSortFilter.getValue() == null)
                ? "Mặc định" : cbSortFilter.getValue();

        TaskUtil.executeSecure(loadingOverlay, PermissionKey.SUPPLIER_LIST_VIEW,
                () -> supplierService.filterSuppliersByKeywordForImport(keyword),
                result -> {
                    if (result.isSuccess()) {
                        ArrayList<SupplierForImportDTO> res = result.getData();
                        java.util.List<SupplierForImportDTO> filtered = new ArrayList<>();
                        if (res != null) {
                            for (SupplierForImportDTO s : res) {
                                if (!addrKw.isEmpty()) {
                                    String addr = s.getAddress() != null ? s.getAddress().toLowerCase(java.util.Locale.ROOT) : "";
                                    if (!addr.contains(addrKw)) {
                                        continue;
                                    }
                                }
                                filtered.add(s);
                            }
                        }
                        if ("Tên A → Z".equals(sortMode)) {
                            filtered.sort((a, b) -> String.valueOf(a.getName()).compareToIgnoreCase(String.valueOf(b.getName())));
                        } else if ("Tên Z → A".equals(sortMode)) {
                            filtered.sort((a, b) -> String.valueOf(b.getName()).compareToIgnoreCase(String.valueOf(a.getName())));
                        }
                        tblSupplier.setItems(FXCollections.observableArrayList(filtered));
                        tblSupplier.getSelectionModel().clearSelection();
                    }

                });

    }

    /**
     * Refresh filter - clear search field and reset table
     * Làm mới bộ lọc - xóa ô tìm kiếm và đặt lại bảng
     */
    private void handleRefreshFilter() {
        isResetting = true;
        txtSearchSupplier.clear();
        if (txtAddressFilter != null) txtAddressFilter.clear();
        if (cbSortFilter != null) cbSortFilter.getSelectionModel().selectFirst();
        javafx.application.Platform.runLater(() -> isResetting = false);
        handleSearch();
        Stage currentStage = (Stage) btnRefreshFilter.getScene().getWindow();
        NotificationUtils.showToast(currentStage, AppMessages.GENERAL_REFRESH_SUCCESS);
    }

    /**
     * Handle submit - get selected supplier and close
     * Lấy nhà cung cấp được chọn và đóng modal
     */
    private void handleSubmitSupplier() {
        selectedSupplier = tblSupplier.getSelectionModel().getSelectedItem();

        if (selectedSupplier == null) {
            NotificationUtils.showErrorAlert(AppMessages.SUPPLIER_NO_SELECTION, AppMessages.DIALOG_TITLE);
            return;
        }

        // Close modal with selected supplier
        handleClose();
    }

    /**
     * Handle add new supplier
     * Mở modal tạo nhà cung cấp mới
     */
    private void handleAddSupplier() {
        SupplierModalController modalController = new ModalBuilder<SupplierModalController>(
                "/GUI/SupplierModal.fxml", SupplierModalController.class)
                .setTitle(AppMessages.text("ui.supforimportmodal.add.supplier"))
                .modeAdd()
                .open();

        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) addBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            handleRefreshFilter();
        }
    }

    /**
     * Close the modal
     * Đóng modal
     */
    private void handleClose() {
        if (btnExitGetSupplier.getScene() != null && btnExitGetSupplier.getScene().getWindow() != null) {
            Stage stage = (Stage) btnExitGetSupplier.getScene().getWindow();
            stage.close();
        }
    }

    @Override
    public void setTypeModal(int mode) {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'setTypeModal'");
    }
}
