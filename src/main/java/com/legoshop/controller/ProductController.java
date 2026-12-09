package com.legoshop.controller;

import com.legoshop.ui.component.ConfirmedAction;
import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.component.RowActionCell;
import com.legoshop.ui.component.SearchField;
import com.legoshop.ui.component.StatusBadgeCell;

import com.legoshop.service.CategoryService;
import com.legoshop.service.ProductService;
import com.legoshop.service.StatusService;
import com.legoshop.dto.*;
import com.legoshop.enums.PermissionKey;
import com.legoshop.enums.StatusType;
import com.legoshop.controller.ScreenController;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.dialog.ModalBuilder;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.validation.ValidationUtils;
import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.ImageView;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.util.ArrayList;

public class ProductController implements ScreenController {
    @FXML
    private TableView<ProductDisplayDTO> tblProduct;
    @FXML
    private TableColumn<ProductDisplayDTO, String> tlb_col_id;
    @FXML
    private TableColumn<ProductDisplayDTO, String> tlb_col_name;
    @FXML
    private TableColumn<ProductDisplayDTO, ImageView> tlb_col_imageUrl;
    @FXML
    private TableColumn<ProductDisplayDTO, String> tlb_col_description;
    @FXML
    private TableColumn<ProductDisplayDTO, String> tlb_col_categoryName;
    @FXML
    private TableColumn<ProductDisplayDTO, Integer> tlb_col_stockQuantity;
    @FXML
    private TableColumn<ProductDisplayDTO, String> tlb_col_sellingPrice;
    @FXML
    private TableColumn<ProductDisplayDTO, String> tlb_col_status;
    @FXML
    private TableColumn<ProductDisplayDTO, Void> tlb_col_actions;
    @FXML
    private SearchField searchField;
    @FXML
    private Button addBtn, refreshBtn, btnExportExcel;
    private TextField txtSearch;
    private boolean canEditProduct;
    private boolean canDeleteProduct;
    @FXML
    private TextField txtStartPrice;
    @FXML
    private TextField txtEndPrice;
    @FXML
    private ComboBox<StatusDTO> cbStatusFilter;
    @FXML
    private ComboBox<CategoryDTO> cbCategoryFilter;
    @FXML
    private PaginationController paginationController;

    private final int PAGE_SIZE = 6;
    private String keyword = "";
    private CategoryDTO categoryFilter = null;
    private StatusDTO statusFilter = null;
    private BigDecimal startPrice = null;
    private BigDecimal endPrice = null;
    private ProductDisplayDTO selectedProduct;
    private boolean isResetting = false;

    // BUS instances - initialized once
    private ProductService productService;
    private CategoryService categoryService;
    private StatusService statusService;
    @FXML
    private AnchorPane mainContent;
    @FXML
    private StackPane loadingOverlay;

    // =====================
    // 1️⃣ LIFECYCLE & INITIALIZATION
    // =====================
    @FXML
    public void initialize() {
        txtSearch = searchField.getTextField();

        productService = ProductService.getInstance();
        categoryService = CategoryService.getInstance();
        statusService = StatusService.getInstance();

        tblProduct.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Platform.runLater(() -> tblProduct.getSelectionModel().clearSelection());

        hideButtonWithoutPermission();
        loadComboBox();
        loadTable();
        setupListeners();
        setupPagination();
        applyFilters();
    }

    // =====================
    // 2️⃣ UI SETUP (LOAD & CONFIG)
    // =====================
    private void loadComboBox() {
        ArrayList<StatusDTO> statusList = statusService.getAllByType(StatusType.PRODUCT);
        StatusDTO allStatus = new StatusDTO(-1, "Tất cả trạng thái");
        cbStatusFilter.getItems().add(allStatus);
        cbStatusFilter.getItems().addAll(statusList);

        CategoryDTO allCategory = new CategoryDTO(-1, "Tất cả thể loại");
        cbCategoryFilter.getItems().add(allCategory);
        cbCategoryFilter.getItems().addAll(categoryService.getAll());

        cbStatusFilter.getSelectionModel().selectFirst();
        cbCategoryFilter.getSelectionModel().selectFirst();
    }

    @Override
    public void loadTable() {
        tlb_col_id.setCellValueFactory(new PropertyValueFactory<>("id"));
        tlb_col_name.setCellValueFactory(new PropertyValueFactory<>("name"));
        tlb_col_imageUrl.setCellValueFactory(cellData -> {
            String url = cellData.getValue().getImageUrl();
            return new SimpleObjectProperty<>(UiUtils.gI().createImageView(url, 56, 56));
        });

        tlb_col_description.setCellValueFactory(cellData -> new SimpleStringProperty(
                cellData.getValue().getDescription() == null ? "" : cellData.getValue().getDescription()));

        // Không cần gọi BUS - categoryName đã có từ JOIN
        tlb_col_categoryName.setCellValueFactory(cellData -> new SimpleStringProperty(
                cellData.getValue().getCategoryName() != null ? cellData.getValue().getCategoryName() : ""));

        tlb_col_sellingPrice.setCellValueFactory(cellData -> new SimpleStringProperty(
                ValidationUtils.getInstance().formatCurrency(cellData.getValue().getSellingPrice())));
        tlb_col_stockQuantity.setCellValueFactory(new PropertyValueFactory<>("stockQuantity"));

        // Không cần gọi BUS - statusDescription đã có từ JOIN
        tlb_col_status.setCellValueFactory(cellData -> new SimpleStringProperty(
                cellData.getValue().getStatusDescription() != null ? cellData.getValue().getStatusDescription() : ""));

        UiUtils.gI().addTooltipToColumn(tlb_col_name, 26);
        UiUtils.gI().addTooltipToColumn(tlb_col_description, 30);
        UiUtils.gI().addTooltipToColumn(tlb_col_categoryName, 18);
        tlb_col_stockQuantity.setCellFactory(StatusBadgeCell.forStock());
        tlb_col_status.setCellFactory(StatusBadgeCell.forStatus());

        RowActionCell.Builder<ProductDisplayDTO> actions = RowActionCell.<ProductDisplayDTO>builder()
                .onView(this::handleDetail)
                .onEdit(canEditProduct, this::handleEdit)
                .onDelete(canDeleteProduct, this::handleDelete);
        tlb_col_actions.setCellFactory(actions.build());
        tlb_col_actions.setVisible(actions.hasActions());
    }

    private void setupPagination() {
        // Thiết lập callback: Khi trang đổi -> gọi hàm load dữ liệu
        paginationController.init(0, PAGE_SIZE, pageIndex -> {
            loadPageData(pageIndex, true);
        });
    }

    private void loadPageData(int pageIndex, boolean showOverlay) {
        String keyword = txtSearch.getText().trim();
        int statusId = (cbStatusFilter.getValue() == null) ? -1 : cbStatusFilter.getValue().getId();
        int categoryId = (cbCategoryFilter.getValue() == null) ? -1 : cbCategoryFilter.getValue().getId();
        StackPane overlay = showOverlay ? loadingOverlay : null;
        // Sử dụng method DISPLAY version - JOIN category & status, không cần gọi BUS lẻ
        TaskUtil.executeSecure(overlay, PermissionKey.PRODUCT_LIST_VIEW,
                () -> productService.filterProductsPagedForManageDisplay(keyword, categoryId, statusId, startPrice,
                        endPrice,
                        pageIndex,
                        PAGE_SIZE),
                result -> {
                    // Lấy dữ liệu ProductDisplayDTO đã được JOIN
                    PagedResponse<ProductDisplayDTO> res = result.getPagedData();

                    tblProduct.setItems(FXCollections.observableArrayList(res.getItems()));

                    // Cập nhật tổng số trang dựa trên COUNT(*) từ DB
                    int totalPages = (int) Math.ceil((double) res.getTotalItems() / PAGE_SIZE);
                    paginationController.setPageCount(totalPages > 0 ? totalPages : 1);

                    tblProduct.getSelectionModel().clearSelection();
                });
    }

    @Override
    public void setupListeners() {
        cbCategoryFilter.setOnAction(event -> handleCategoryFilterChange());
        cbStatusFilter.setOnAction(event -> handleStatusFilterChange());
        UiUtils.gI().applySearchDebounce(txtSearch, 500, () -> handleKeywordChange());
        txtStartPrice.textProperty().addListener((observable, oldValue, newValue) -> handlePriceChange());
        txtEndPrice.textProperty().addListener((observable, oldValue, newValue) -> handlePriceChange());

        refreshBtn.setOnAction(event -> {
            resetFilters();
            Stage currentStage = (Stage) refreshBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, AppMessages.GENERAL_REFRESH_SUCCESS);
        });

        addBtn.setOnAction(e -> handleAdd());
        btnExportExcel.setOnAction(e -> handleExportExcel());
        tblProduct.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                ProductDisplayDTO row = tblProduct.getSelectionModel().getSelectedItem();
                if (row != null) {
                    handleDetail(row);
                }
            }
        });
    }

    // =====================
    // 3️⃣ CRUD HANDLERS (Add/Edit/Detail/Delete)
    // =====================
    private void handleAdd() {
        ProductModalController modalController = new ModalBuilder<ProductModalController>("/GUI/ProductModal.fxml",
                ProductModalController.class)
                .setTitle("Thêm sản phẩm")
                .modeAdd()
                .open();
        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) addBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            loadPageData(paginationController.getCurrentPage(), false);
        }
    }

    private void handleEdit(ProductDisplayDTO product) {
        if (product == null) {
            NotificationUtils.showErrorAlert(AppMessages.PRODUCT_NO_SELECTION, AppMessages.DIALOG_TITLE);
            return;
        }
        selectedProduct = product;
        ProductModalController modalController = new ModalBuilder<ProductModalController>("/GUI/ProductModal.fxml",
                ProductModalController.class)
                .setTitle("Sửa sản phẩm")
                .modeEdit()
                .configure(c -> c.setProduct(product.getId()))
                .open();
        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) tblProduct.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            loadPageData(paginationController.getCurrentPage(), false);
        }
    }

    private void handleDetail(ProductDisplayDTO product) {
        if (product == null) {
            NotificationUtils.showErrorAlert(AppMessages.PRODUCT_NO_SELECTION, AppMessages.DIALOG_TITLE);
            return;
        }
        selectedProduct = product;
        new ModalBuilder<ProductModalController>("/GUI/ProductModal.fxml", ProductModalController.class)
                .setTitle("Xem chi tiết sản phẩm")
                .modeDetail()
                .configure(c -> c.setProduct(product.getId()))
                .open();
    }

    private void handleDelete(ProductDisplayDTO product) {
        ConfirmedAction.run(tblProduct, loadingOverlay, product,
                AppMessages.PRODUCT_NO_SELECTION, AppMessages.PRODUCT_DELETE_CONFIRM, PermissionKey.PRODUCT_DELETE,
                row -> productService.delete(row.getId()), () -> loadPageData(0, false));
    }

    private void handleExportExcel() {
        TaskUtil.executePublic(loadingOverlay,
                () -> com.legoshop.service.ExcelService.getInstance().exportProductListToExcel(),
                result -> {
                    Stage currentStage = (Stage) btnExportExcel.getScene().getWindow();
                    if (result.isSuccess()) {
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    // =====================
    // 4️⃣ FILTER HANDLERS
    // =====================
    private void handlePriceChange() {
        try {
            String startText = txtStartPrice.getText().trim();
            startPrice = startText.isEmpty() ? null : new BigDecimal(startText);

            String endText = txtEndPrice.getText().trim();
            endPrice = endText.isEmpty() ? null : new BigDecimal(endText);

            applyFilters();
        } catch (NumberFormatException e) {
        }
    }

    private void handleKeywordChange() {
        if (isResetting)
            return;

        String newKeyword = txtSearch.getText().trim();
        if (newKeyword.equals(keyword))
            return;

        keyword = newKeyword;
        applyFilters();
    }

    private void handleCategoryFilterChange() {
        categoryFilter = cbCategoryFilter.getValue();
        applyFilters();
    }

    private void handleStatusFilterChange() {
        statusFilter = cbStatusFilter.getValue();
        applyFilters();
    }

    // =====================
    // 5️⃣ INTERFACE METHODS
    // =====================
    @Override
    public void applyFilters() {
        if (paginationController.getCurrentPage() == 0) {
            loadPageData(0, true); // Trường hợp đang ở trang 0 rồi thì phải gọi thủ công
        } else {
            paginationController.setCurrentPage(0);
        }
    }

    @Override
    public void resetFilters() {
        isResetting = true;

        cbStatusFilter.getSelectionModel().selectFirst();
        cbCategoryFilter.getSelectionModel().selectFirst();
        txtSearch.clear();
        txtStartPrice.clear();
        txtEndPrice.clear();
        keyword = "";
        categoryFilter = null;
        statusFilter = null;
        startPrice = null;
        endPrice = null;

        applyFilters();

        javafx.application.Platform.runLater(() -> isResetting = false);
    }

    @Override
    public void hideButtonWithoutPermission() {
        SessionManagerService session = SessionManagerService.getInstance();
        boolean canView = session.hasPermission(PermissionKey.PRODUCT_LIST_VIEW);

        // Block entire view if no permission
        if (!canView) {
            mainContent.setVisible(false);
            mainContent.setManaged(false);
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
            return;
        }

        boolean canAdd = session.hasPermission(PermissionKey.PRODUCT_INSERT);
        canEditProduct = session.hasPermission(PermissionKey.PRODUCT_UPDATE);
        canDeleteProduct = session.hasPermission(PermissionKey.PRODUCT_DELETE);

        if (!canAdd)
            UiUtils.gI().setVisibleItem(addBtn);
    }

    // =====================
    // 6️⃣ UTILITY METHODS
    // =====================
    private boolean isNotSelectedProduct() {
        selectedProduct = tblProduct.getSelectionModel().getSelectedItem();
        return selectedProduct == null;
    }

    // public void importProductExcel(Stage stage) {
    // try {
    // ExcelService.getInstance().ImportSheet("products", stage);
    // applyFilters();
    // } catch (IOException e) {
    // e.printStackTrace();
    // }
    // }

}
