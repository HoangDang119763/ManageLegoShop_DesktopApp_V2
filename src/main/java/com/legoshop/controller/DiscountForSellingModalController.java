package com.legoshop.controller;

import java.math.BigDecimal;
import java.util.ArrayList;

import com.legoshop.service.DiscountService;
import com.legoshop.dto.DetailDiscountDTO;
import com.legoshop.dto.DiscountForInvoiceDTO;
import com.legoshop.enums.DiscountType;
import com.legoshop.enums.PermissionKey;
import com.legoshop.controller.ModalController;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.validation.ValidationUtils;
import javafx.beans.property.SimpleStringProperty;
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
import lombok.Setter;

/**
 * Controller cho DiscountForSellingModal.fxml
 * Hiển thị danh sách mã khuyến mãi để chọn khi bán hàng
 * Hỗ trợ tìm kiếm theo mã hoặc tên (không phân trang)
 */
public class DiscountForSellingModalController implements ModalController {

    // ==================== UI COMPONENTS ====================
    // Search & Filter
    @FXML
    private TextField txtSearchDiscount;
    @FXML
    private ComboBox<String> cbTypeFilter;
    @FXML
    private ComboBox<String> cbEligibleFilter;
    @FXML
    private ComboBox<String> cbSortFilter;
    @FXML
    private Button btnRefreshFilter;
    @FXML
    private Button btnSubmitDiscount;

    // Table & Columns
    @FXML
    private TableView<DiscountForInvoiceDTO> tbvDiscount;
    @FXML
    private TableColumn<DiscountForInvoiceDTO, String> tbcCode;
    @FXML
    private TableColumn<DiscountForInvoiceDTO, String> tbcDiscountName;
    @FXML
    private TableColumn<DiscountForInvoiceDTO, String> tbcDiscountType;
    @FXML
    private StackPane loadingOverlay;

    // Buttons
    @FXML
    private Button btnExitGetDiscount;

    // ==================== STATE ====================
    private DiscountService discountService;
    @Getter
    private DiscountForInvoiceDTO selectedDiscount = null;
    @Getter
    private boolean isSelectSuccess = false;
    @Setter
    private BigDecimal price;
    @Getter
    private SessionManagerService session;
    private boolean isResetting = false;

    // ==================== LIFECYCLE ====================
    @FXML
    public void initialize() {
        discountService = DiscountService.getInstance();
        session = SessionManagerService.getInstance();

        // Setup table columns
        setupTableColumns();
        loadFilterCombos();

        // Setup listeners
        setupListeners();

        // Auto-load active discounts when opening modal
        javafx.application.Platform.runLater(this::handleSearch);
    }

    private void loadFilterCombos() {
        if (cbTypeFilter != null) {
            cbTypeFilter.getItems().setAll("Tất cả loại", "Phần trăm", "Giảm cứng");
            cbTypeFilter.getSelectionModel().selectFirst();
        }
        if (cbEligibleFilter != null) {
            cbEligibleFilter.getItems().setAll("Tất cả", "Đủ điều kiện đơn hiện tại");
            cbEligibleFilter.getSelectionModel().selectFirst();
        }
        if (cbSortFilter != null) {
            cbSortFilter.getItems().setAll("Mặc định", "Mã KM A → Z", "Tên chương trình A → Z");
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
        tbcCode.setCellValueFactory(new PropertyValueFactory<>("code"));
        tbcDiscountName.setCellValueFactory(new PropertyValueFactory<>("name"));
        tbcDiscountType.setCellValueFactory(
                cellData -> new SimpleStringProperty(
                        DiscountType.fromCode(cellData.getValue().getType()).getDisplayName()));

        // Add tooltips for long text
        UiUtils.gI().addTooltipToColumn(tbcDiscountName, 25);
    }

    /**
     * Setup button & search listeners
     */
    private void setupListeners() {
        // Search input - real-time filtering without pagination
        txtSearchDiscount.setOnAction(e -> handleSearch());
        UiUtils.gI().applySearchDebounce(txtSearchDiscount, 400, () -> {
            if (!isResetting) handleSearch();
        });
        if (cbTypeFilter != null) {
            cbTypeFilter.setOnAction(e -> {
                if (!isResetting) handleSearch();
            });
        }
        if (cbEligibleFilter != null) {
            cbEligibleFilter.setOnAction(e -> {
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
        btnExitGetDiscount.setOnAction(e -> handleClose());

        // Submit button - confirm selected discount
        btnSubmitDiscount.setOnAction(e -> handleSubmitDiscount());
    }

    /**
     * Search discounts by code or name (no pagination)
     * Tìm kiếm khuyến mãi theo mã hoặc tên (không phân trang)
     */
    private void handleSearch() {
        String keyword = txtSearchDiscount.getText().trim();
        String typeMode = (cbTypeFilter == null || cbTypeFilter.getValue() == null)
                ? "Tất cả loại" : cbTypeFilter.getValue();
        String eligibleMode = (cbEligibleFilter == null || cbEligibleFilter.getValue() == null)
                ? "Tất cả" : cbEligibleFilter.getValue();
        String sortMode = (cbSortFilter == null || cbSortFilter.getValue() == null)
                ? "Mặc định" : cbSortFilter.getValue();

        TaskUtil.executeSecure(loadingOverlay, PermissionKey.INVOICE_INSERT,
                () -> discountService.filterDiscountsByKeywordForInvoice(keyword),
                result -> {
                    if (result.isSuccess()) {
                        ArrayList<DiscountForInvoiceDTO> res = result.getData();
                        java.util.List<DiscountForInvoiceDTO> filtered = new ArrayList<>();
                        if (res != null) {
                            for (DiscountForInvoiceDTO d : res) {
                                if ("Phần trăm".equals(typeMode) && d.getType() != DiscountType.PERCENTAGE.getCode()) {
                                    continue;
                                }
                                if ("Giảm cứng".equals(typeMode) && d.getType() != DiscountType.FIXED_AMOUNT.getCode()) {
                                    continue;
                                }
                                if ("Đủ điều kiện đơn hiện tại".equals(eligibleMode) && price != null
                                        && !isValid(d.getDetailDiscountList())) {
                                    continue;
                                }
                                filtered.add(d);
                            }
                        }
                        if ("Mã KM A → Z".equals(sortMode)) {
                            filtered.sort((a, b) -> String.valueOf(a.getCode()).compareToIgnoreCase(String.valueOf(b.getCode())));
                        } else if ("Tên chương trình A → Z".equals(sortMode)) {
                            filtered.sort((a, b) -> String.valueOf(a.getName()).compareToIgnoreCase(String.valueOf(b.getName())));
                        }
                        tbvDiscount.setItems(FXCollections.observableArrayList(filtered));
                        tbvDiscount.getSelectionModel().clearSelection();
                    }

                });
    }

    /**
     * Refresh filter - clear search field and reset table
     * Làm mới bộ lọc - xóa ô tìm kiếm và đặt lại bảng
     */
    private void handleRefreshFilter() {
        isResetting = true;
        txtSearchDiscount.clear();
        if (cbTypeFilter != null) cbTypeFilter.getSelectionModel().selectFirst();
        if (cbEligibleFilter != null) cbEligibleFilter.getSelectionModel().selectFirst();
        if (cbSortFilter != null) cbSortFilter.getSelectionModel().selectFirst();
        javafx.application.Platform.runLater(() -> isResetting = false);
        handleSearch();
        Stage currentStage = (Stage) btnRefreshFilter.getScene().getWindow();
        NotificationUtils.showToast(currentStage, AppMessages.GENERAL_REFRESH_SUCCESS);
    }

    /**
     * Handle submit - get selected discount and validate
     * Lấy khuyến mãi được chọn và kiểm tra điều kiện
     */
    private void handleSubmitDiscount() {
        selectedDiscount = tbvDiscount.getSelectionModel().getSelectedItem();

        if (selectedDiscount == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("discount-for-selling-modal-controller.voucher.selection-required"), AppMessages.DIALOG_TITLE);
            return;
        }

        if (!isValid(selectedDiscount.getDetailDiscountList())) {
            NotificationUtils.showErrorAlert(AppMessages.text("discount-for-selling-modal-controller.voucher.minimum-spend.prefix") +
                    ValidationUtils.getInstance().formatCurrency(
                            selectedDiscount.getDetailDiscountList().getFirst().getTotalPriceInvoice().subtract(price))
                    +
                    AppMessages.text("discount-for-selling-modal-controller.voucher.minimum-spend.suffix"), AppMessages.text("dialog.title"));
            return;
        }
        isSelectSuccess = true;

        // Close modal with selected discount
        handleClose();
    }

    /**
     * Close the modal
     * Đóng modal
     */
    private void handleClose() {
        if (btnExitGetDiscount.getScene() != null && btnExitGetDiscount.getScene().getWindow() != null) {
            Stage stage = (Stage) btnExitGetDiscount.getScene().getWindow();
            stage.close();
        }
    }

    /**
     * Validate if current price meets minimum discount requirement
     * Kiểm tra xem giá hiện tại có đạt mức tối thiểu của khuyến mãi hay không
     */
    private boolean isValid(ArrayList<DetailDiscountDTO> details) {
        if (details == null || details.isEmpty()) {
            return true; // No details = no minimum requirement
        }

        for (DetailDiscountDTO detail : details) {
            // Check if price >= minimum price threshold for this detail
            if (detail.getTotalPriceInvoice().compareTo(price) <= 0) {
                return true; // Price meets at least one threshold
            }
        }
        return false; // Price doesn't meet any threshold
    }
}
