package com.legoshop.controller;

import java.util.ArrayList;

import com.legoshop.service.CustomerService;
import com.legoshop.dto.CustomerForInvoiceDTO;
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
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import lombok.Getter;

/**
 * Controller cho CusForSellingModal.fxml
 * Hiển thị danh sách khách hàng để chọn khi bán hàng
 * Hỗ trợ tìm kiếm theo tên hoặc SĐT (không phân trang)
 */
public class CusForSellingModalController implements ModalController {

    // ==================== UI COMPONENTS ====================
    // Search & Filter
    @FXML
    private TextField txtSearchCustomer;
    @FXML
    private TextField txtAddressFilter;
    @FXML
    private ComboBox<String> cbSortFilter;
    @FXML
    private Button btnRefreshFilter;
    @FXML
    private Button addBtn, btnSubmitCustomer;

    // Table & Columns
    @FXML
    private TableView<CustomerForInvoiceDTO> tblCustomer;
    @FXML
    private TableColumn<CustomerForInvoiceDTO, String> tlb_col_fullName;
    @FXML
    private TableColumn<CustomerForInvoiceDTO, String> tlb_col_phone;
    @FXML
    private TableColumn<CustomerForInvoiceDTO, String> tlb_col_address;
    @FXML
    private StackPane loadingOverlay;

    // Buttons
    @FXML
    private Button btnExitGetCustomer;

    // ==================== STATE ====================
    private CustomerService customerService;
    @Getter
    private CustomerForInvoiceDTO selectedCustomer = null;
    private SessionManagerService session;
    private boolean isResetting = false;

    // ==================== LIFECYCLE ====================
    @FXML
    public void initialize() {
        customerService = CustomerService.getInstance();
        session = SessionManagerService.getInstance();

        // Setup table columns
        setupTableColumns();
        loadFilterCombos();

        // Setup listeners
        setupListeners();

        // Hide buttons without permission
        hideButtonWithoutPermission();

        // Auto-load customers on open
        handleSearch();
    }

    private void loadFilterCombos() {
        if (cbSortFilter != null) {
            cbSortFilter.getItems().setAll("Mặc định", "Tên A → Z", "Tên Z → A");
            cbSortFilter.getSelectionModel().selectFirst();
        }
    }

    @Override
    public void setTypeModal(int mode) {
        // For selling modal, mode is not used (always search mode)
        // Dành cho thống nhất interface, mode không được sử dụng ở đây
    }

    /**
     * Setup table column value factories và tooltips
     */
    private void setupTableColumns() {
        // Combined firstName and lastName for fullName display
        tlb_col_fullName.setCellValueFactory(cellData -> {
            CustomerForInvoiceDTO customer = cellData.getValue();
            String fullName = (customer.getFirstName() != null ? customer.getFirstName() : "") + " " +
                    (customer.getLastName() != null ? customer.getLastName() : "");
            return new javafx.beans.property.SimpleStringProperty(fullName.trim());
        });

        tlb_col_phone.setCellValueFactory(new PropertyValueFactory<>("phone"));
        tlb_col_address.setCellValueFactory(new PropertyValueFactory<>("address"));

        // Add tooltips for long text
        UiUtils.gI().addTooltipToColumn(tlb_col_fullName, 25);
        UiUtils.gI().addTooltipToColumn(tlb_col_phone, 15);
        UiUtils.gI().addTooltipToColumn(tlb_col_address, 20);
    }

    /**
     * Setup button & search listeners
     */
    private void setupListeners() {
        // Search input - real-time filtering without pagination
        txtSearchCustomer.setOnAction(e -> handleSearch());
        UiUtils.gI().applySearchDebounce(txtSearchCustomer, 400, () -> {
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
        btnExitGetCustomer.setOnAction(e -> handleClose());

        // Submit button - confirm selected customer
        btnSubmitCustomer.setOnAction(e -> handleSubmitCustomer());

        // Add button - open customer creation modal
        addBtn.setOnAction(e -> handleAddCustomer());
    }

    /**
     * Search customers by name or phone (no pagination)
     * Tìm kiếm khách hàng theo tên hoặc SĐT (không phân trang)
     */
    private void handleSearch() {
        String keyword = txtSearchCustomer.getText().trim();
        String addrKw = (txtAddressFilter == null || txtAddressFilter.getText() == null)
                ? "" : txtAddressFilter.getText().trim().toLowerCase(java.util.Locale.ROOT);
        String sortMode = (cbSortFilter == null || cbSortFilter.getValue() == null)
                ? "Mặc định" : cbSortFilter.getValue();

        TaskUtil.executeSecure(loadingOverlay, PermissionKey.CUSTOMER_LIST_VIEW,
                () -> CustomerService.getInstance().filterCustomersByKeywordForInvoice(keyword),
                result -> {
                    if (result.isSuccess()) {
                        ArrayList<CustomerForInvoiceDTO> res = result.getData();
                        java.util.List<CustomerForInvoiceDTO> filtered = new ArrayList<>();
                        if (res != null) {
                            for (CustomerForInvoiceDTO c : res) {
                                if (!addrKw.isEmpty()) {
                                    String addr = c.getAddress() != null ? c.getAddress().toLowerCase(java.util.Locale.ROOT) : "";
                                    if (!addr.contains(addrKw)) {
                                        continue;
                                    }
                                }
                                filtered.add(c);
                            }
                        }
                        if ("Tên A → Z".equals(sortMode)) {
                            filtered.sort((a, b) -> fullNameOf(a).compareToIgnoreCase(fullNameOf(b)));
                        } else if ("Tên Z → A".equals(sortMode)) {
                            filtered.sort((a, b) -> fullNameOf(b).compareToIgnoreCase(fullNameOf(a)));
                        }
                        tblCustomer.setItems(FXCollections.observableArrayList(filtered));
                        tblCustomer.getSelectionModel().clearSelection();
                    }

                });
    }

    private String fullNameOf(CustomerForInvoiceDTO c) {
        String f = c.getFirstName() != null ? c.getFirstName() : "";
        String l = c.getLastName() != null ? c.getLastName() : "";
        return (f + " " + l).trim();
    }

    /**
     * Refresh filter - clear search field and reset table
     * Làm mới bộ lọc - xóa ô tìm kiếm và đặt lại bảng
     */
    private void handleRefreshFilter() {
        isResetting = true;
        txtSearchCustomer.clear();
        if (txtAddressFilter != null) txtAddressFilter.clear();
        if (cbSortFilter != null) cbSortFilter.getSelectionModel().selectFirst();
        javafx.application.Platform.runLater(() -> isResetting = false);
        handleSearch();
        Stage currentStage = (Stage) btnRefreshFilter.getScene().getWindow();
        NotificationUtils.showToast(currentStage, AppMessages.GENERAL_REFRESH_SUCCESS);
    }

    /**
     * Handle submit - get selected customer and close
     * Lấy khách hàng được chọn và đóng modal
     */
    private void handleSubmitCustomer() {
        selectedCustomer = tblCustomer.getSelectionModel().getSelectedItem();

        if (selectedCustomer == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("cus-for-selling-modal-controller.customer.selection-required"), AppMessages.DIALOG_TITLE);
            return;
        }

        // Close modal with selected customer
        handleClose();
    }

    /**
     * Handle add new customer
     * Mở modal tạo khách hàng mới
     */
    private void handleAddCustomer() {
        CustomerModalController modalController = new ModalBuilder<CustomerModalController>(
                "/GUI/CustomerModal.fxml", CustomerModalController.class)
                .setTitle(AppMessages.text("ui.cusforsellingmodal.add.customer"))
                .modeAdd()
                .open();

        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) addBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            // Refresh table after adding new customer
            handleRefreshFilter();
        }
    }

    /**
     * Close the modal
     * Đóng modal
     */
    private void handleClose() {
        if (btnExitGetCustomer.getScene() != null && btnExitGetCustomer.getScene().getWindow() != null) {
            Stage stage = (Stage) btnExitGetCustomer.getScene().getWindow();
            stage.close();
        }
    }

    public void hideButtonWithoutPermission() {
        boolean canAdd = session.hasPermission(PermissionKey.CUSTOMER_INSERT);
        if (!canAdd)
            UiUtils.gI().setVisibleItem(addBtn);
    }
}
