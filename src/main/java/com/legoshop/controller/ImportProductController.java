package com.legoshop.controller;

import com.legoshop.util.AppMessages;

import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.component.ProductCard;
import com.legoshop.ui.component.SearchField;
import com.legoshop.ui.component.SearchableDropdown;

import com.legoshop.service.CategoryService;
import com.legoshop.service.ImportService;
import com.legoshop.service.ProductService;
import com.legoshop.dto.*;
import com.legoshop.enums.PermissionKey;
import com.legoshop.controller.ScreenController;
import com.legoshop.security.SessionManagerService;
import com.legoshop.service.TemplateGeneratorService;
import com.legoshop.service.ExcelService;
import com.legoshop.ui.dialog.FileDialogUtils;
import com.legoshop.ui.dialog.ModalBuilder;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.validation.ValidationUtils;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.FileChooser;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.util.converter.IntegerStringConverter;

/**
 * Controller cho ImportProduct.fxml
 * Hiển thị danh sách sản phẩm có tồn kho > 0 với pagination
 * Hỗ trợ tìm kiếm theo tên + lọc theo thể loại
 */
public class ImportProductController implements ScreenController {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ImportProductController.class);

    // ==================== FILTER & SEARCH CONTROLS ====================
    @FXML
    private SearchField searchField;
    private TextField txtProductNameSearch;
    @FXML
    private ComboBox<CategoryDTO> cbCategoryFilter;
    @FXML
    private ComboBox<String> cbPriceSortOrder;
    @FXML
    private Button btnClearProduct;

    // ==================== DISPLAY CONTROLS ====================
    @FXML
    private GridPane gpShowProductWrapper;
    @FXML
    private StackPane loadingOverlay;
    @FXML
    private ScrollPane scrollPane;

    // ==================== TABLE COLUMNS ====================
    @FXML
    private TableView<TempDetailImportDTO> tbvDetailImportProduct;
    @FXML
    private TableColumn<TempDetailImportDTO, String> tlb_col_productId;
    @FXML
    private TableColumn<TempDetailImportDTO, String> tlb_col_productName;
    @FXML
    private TableColumn<TempDetailImportDTO, Integer> tlb_col_quantity;
    @FXML
    private TableColumn<TempDetailImportDTO, String> tlb_col_profitPercent;
    @FXML
    private TableColumn<TempDetailImportDTO, String> tlb_col_importPrice;
    @FXML
    private TableColumn<TempDetailImportDTO, String> tlb_col_totalPrice;

    // ==================== PAGINATION ====================
    @FXML
    private PaginationController paginationController;
    @FXML
    private ComboBox<String> cbStockFilter;
    @FXML
    private TextField txtMinPrice;
    @FXML
    private TextField txtMaxPrice;

    // ==================== BUTTONS ====================
    @FXML
    private Button btnExitImportingForm;
    @FXML
    private Button minimizeBtn;
    @FXML
    private Button closeBtn;
    @FXML
    private Button btnGetSupInfo;
    @FXML
    private Button btnAddSelected;
    @FXML
    private CheckBox cbSelectAll;
    @FXML
    private TextField txtBulkProfit;
    @FXML
    private TextField txtBulkImportPrice;
    @FXML
    private TextField txtBulkQuantity;
    @FXML
    private Button btnApplyBulkProfit;
    @FXML
    private Button btnApplyBulkPrice;
    @FXML
    private Button btnApplyBulkQty;
    private boolean syncingSelectAll = false;
    private final java.util.Map<String, ProductDisplayForImportDTO> selectedProductsMap = new java.util.LinkedHashMap<>();
    @FXML
    private Button btnImportListProductRemove;
    @FXML
    private Button btnImportListProductClear, btnSubmitImport;
    @FXML
    private Button btnImportFromExcel, btnDownloadTemplate;

    // ==================== LABELS & FIELDS ====================
    @FXML
    private TextField lbTotalImportPrice;

    // ==================== BUS INSTANCES ====================
    private ProductService productService;
    private CategoryService categoryService;
    private SessionManagerService session;
    private ImportService importService;
    private final int PAGE_SIZE = 12; // 3 cột x 3 hàng

    // ==================== FILTER STATE ====================
    private String keyword = "";
    private int selectedCategoryId = -1;
    private String priceOrder = ""; // "" = không sort, "ASC" = tăng, "DESC" = giảm
    private ValidationUtils validationUtils = ValidationUtils.getInstance();
    private boolean isResetting = false;

    // ==================== DETAIL DATA ====================
    private ObservableList<TempDetailImportDTO> detailImportList = FXCollections.observableArrayList();
    private SupplierForImportDTO selectedSupplier = null;
    private List<ProductDisplayForImportDTO> currentDisplayedProducts = new ArrayList<>();
    @FXML
    private TextField txtImportId, txtEmployeeFullName, txtSupplierName;

    // ==================== LIFECYCLE ====================
    @FXML
    public void initialize() {
        txtProductNameSearch = searchField.getTextField();
        productService = ProductService.getInstance();
        categoryService = CategoryService.getInstance();
        session = SessionManagerService.getInstance();
        importService = ImportService.getInstance();

        hideButtonWithoutPermission();

        updateImportId();
        txtEmployeeFullName.setText(session.getLoggedName());
        // Setup UI
        loadCategoryFilter();
        loadPriceSortFilter();
        loadTable();
        setupDetailTable();
        setupPagination();
        setupListeners();

        // Load initial data trang 0
        applyFilters();
    }

    private void updateImportId() {
        int nextId = importService.nextId();
        txtImportId.setText(String.valueOf(nextId));
    }

    /**
     * Load category combo box cho filter
     */
    private void loadCategoryFilter() {
        // Add "Tất cả thể loại" option
        CategoryDTO allCategories = new CategoryDTO();
        allCategories.setId(-1);
        allCategories.setName(AppMessages.text("ui.importproduct.all.category"));

        cbCategoryFilter.getItems().add(allCategories);
        cbCategoryFilter.getItems().addAll(categoryService.getAll());
        cbCategoryFilter.getSelectionModel().selectFirst();
        SearchableDropdown.attach(cbCategoryFilter, CategoryDTO::getName);
    }

    /**
     * Load price sort combo box cho filter
     */
    private void loadPriceSortFilter() {
        cbPriceSortOrder.getItems().addAll(
                AppMessages.text("ui.importproduct.no.sort"),
                AppMessages.text("ui.importproduct.price.ascending"),
                AppMessages.text("ui.importproduct.price.descending"),
                "Tồn kho tăng dần",
                "Tên A → Z");
        cbPriceSortOrder.getSelectionModel().selectFirst();

        if (cbStockFilter != null) {
            cbStockFilter.getItems().setAll("Tất cả", "Hết hàng (= 0)", "Sắp hết hàng (1 - 5)", "Còn hàng (> 0)");
            cbStockFilter.getSelectionModel().selectFirst();
        }
    }

    /**
     * Setup GridPane layout (3 cột)
     * Chỉ cấu hình cấu trúc, dữ liệu sẽ được đổ vào khi tải
     */
    public void loadTable() {
        gpShowProductWrapper.getChildren().clear();
    }

    /**
     * Setup TableView để hiển thị danh sách chi tiết sản phẩm nhập
     */
    private void setupDetailTable() {
        tlb_col_productId.setCellValueFactory(new PropertyValueFactory<>("productId"));
        tlb_col_productName.setCellValueFactory(new PropertyValueFactory<>("name"));
        UiUtils.gI().addTooltipToColumn(tlb_col_productName, 20); // Tooltip nếu tên dài hơn 20 ký tự
        // Setup editable quantity column
        tlb_col_quantity.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        tlb_col_quantity.setCellFactory(TextFieldTableCell.forTableColumn(new IntegerStringConverter()));
        tlb_col_quantity.setOnEditCommit(event -> {
            TempDetailImportDTO item = event.getRowValue();
            if (event.getNewValue() != null && event.getNewValue() > 0) {
                item.setQuantity(event.getNewValue());
                recalculateTotalPrice(item);
                tbvDetailImportProduct.refresh();
            }
        });

        // Setup editable profitPercent column
        tlb_col_profitPercent.setCellValueFactory(cellData -> new SimpleStringProperty(
                validationUtils.formatPercent(cellData.getValue().getProfitPercent())));
        tlb_col_profitPercent
                .setCellFactory(TextFieldTableCell.forTableColumn(new javafx.util.StringConverter<String>() {
                    @Override
                    public String toString(String value) {
                        return value;
                    }

                    @Override
                    public String fromString(String string) {
                        return string;
                    }
                }));
        tlb_col_profitPercent.setOnEditCommit(event -> {
            TempDetailImportDTO item = event.getRowValue();
            try {
                String input = event.getNewValue();
                String cleanInput = input.replace("%", "").trim();
                BigDecimal newPercent = new BigDecimal(cleanInput);

                if (newPercent.compareTo(BigDecimal.ZERO) >= 0 && newPercent.compareTo(new BigDecimal(1000)) <= 0) {
                    item.setProfitPercent(newPercent);
                    recalculateTotalPrice(item);
                    tbvDetailImportProduct.refresh();
                }
            } catch (NumberFormatException e) {
                tbvDetailImportProduct.refresh();
            }
        });

        // Setup import price column (editable)
        tlb_col_importPrice.setCellValueFactory(cellData -> new SimpleStringProperty(
                validationUtils.formatCurrency(cellData.getValue().getImportPrice())));
        tlb_col_importPrice.setCellFactory(TextFieldTableCell.forTableColumn(new javafx.util.StringConverter<String>() {
            @Override
            public String toString(String value) {
                return value;
            }

            @Override
            public String fromString(String string) {
                return string;
            }
        }));
        tlb_col_importPrice.setOnEditCommit(event -> {
            TempDetailImportDTO item = event.getRowValue();
            try {
                String input = event.getNewValue();
                String cleanInput = input.replaceAll("[^0-9.,]", "").replace(",", "").trim();
                BigDecimal newPrice = new BigDecimal(cleanInput);

                if (newPrice.compareTo(BigDecimal.ZERO) > 0) {
                    item.setImportPrice(newPrice);
                    recalculateTotalPrice(item);
                    tbvDetailImportProduct.refresh();
                }
            } catch (NumberFormatException e) {
                tbvDetailImportProduct.refresh();
            }
        });

        tlb_col_totalPrice.setCellValueFactory(cellData -> new SimpleStringProperty(
                validationUtils.formatCurrency(cellData.getValue().getTotalPrice())));

        tbvDetailImportProduct.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        tbvDetailImportProduct.setPlaceholder(new Label(AppMessages.text("ui.importproduct.no.product.in.purchase.order")));
        tbvDetailImportProduct.setEditable(true);
        tbvDetailImportProduct.setItems(detailImportList);
    }

    /**
     * Setup pagination controller
     */
    private void setupPagination() {
        paginationController.init(0, PAGE_SIZE, pageIndex -> {
            loadPageData(pageIndex, true);
        });
    }

    /**
     * Setup button & filter listeners
     */
    public void setupListeners() {
        cbCategoryFilter.setOnAction(event -> handleCategoryFilterChange());

        cbPriceSortOrder.setOnAction(event -> handlePriceSortChange());
        if (cbStockFilter != null) {
            cbStockFilter.setOnAction(event -> {
                if (!isResetting) applyFilters();
            });
        }
        if (txtMinPrice != null) {
            UiUtils.gI().applySearchDebounce(txtMinPrice, 500, () -> {
                if (!isResetting) applyFilters();
            });
        }
        if (txtMaxPrice != null) {
            UiUtils.gI().applySearchDebounce(txtMaxPrice, 500, () -> {
                if (!isResetting) applyFilters();
            });
        }

        UiUtils.gI().applySearchDebounce(txtProductNameSearch, 500, () -> handleKeywordChange());

        btnClearProduct.setOnAction(e -> {
            resetFilters();
            Stage currentStage = (Stage) btnClearProduct.getScene().getWindow();
            NotificationUtils.showToast(currentStage, AppMessages.text("import-product-controller.products.refresh"));
        });
        if (btnAddSelected != null) {
            btnAddSelected.setOnAction(e -> handleAddSelectedProducts());
        }
        if (cbSelectAll != null) {
            cbSelectAll.setOnAction(e -> handleSelectAllOnPage());
        }
        if (btnApplyBulkProfit != null) {
            btnApplyBulkProfit.setOnAction(e -> handleBulkAssignProfit());
        }
        if (btnApplyBulkPrice != null) {
            btnApplyBulkPrice.setOnAction(e -> handleBulkAssignImportPrice());
        }
        if (btnApplyBulkQty != null) {
            btnApplyBulkQty.setOnAction(e -> handleBulkAssignQuantity());
        }

        btnExitImportingForm.setOnAction(e -> {

            Stage stage = (Stage) btnExitImportingForm.getScene().getWindow();
            stage.close();
            UiUtils.gI().openStage1("/GUI/MainUI.fxml", "Lego Store");
        });
        if (minimizeBtn != null) {
            minimizeBtn.setOnAction(e -> {
                Stage stage = (Stage) minimizeBtn.getScene().getWindow();
                stage.setIconified(true);
            });
        }
        if (closeBtn != null) {
            closeBtn.setOnAction(e -> Platform.exit());
        }

        btnGetSupInfo.setOnAction(e -> openSupplierModalForSelection());

        btnImportListProductRemove.setOnAction(e -> handleRemoveSelectedItem());

        btnImportListProductClear.setOnAction(e -> handleClearAllData());
        btnSubmitImport.setOnAction(e -> confirmImport());
        btnImportFromExcel.setOnAction(e -> handleImportFromExcel());
        btnDownloadTemplate.setOnAction(e -> handleDownloadTemplate());
    }

    /**
     * Load data cho trang hiện tại
     * Gom lại tham số filter, gọi BUS, cập nhật GridPane
     */
    private void loadPageData(int pageIndex, boolean showOverlay) {
        StackPane overlay = showOverlay ? loadingOverlay : null;

        // Chạy task ngầm
        int pageSize = paginationController.getPageSize();
        BigDecimal minPrice = parseBigDecimalOrNull(txtMinPrice);
        BigDecimal maxPrice = parseBigDecimalOrNull(txtMaxPrice);
        int stockFilter = resolveStockFilter();
        TaskUtil.executeSecure(overlay, PermissionKey.PRODUCT_LIST_VIEW,
                () -> productService.filterProductsPagedForImport(keyword, selectedCategoryId, priceOrder,
                        minPrice, maxPrice, stockFilter, pageIndex, pageSize),
                result -> {
                    PagedResponse<ProductDisplayForImportDTO> res = result.getPagedData();
                    currentDisplayedProducts = res.getItems();
                    // Cập nhật GridPane with product cards
                    displayProductCards(currentDisplayedProducts);
                    syncSelectAllState();

                    // Cập nhật pagination
                    int totalPages = (int) Math.ceil((double) res.getTotalItems() / pageSize);
                    paginationController.setPageCount(totalPages > 0 ? totalPages : 1);
                });
    }

    /**
     * Display product cards trong GridPane
     * Mỗi card là VBox chứa: image, name, stock, price
     * GridPane có 3 cột, auto-wrap
     */
    private void displayProductCards(List<ProductDisplayForImportDTO> products) {
        gpShowProductWrapper.getChildren().clear();

        if (products.isEmpty()) {
            // Show empty state
            Label emptyLabel = new Label(AppMessages.text("ui.importproduct.not.found.product"));
            emptyLabel.setStyle("-fx-text-fill: #95a5a6; -fx-font-style: italic; -fx-font-size: 14;");
            gpShowProductWrapper.add(emptyLabel, 0, 0);
            return;
        }

        int row = 0, col = 0;
        for (ProductDisplayForImportDTO product : products) {
            ProductCard productCard = createProductCard(product);
            gpShowProductWrapper.add(productCard, col, row);

            // Move to next position (3 columns)
            col++;
            if (col >= 3) {
                col = 0;
                row++;
            }
        }
    }

    /**
     * Tạo reusable ProductCard cho sản phẩm nhập
     */
    private ProductCard createProductCard(ProductDisplayForImportDTO product) {
        String priceText = validationUtils.formatCurrency(product.getImportPrice()) + AppMessages.text("ui.importproduct.message");
        String productId = String.valueOf(product.getId());
        boolean isSelected = selectedProductsMap.containsKey(productId);
        return new ProductCard(
                productId,
                product.getName(),
                product.getImageUrl(),
                product.getStatusName(),
                product.getStatusDescription(),
                product.getStockQuantity(),
                priceText,
                isSelected,
                checked -> {
                    if (checked) {
                        selectedProductsMap.put(productId, product);
                    } else {
                        selectedProductsMap.remove(productId);
                    }
                    updateAddSelectedButton();
                },
                () -> handleProductCardClick(product));
    }

    private void updateAddSelectedButton() {
        if (btnAddSelected == null) {
            return;
        }
        int count = selectedProductsMap.size();
        boolean hasSelection = count > 0;
        btnAddSelected.setVisible(hasSelection);
        btnAddSelected.setManaged(hasSelection);
        btnAddSelected.setText("Thêm đã chọn (" + count + ")");
        syncSelectAllState();
    }

    private void syncSelectAllState() {
        if (cbSelectAll == null || syncingSelectAll) {
            return;
        }
        syncingSelectAll = true;
        boolean allOnPageSelected = currentDisplayedProducts != null && !currentDisplayedProducts.isEmpty()
                && currentDisplayedProducts.stream().allMatch(p -> selectedProductsMap.containsKey(String.valueOf(p.getId())));
        cbSelectAll.setSelected(allOnPageSelected);
        syncingSelectAll = false;
    }

    private void handleSelectAllOnPage() {
        if (cbSelectAll == null || syncingSelectAll || currentDisplayedProducts == null) {
            return;
        }
        boolean selectAll = cbSelectAll.isSelected();
        for (ProductDisplayForImportDTO p : currentDisplayedProducts) {
            String id = String.valueOf(p.getId());
            if (selectAll) {
                selectedProductsMap.put(id, p);
            } else {
                selectedProductsMap.remove(id);
            }
        }
        updateAddSelectedButton();
        displayProductCards(currentDisplayedProducts);
    }

    private void handleBulkAssignProfit() {
        if (detailImportList.isEmpty()) {
            NotificationUtils.showErrorAlert("Chưa có sản phẩm nào trong phiếu nhập.", AppMessages.DIALOG_TITLE);
            return;
        }
        try {
            BigDecimal profit = new BigDecimal(txtBulkProfit.getText().trim());
            if (profit.compareTo(BigDecimal.ZERO) < 0) {
                NotificationUtils.showErrorAlert("Lợi nhuận (%) phải >= 0.", AppMessages.DIALOG_TITLE);
                return;
            }
            for (TempDetailImportDTO item : detailImportList) {
                item.setProfitPercent(profit);
            }
            tbvDetailImportProduct.refresh();
            Stage currentStage = (Stage) tbvDetailImportProduct.getScene().getWindow();
            NotificationUtils.showToast(currentStage, "Đã gán LN " + profit.stripTrailingZeros().toPlainString() + "% cho " + detailImportList.size() + " sản phẩm.");
        } catch (Exception e) {
            NotificationUtils.showErrorAlert("Vui lòng nhập số hợp lệ cho Lợi nhuận (%).", AppMessages.DIALOG_TITLE);
        }
    }

    private void handleBulkAssignImportPrice() {
        if (detailImportList.isEmpty()) {
            NotificationUtils.showErrorAlert("Chưa có sản phẩm nào trong phiếu nhập.", AppMessages.DIALOG_TITLE);
            return;
        }
        try {
            BigDecimal price = new BigDecimal(txtBulkImportPrice.getText().trim());
            if (price.compareTo(BigDecimal.ZERO) <= 0) {
                NotificationUtils.showErrorAlert("Giá nhập phải lớn hơn 0.", AppMessages.DIALOG_TITLE);
                return;
            }
            for (TempDetailImportDTO item : detailImportList) {
                item.setImportPrice(price);
                recalculateTotalPrice(item);
            }
            tbvDetailImportProduct.refresh();
            updateTotalImportPrice();
            Stage currentStage = (Stage) tbvDetailImportProduct.getScene().getWindow();
            NotificationUtils.showToast(currentStage, "Đã gán giá nhập " + validationUtils.formatCurrency(price) + " đ cho " + detailImportList.size() + " sản phẩm.");
        } catch (Exception e) {
            NotificationUtils.showErrorAlert("Vui lòng nhập số hợp lệ cho Giá nhập.", AppMessages.DIALOG_TITLE);
        }
    }

    private void handleBulkAssignQuantity() {
        if (detailImportList.isEmpty()) {
            NotificationUtils.showErrorAlert("Chưa có sản phẩm nào trong phiếu nhập.", AppMessages.DIALOG_TITLE);
            return;
        }
        try {
            int qty = Integer.parseInt(txtBulkQuantity.getText().trim());
            if (qty <= 0) {
                NotificationUtils.showErrorAlert("Số lượng phải lớn hơn 0.", AppMessages.DIALOG_TITLE);
                return;
            }
            for (TempDetailImportDTO item : detailImportList) {
                item.setQuantity(qty);
                recalculateTotalPrice(item);
            }
            tbvDetailImportProduct.refresh();
            updateTotalImportPrice();
            Stage currentStage = (Stage) tbvDetailImportProduct.getScene().getWindow();
            NotificationUtils.showToast(currentStage, "Đã gán SL = " + qty + " cho " + detailImportList.size() + " sản phẩm.");
        } catch (Exception e) {
            NotificationUtils.showErrorAlert("Vui lòng nhập số nguyên dương cho Số lượng.", AppMessages.DIALOG_TITLE);
        }
    }

    private void handleAddSelectedProducts() {
        if (selectedProductsMap.isEmpty()) {
            return;
        }
        List<ProductDisplayForImportDTO> toAdd = new ArrayList<>(selectedProductsMap.values());
        for (ProductDisplayForImportDTO product : toAdd) {
            handleProductCardClick(product);
        }
        selectedProductsMap.clear();
        updateAddSelectedButton();
        displayProductCards(currentDisplayedProducts);
    }

    /**
     * Handle product card click
     * Add product to detail import list or increment quantity if already exists
     */
    private void handleProductCardClick(ProductDisplayForImportDTO product) {
        // Check if product already exists in the list
        for (TempDetailImportDTO item : detailImportList) {
            if (item.getProductId().equals(product.getId())) {
                // If exists, increment quantity
                item.setQuantity(item.getQuantity() + 1);
                recalculateTotalPrice(item);
                tbvDetailImportProduct.refresh();
                Stage currentStage = (Stage) btnClearProduct.getScene().getWindow();
                NotificationUtils.showToast(currentStage, AppMessages.text("import-product-controller.quantity.increase") + product.getName());
                return;
            }
        }

        // If not exists, create new
        TempDetailImportDTO newDetail = new TempDetailImportDTO(
                product.getId(),
                product.getName(),
                1, // Default quantity
                BigDecimal.ZERO, // Default profit percent
                product.getImportPrice(),
                product.getImportPrice() // Initial totalPrice = importPrice * 1
        );
        detailImportList.add(newDetail);

        // Update table and total price
        tbvDetailImportProduct.refresh();
        updateTotalImportPrice();

        Stage currentStage = (Stage) btnClearProduct.getScene().getWindow();
        NotificationUtils.showToast(currentStage, AppMessages.text("import-product-controller.add.label") + product.getName());
    }

    /**
     * Handle keyword change từ text field
     */
    private void handleKeywordChange() {
        // 1. Chặn nếu đang trong quá trình reset
        if (isResetting)
            return;

        String newKeyword = txtProductNameSearch.getText().trim();

        // 2. Chặn nếu keyword không thay đổi (tránh debounce trigger nhầm)
        if (newKeyword.equals(keyword))
            return;

        keyword = newKeyword;
        applyFilters();
    }

    /**
     * Handle category filter change từ combo box
     */
    private void handleCategoryFilterChange() {
        selectedCategoryId = (cbCategoryFilter.getValue() == null) ? -1 : cbCategoryFilter.getValue().getId();
        applyFilters();
    }

    /**
     * Handle price sort change từ combo box
     */
    private void handlePriceSortChange() {
        if (isResetting) return;
        String selected = cbPriceSortOrder.getValue();
        if (selected == null || selected.equals(AppMessages.text("ui.importproduct.no.sort"))) {
            priceOrder = "";
        } else if (selected.equals(AppMessages.text("ui.importproduct.price.ascending"))) {
            priceOrder = "ASC";
        } else if (selected.equals(AppMessages.text("ui.importproduct.price.descending"))) {
            priceOrder = "DESC";
        } else if ("Tồn kho tăng dần".equals(selected)) {
            priceOrder = "STOCK_ASC";
        } else if ("Tên A → Z".equals(selected)) {
            priceOrder = "NAME_ASC";
        }
        applyFilters();
    }

    /**
     * Apply filter logic - đồng bộ hóa với CategoryController pattern
     * Nếu đang ở trang 0 thì gọi loadPageData trực tiếp
     * Nếu không thì gọi setCurrentPage(0) để pagination tự trigger loadPageData
     */
    public void applyFilters() {
        if (paginationController.getCurrentPage() == 0) {
            loadPageData(0, true);
        } else {
            paginationController.setCurrentPage(0);
        }
    }

    /**
     * Reset filter & reload data
     */
    public void resetFilters() {
        isResetting = true; // Khóa handler

        txtProductNameSearch.clear();
        cbCategoryFilter.getSelectionModel().selectFirst();
        cbPriceSortOrder.getSelectionModel().selectFirst();
        if (cbStockFilter != null) cbStockFilter.getSelectionModel().selectFirst();
        if (txtMinPrice != null) txtMinPrice.clear();
        if (txtMaxPrice != null) txtMaxPrice.clear();

        keyword = "";
        selectedCategoryId = -1;
        priceOrder = "";
        selectedProductsMap.clear();
        updateAddSelectedButton();

        // Load dữ liệu trang 0 ngay lập tức
        loadPageData(0, true);
        paginationController.setCurrentPage(0);

        // Chỉ mở khóa sau khi các sự kiện UI đã ổn định
        javafx.application.Platform.runLater(() -> {
            isResetting = false;
        });
    }

    private BigDecimal parseBigDecimalOrNull(TextField tf) {
        if (tf == null || tf.getText() == null || tf.getText().trim().isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(tf.getText().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private int resolveStockFilter() {
        if (cbStockFilter == null || cbStockFilter.getValue() == null) {
            return 0;
        }
        return switch (cbStockFilter.getValue()) {
            case "Hết hàng (= 0)" -> 1;
            case "Sắp hết hàng (1 - 5)" -> 2;
            case "Còn hàng (> 0)" -> 3;
            default -> 0;
        };
    }

    /**
     * Recalculate totalPrice based on importPrice and quantity
     * Formula: totalPrice = importPrice * quantity
     * profitPercent được lưu riêng để tính selling price khi bán hàng
     */
    private void recalculateTotalPrice(TempDetailImportDTO item) {
        if (item == null)
            return;

        // totalPrice = giá nhập × số lượng
        BigDecimal totalPrice = item.getImportPrice().multiply(new BigDecimal(item.getQuantity()));

        item.setTotalPrice(totalPrice);
        updateTotalImportPrice();
    }

    /**
     * Handle remove selected item from detail import table
     * Xóa sản phẩm được chọn khỏi bảng chi tiết
     */
    private void handleRemoveSelectedItem() {
        TempDetailImportDTO selectedItem = tbvDetailImportProduct.getSelectionModel().getSelectedItem();

        if (selectedItem == null) {
            Stage currentStage = (Stage) btnImportListProductRemove.getScene().getWindow();
            NotificationUtils.showToast(currentStage, AppMessages.text("import-product-controller.product.selection-required"));
            return;
        }

        detailImportList.remove(selectedItem);
        tbvDetailImportProduct.refresh();
        updateTotalImportPrice();

        Stage currentStage = (Stage) btnImportListProductRemove.getScene().getWindow();
        NotificationUtils.showToast(currentStage, AppMessages.text("import-product-controller.delete.label") + selectedItem.getName());
    }

    /**
     * Update lbTotalImportPrice label with sum of all totalPrice in
     * detailImportList
     * Cập nhật tổng tiền nhập từ tất cả các chi tiết trong bảng
     */
    private void updateTotalImportPrice() {
        BigDecimal total = BigDecimal.ZERO;

        for (TempDetailImportDTO item : detailImportList) {
            if (item.getTotalPrice() != null) {
                total = total.add(item.getTotalPrice());
            }
        }

        lbTotalImportPrice.setText(validationUtils.formatCurrency(total) + AppMessages.text("ui.confirmimportmodal.currency"));
    }

    /**
     * Handle clear all data - delete all detail items and reset supplier
     * Xóa toàn bộ dữ liệu chi tiết nhập và reset nhà cung cấp
     */
    private void handleClearAllData() {
        detailImportList.clear();
        selectedSupplier = null;
        tbvDetailImportProduct.setItems(FXCollections.observableArrayList(detailImportList));
        updateTotalImportPrice();
        lbTotalImportPrice.setText(validationUtils.formatCurrency(BigDecimal.ZERO) + AppMessages.text("ui.confirmimportmodal.currency"));
        txtSupplierName.setText(AppMessages.text("ui.importproduct.select.supplier"));
        if (scrollPane != null) {
            scrollPane.setHvalue(0);
        }
        Stage currentStage = (Stage) btnImportListProductClear.getScene().getWindow();
        NotificationUtils.showToast(currentStage, AppMessages.text("import-product-controller.rows.clear.success"));
    }

    /**
     * Get the selected supplier
     * 
     * @return SupplierDTO hoặc null nếu chưa chọn
     */
    /**
     * Get selected supplier (restricted DTO with only id, name, phone, address)
     */
    public SupplierForImportDTO getSelectedSupplier() {
        return selectedSupplier;
    }

    /**
     * Set the selected supplier
     * 
     * @param supplier SupplierDTO được chọn
     */
    /**
     * Set selected supplier (restricted DTO with only id, name, phone, address)
     */
    public void setSelectedSupplier(SupplierForImportDTO supplier) {
        this.selectedSupplier = supplier;
    }

    /**
     * Get the detail import list for saving
     * 
     * @return ObservableList<TempDetailImportDTO>
     */
    public ObservableList<TempDetailImportDTO> getDetailImportList() {
        return detailImportList;
    }

    /**
     * Open supplier selection modal (lazy loading - data only loads on search)
     * Mở modal chọn nhà cung cấp (lazy loading - chỉ tải dữ liệu khi tìm kiếm)
     */
    private void openSupplierModalForSelection() {
        SupForImportModalController modalController = new ModalBuilder<SupForImportModalController>(
                "/GUI/SupForImportModal.fxml", SupForImportModalController.class)
                .setTitle(AppMessages.text("ui.importproduct.select.supplier.2"))
                .open();

        if (modalController != null && modalController.getSelectedSupplier() != null) {
            setSelectedSupplier(modalController.getSelectedSupplier());
            Stage currentStage = (Stage) btnGetSupInfo.getScene().getWindow();
            txtSupplierName.setText(AppMessages.text("ui.confirmsellingmodal.id") + selectedSupplier.getId() + " - " + selectedSupplier.getName());
            NotificationUtils.showToast(currentStage, AppMessages.text("import-product-controller.supplier.label") + selectedSupplier.getName());
        }
    }

    private void confirmImport() {
        if (!validateImportData()) {
            return;
        }

        ConfirmImportModalController modalController = new ModalBuilder<ConfirmImportModalController>(
                "/GUI/ConfirmImportModal.fxml", ConfirmImportModalController.class)
                .setTitle(AppMessages.text("ui.importproduct.confirm.purchase"))
                .configure(e -> e.setConfirmData(selectedSupplier, new ArrayList<>(detailImportList)))
                .open();

        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) btnSubmitImport.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            handleClearAllData();
            applyFilters();
            updateImportId();
        }
    }

    /**
     * Kiểm tra tính hợp lệ của dữ liệu trước khi xác nhận nhập hàng
     * 
     * @return true nếu dữ liệu hợp lệ, false nếu có lỗi
     */
    private boolean validateImportData() {
        // 1. Kiểm tra Nhà cung cấp
        if (selectedSupplier == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("import-product-controller.supplier.selection-required"), AppMessages.text("import-product-controller.information.missing"));
            return false;
        }

        // 2. Kiểm tra danh sách sản phẩm nhập
        if (detailImportList.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("import-product-controller.products.empty"), AppMessages.text("import-product-controller.information.missing"));
            return false;
        }

        // 3. Kiểm tra chi tiết từng sản phẩm
        for (TempDetailImportDTO item : detailImportList) {
            // Kiểm tra Số lượng (Phải > 0)
            if (item.getQuantity() <= 0) {
                NotificationUtils.showErrorAlert(
                        AppMessages.text("import-product-controller.product.name.prefix") + item.getName() + AppMessages.text("import-product-controller.quantity.invalid"), AppMessages.text("import-product-controller.data.error"));
                return false;
            }

            // Kiểm tra Giá nhập (Phải > 0)
            if (item.getImportPrice() == null || item.getImportPrice().compareTo(BigDecimal.ZERO) <= 0) {
                NotificationUtils.showErrorAlert(AppMessages.text("import-product-controller.product.name.prefix") + item.getName() + AppMessages.text("import-product-controller.purchase-price.invalid"),
                        AppMessages.text("import-product-controller.data.error"));
                return false;
            }

            // Kiểm tra Lợi nhuận (Thường là >= 0, vì có thể bán hòa vốn nhưng không nên âm)
            if (item.getProfitPercent() == null || item.getProfitPercent().compareTo(BigDecimal.ZERO) < 0) {
                NotificationUtils.showErrorAlert(
                        AppMessages.text("import-product-controller.product.name.prefix") + item.getName() + AppMessages.text("import-product-controller.margin.invalid"), AppMessages.text("import-product-controller.data.error"));
                return false;
            }
        }

        return true;
    }

    /**
     * Handle importing from Excel file
     * Open file chooser, read Excel, validate data, populate detailImportList
     * Validation:
     * - Check duplicate productId (nhiều hơn 1 dòng cùng productId)
     * - Check productId có khớp với điều kiện nhập (phải có trong danh sách sản
     * phẩm hợp lệ)
     * - Báo lỗi chi tiết dòng nào
     */
    private void handleImportFromExcel() {
        try {
            // Open file chooser
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle(AppMessages.text("ui.importproduct.select.excel.purchase"));
            fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("File Excel (*.xlsx)", "*.xlsx"));

            Stage stage = (Stage) btnImportFromExcel.getScene().getWindow();
            File selectedFile = fileChooser.showOpenDialog(stage);

            if (selectedFile == null) {
                return; // User cancelled
            }

            // Read Excel data
            ExcelService excelService = ExcelService.getInstance();
            List<TempDetailImportDTO> importedData = excelService.readImportDataFromExcel(selectedFile);

            if (importedData == null || importedData.isEmpty()) {
                NotificationUtils.showErrorAlert(AppMessages.text("import-product-controller.workbook.no-valid-data"), AppMessages.text("excel-file-handler.error.title"));
                return;
            }

            // Validate imported data using ImportService
            BUSResult validationResult = importService.validateImportData(importedData);

            if (!validationResult.isSuccess()) {
                // Show validation errors
                NotificationUtils.showErrorAlert(validationResult.getMessage(), AppMessages.text("import-product-controller.import-data.error"));
                return;
            }

            // Recalculate totalPrice for all imported items based on profit percent
            for (TempDetailImportDTO item : importedData) {
                recalculateTotalPrice(item);
            }

            // Ask user if they want to append or replace current data
            boolean append = UiUtils.gI().showConfirmAlert(
                    AppMessages.text("import-product-controller.rows.append.confirmation") +
                            AppMessages.text("import-product-controller.rows.append-or-replace"),
                    AppMessages.text("import-product-controller.import.confirmation"));

            if (!append) {
                // Clear current list
                detailImportList.clear();
            }

            // Add imported data to list
            detailImportList.addAll(importedData);
            tbvDetailImportProduct.setItems(FXCollections.observableArrayList(detailImportList));

            updateTotalImportPrice();

            Stage currentStage = (Stage) btnImportFromExcel.getScene().getWindow();
            NotificationUtils.showToast(currentStage,
                    AppMessages.text("import-product-controller.import.success") + importedData.size() + AppMessages.text("import-product-controller.import.count.suffix"));

        } catch (IOException e) {
            NotificationUtils.showErrorAlert(AppMessages.text("import-product-controller.workbook.read.failed") + e.getMessage(), AppMessages.text("excel-file-handler.error.title"));
            System.err.println("Error reading Excel: " + e.getMessage());
            log.error("Operation failed", e);
        } catch (Exception e) {
            NotificationUtils.showErrorAlert(AppMessages.text("import-product-controller.error.prefix") + e.getMessage(), AppMessages.text("excel-file-handler.error.title"));
            System.err.println("Error importing from Excel: " + e.getMessage());
            log.error("Operation failed", e);
        }
    }

    /**
     * Handle download import template
     * Generate and download Excel template file with sample data
     */
    private void handleDownloadTemplate() {
        Stage currentStage = (Stage) btnDownloadTemplate.getScene().getWindow();
        File targetFile = FileDialogUtils.chooseSaveExcel(
                currentStage, AppMessages.text("ui.importproduct.save.template.purchase"), "MauNhapHang.xlsx");
        if (targetFile == null) {
            return;
        }
        TaskUtil.executePublic(loadingOverlay,
                () -> TemplateGeneratorService.getInstance().generateImportTemplate(targetFile),
                result -> {
                    if (result.isSuccess()) {
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.text("excel-file-handler.error.title"));
                    }
                });
    }

    @Override
    public void hideButtonWithoutPermission() {
        if (!session.hasPermission(PermissionKey.IMPORT_INSERT)) {
            btnSubmitImport.setDisable(true);
            btnGetSupInfo.setDisable(true);
            btnImportFromExcel.setDisable(true);
            NotificationUtils.showErrorAlert(AppMessages.text("import-product-controller.access.denied"), AppMessages.text("import-product-controller.permission.error"));
        }
    }
}
