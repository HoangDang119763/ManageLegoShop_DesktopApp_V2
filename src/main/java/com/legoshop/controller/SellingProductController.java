package com.legoshop.controller;

import com.legoshop.util.AppMessages;

import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.component.ProductCard;
import com.legoshop.ui.component.SearchField;
import com.legoshop.ui.component.SearchableDropdown;

import com.legoshop.service.*;
import com.legoshop.dto.*;
import com.legoshop.service.PrintService;
import com.legoshop.security.SessionManagerService;
import com.legoshop.ui.dialog.FileDialogUtils;
import com.legoshop.ui.dialog.ModalBuilder;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.validation.ValidationUtils;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import lombok.Setter;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public class SellingProductController {
    // ==================== BUS INSTANCES ====================
    private ProductService productService;
    private CategoryService categoryService;
    private SessionManagerService session;
    private InvoiceService invoiceService;
    private final int PAGE_SIZE = 12; // 3 columns x 4 rows

    // ==================== FILTER STATE ====================
    private String keyword = "";
    private int selectedCategoryId = -1;
    private String priceOrder = ""; // "" = no sort, "ASC" = low to high, "DESC" = high to low
    private ValidationUtils validationUtils = ValidationUtils.getInstance();
    private boolean isResetting = false;

    // ==================== DETAIL DATA ====================
    private ObservableList<TempDetailInvoiceDTO> detailInvoiceList = FXCollections.observableArrayList();

    // ==================== DISCOUNT DATA ====================
    @Setter
    private CustomerForInvoiceDTO selectedCustomer = null;
    @Setter
    private DiscountForInvoiceDTO selectedDiscount = null;
    private ArrayList<DetailDiscountDTO> selectedDetailDiscountList = new java.util.ArrayList<>();
    private DetailDiscountDTO selectedDetailDiscount = null;
    private BigDecimal totalPriceInvoice = BigDecimal.ZERO;
    private BigDecimal discountPrice = BigDecimal.ZERO;
    private BigDecimal finalTotalPriceInvoice = BigDecimal.ZERO;

    // ==================== FXML COMPONENTS ====================
    @FXML
    private TextField txtInvoiceId;
    @FXML
    private TextField txtEmployeeId, txtCodeDiscount;
    @FXML
    private TextField txtEmployeeFullName;
    @FXML
    private TextField txtCustomerName;
    @FXML
    private GridPane gpShowProductWrapper;
    @FXML
    private SearchField searchField;
    private TextField txtProductNameSearch;
    @FXML
    private TextField lbTotalInvoicePrice, lbDiscountPrice;
    @FXML
    private TextField lbFinalTotalInvoicePrice;
    @FXML
    private ComboBox<CategoryDTO> cbCategoryFilter;
    @FXML
    private ComboBox<String> cbPriceSortOrder;
    @FXML
    private TableView<TempDetailInvoiceDTO> tbvDetailInvoiceProduct;
    @FXML
    private TableColumn<TempDetailInvoiceDTO, String> tlb_col_index;
    @FXML
    private TableColumn<TempDetailInvoiceDTO, String> tlb_col_productName;
    @FXML
    private TableColumn<TempDetailInvoiceDTO, String> tlb_col_quantity;
    @FXML
    private TableColumn<TempDetailInvoiceDTO, String> tlb_col_price;
    @FXML
    private TableColumn<TempDetailInvoiceDTO, String> tlb_col_totalPrice;
    @FXML
    private Button btnExitSellingForm;
    @FXML
    private Button minimizeBtn;
    @FXML
    private Button closeBtn;
    @FXML
    private Button btnGetCusInfo;
    @FXML
    private Button btnGetDiscount;
    @FXML
    private Button btnInvoiceListProductRemove;
    @FXML
    private Button btnInvoiceListProductClear;
    @FXML
    private Button btnSubmitInvoice;
    @FXML
    private Button btnClearProduct;
    @FXML
    private Button btnAddSelected;
    @FXML
    private CheckBox cbSelectAll;
    private boolean syncingSelectAll = false;
    private final java.util.Map<String, ProductDisplayForSellingDTO> selectedProductsMap = new java.util.LinkedHashMap<>();
    private List<ProductDisplayForSellingDTO> currentDisplayedProducts = new ArrayList<>();
    @FXML
    private StackPane loadingOverlay;
    @FXML
    private PaginationController paginationController;
    @FXML
    private ComboBox<String> cbStockFilter;
    @FXML
    private TextField txtMinPrice;
    @FXML
    private TextField txtMaxPrice;
    @FXML
    private ScrollPane scrollPane;

    // ==================== LIFECYCLE ====================
    @FXML
    public void initialize() {
        txtProductNameSearch = searchField.getTextField();
        productService = ProductService.getInstance();
        categoryService = CategoryService.getInstance();
        session = SessionManagerService.getInstance();
        invoiceService = InvoiceService.getInstance();

        updateInvoiceId();
        txtEmployeeFullName.setText(session.getLoggedName());
        txtEmployeeFullName.setText(EmployeeService.getInstance().getById(session.employeeLoginId()).getFullName());

        // Setup UI
        loadCategoryFilter();
        loadPriceSortFilter();
        loadTable();
        setupDetailTable();
        setupPagination();
        setupListeners();

        // Load initial data page 0
        applyFilters();
    }

    private void updateInvoiceId() {
        int nextId = invoiceService.nextId();
        txtInvoiceId.setText(String.valueOf(nextId));
    }

    /**
     * Load category combo box for filter
     */
    private void loadCategoryFilter() {
        CategoryDTO allCategories = new CategoryDTO();
        allCategories.setId(-1);
        allCategories.setName(AppMessages.text("ui.importproduct.all.category"));

        cbCategoryFilter.getItems().add(allCategories);
        cbCategoryFilter.getItems().addAll(categoryService.getAll());
        cbCategoryFilter.getSelectionModel().selectFirst();
        SearchableDropdown.attach(cbCategoryFilter, CategoryDTO::getName);
    }

    /**
     * Load price sort combo box for filter
     */
    private void loadPriceSortFilter() {
        cbPriceSortOrder.getItems().addAll(
                AppMessages.text("ui.importproduct.no.sort"),
                AppMessages.text("ui.importproduct.price.ascending"),
                AppMessages.text("ui.importproduct.price.descending"),
                "Tồn kho giảm dần",
                "Tên A → Z");
        cbPriceSortOrder.getSelectionModel().selectFirst();

        if (cbStockFilter != null) {
            cbStockFilter.getItems().setAll("Tất cả (Đang bán)", "Sắp hết hàng (1 - 5)", "Còn nhiều (> 5)");
            cbStockFilter.getSelectionModel().selectFirst();
        }
    }

    /**
     * Setup GridPane layout (3 columns)
     */
    public void loadTable() {
        gpShowProductWrapper.getChildren().clear();
    }

    /**
     * Setup TableView to display invoice detail product list
     */
    private void setupDetailTable() {
        tlb_col_index.setCellValueFactory(new PropertyValueFactory<>("productId"));
        tlb_col_productName.setCellValueFactory(new PropertyValueFactory<>("name"));
        tlb_col_quantity.setCellValueFactory(
                cellData -> new SimpleStringProperty(String.valueOf(cellData.getValue().getQuantity())));

        tlb_col_quantity.setCellFactory(TextFieldTableCell.forTableColumn(new javafx.util.StringConverter<String>() {
            @Override
            public String toString(String object) {
                return object != null ? object : "";
            }

            @Override
            public String fromString(String string) {
                return string;
            }
        }));

        tlb_col_quantity.setOnEditCommit(event -> {
            TempDetailInvoiceDTO item = event.getRowValue();
            String newValue = event.getNewValue();

            try {
                int quantity = Integer.parseInt(newValue.trim());
                if (quantity < 1) {
                    NotificationUtils.showErrorAlert(AppMessages.text("selling-product-controller.quantity.minimum.invalid"), AppMessages.text("dialog.title"));
                    tbvDetailInvoiceProduct.refresh();
                    return;
                }
                if (quantity > item.getStockQuantity()) {
                    NotificationUtils.showErrorAlert(
                            AppMessages.text("selling-product-controller.quantity.maximum.prefix") + item.getStockQuantity() + AppMessages.text("selling-product-controller.stock.available.suffix"), AppMessages.text("dialog.title"));
                    tbvDetailInvoiceProduct.refresh();
                    return;
                }
                item.setQuantity(quantity);
                recalculateTotalPrice(item);
                tbvDetailInvoiceProduct.refresh();
            } catch (NumberFormatException e) {
                NotificationUtils.showErrorAlert(AppMessages.text("selling-product-controller.number.invalid"), AppMessages.text("dialog.title"));
                tbvDetailInvoiceProduct.refresh();
            }
        });
        tlb_col_price.setCellValueFactory(
                cellData -> new SimpleStringProperty(
                        validationUtils.formatCurrency(cellData.getValue().getSellingPrice())));
        tlb_col_totalPrice.setCellValueFactory(cellData -> new SimpleStringProperty(
                validationUtils.formatCurrency(cellData.getValue().getTotalPrice())));

        tbvDetailInvoiceProduct.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        tbvDetailInvoiceProduct.setPlaceholder(new Label(AppMessages.text("ui.sellingproduct.no.product.in.invoice")));
        tbvDetailInvoiceProduct.setEditable(true);
        tbvDetailInvoiceProduct.setItems(detailInvoiceList);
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

        btnExitSellingForm.setOnAction(e -> {
            UiUtils.gI().openStage(
                    "/GUI/NavigatePermission.fxml",
                    AppMessages.text("ui.hrmain.list"));
            if (btnExitSellingForm.getScene() != null && btnExitSellingForm.getScene().getWindow() != null) {
                Stage stage = (Stage) btnExitSellingForm.getScene().getWindow();
                stage.close();
            }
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

        btnGetCusInfo.setOnAction(e -> onMouseClickedShowCustomerContainer());
        btnInvoiceListProductRemove.setOnAction(e -> handleRemoveSelectedItem());
        btnInvoiceListProductClear.setOnAction(e -> handleClearAllData());
        btnGetDiscount.setOnAction(e -> onMouseClickedShowDiscountContainer());
        btnSubmitInvoice.setOnAction(e -> handleInvoice());
    }

    /**
     * Load data for current page
     */
    private void loadPageData(int pageIndex, boolean showOverlay) {
        StackPane overlay = showOverlay ? loadingOverlay : null;

        int pageSize = paginationController.getPageSize();
        BigDecimal minPrice = parseBigDecimalOrNull(txtMinPrice);
        BigDecimal maxPrice = parseBigDecimalOrNull(txtMaxPrice);
        int stockLevel = resolveStockLevel();
        TaskUtil.executePublic(overlay,
                () -> productService.filterProductsPagedForSelling(keyword, selectedCategoryId, priceOrder,
                        minPrice, maxPrice, stockLevel, pageIndex, pageSize),
                result -> {
                    PagedResponse<ProductDisplayForSellingDTO> res = result.getPagedData();
                    currentDisplayedProducts = res.getItems() != null ? res.getItems() : new ArrayList<>();
                    displayProductCards(currentDisplayedProducts);
                    syncSelectAllState();
                    int totalPages = (int) Math.ceil((double) res.getTotalItems() / pageSize);
                    paginationController.setPageCount(totalPages > 0 ? totalPages : 1);
                });
    }

    /**
     * Display product cards in GridPane
     */
    private void displayProductCards(List<ProductDisplayForSellingDTO> products) {
        gpShowProductWrapper.getChildren().clear();

        if (products.isEmpty()) {
            Label emptyLabel = new Label(AppMessages.text("ui.importproduct.not.found.product"));
            emptyLabel.setStyle("-fx-text-fill: #95a5a6; -fx-font-style: italic; -fx-font-size: 14;");
            gpShowProductWrapper.add(emptyLabel, 0, 0);
            return;
        }

        int row = 0, col = 0;
        for (ProductDisplayForSellingDTO product : products) {
            ProductCard productCard = createProductCard(product);
            gpShowProductWrapper.add(productCard, col, row);
            col++;
            if (col >= 3) {
                col = 0;
                row++;
            }
        }
    }

    /**
     * Create reusable ProductCard for a product
     */
    private ProductCard createProductCard(ProductDisplayForSellingDTO product) {
        String priceText = validationUtils.formatCurrency(product.getSellingPrice()) + AppMessages.text("ui.importproduct.message");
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
        boolean allOnPageSelected = !currentDisplayedProducts.isEmpty()
                && currentDisplayedProducts.stream().allMatch(p -> selectedProductsMap.containsKey(String.valueOf(p.getId())));
        cbSelectAll.setSelected(allOnPageSelected);
        syncingSelectAll = false;
    }

    private void handleSelectAllOnPage() {
        if (cbSelectAll == null || syncingSelectAll) {
            return;
        }
        boolean selectAll = cbSelectAll.isSelected();
        for (ProductDisplayForSellingDTO p : currentDisplayedProducts) {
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

    private void handleAddSelectedProducts() {
        if (selectedProductsMap.isEmpty()) {
            return;
        }
        List<ProductDisplayForSellingDTO> toAdd = new ArrayList<>(selectedProductsMap.values());
        for (ProductDisplayForSellingDTO product : toAdd) {
            handleProductCardClick(product);
        }
        selectedProductsMap.clear();
        updateAddSelectedButton();
        displayProductCards(currentDisplayedProducts);
    }

    /**
     * Handle product card click - add to invoice
     */
    private void handleProductCardClick(ProductDisplayForSellingDTO product) {
        for (TempDetailInvoiceDTO item : detailInvoiceList) {
            if (item.getProductId().equals(product.getId())) {
                if (item.getQuantity() >= item.getStockQuantity()) {
                    Stage currentStage = (Stage) btnClearProduct.getScene().getWindow();
                    NotificationUtils.showToast(currentStage, AppMessages.text("selling-product-controller.stock.unavailable") + product.getName());
                    return;
                }
                item.setQuantity(item.getQuantity() + 1);
                recalculateTotalPrice(item);
                tbvDetailInvoiceProduct.refresh();
                Stage currentStage = (Stage) btnClearProduct.getScene().getWindow();
                NotificationUtils.showToast(currentStage, AppMessages.text("import-product-controller.quantity.increase") + product.getName());
                return;
            }
        }

        TempDetailInvoiceDTO newDetail = new TempDetailInvoiceDTO(
                product.getId(),
                product.getName(),
                1,
                product.getStockQuantity(),
                product.getSellingPrice(),
                product.getSellingPrice());
        detailInvoiceList.add(newDetail);
        tbvDetailInvoiceProduct.refresh();
        updateInvoiceTotals();

        Stage currentStage = (Stage) btnClearProduct.getScene().getWindow();
        NotificationUtils.showToast(currentStage, AppMessages.text("import-product-controller.add.label") + product.getName());
    }

    /**
     * Handle keyword change
     */
    private void handleKeywordChange() {
        if (isResetting)
            return;
        String newKeyword = txtProductNameSearch.getText().trim();
        if (newKeyword.equals(keyword))
            return;
        keyword = newKeyword;
        applyFilters();
    }

    /**
     * Handle category filter change
     */
    private void handleCategoryFilterChange() {
        selectedCategoryId = (cbCategoryFilter.getValue() == null) ? -1 : cbCategoryFilter.getValue().getId();
        applyFilters();
    }

    /**
     * Handle price sort change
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
        } else if ("Tồn kho giảm dần".equals(selected)) {
            priceOrder = "STOCK_DESC";
        } else if ("Tên A → Z".equals(selected)) {
            priceOrder = "NAME_ASC";
        }
        applyFilters();
    }

    /**
     * Apply filters
     */
    public void applyFilters() {
        if (paginationController.getCurrentPage() == 0) {
            loadPageData(0, true);
        } else {
            paginationController.setCurrentPage(0);
        }
    }

    /**
     * Reset filters & reload data
     */
    public void resetFilters() {
        isResetting = true;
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
        loadPageData(0, true);
        paginationController.setCurrentPage(0);

        Platform.runLater(() -> isResetting = false);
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

    private int resolveStockLevel() {
        if (cbStockFilter == null || cbStockFilter.getValue() == null) {
            return 0;
        }
        return switch (cbStockFilter.getValue()) {
            case "Sắp hết hàng (1 - 5)" -> 1;
            case "Còn nhiều (> 5)" -> 2;
            default -> 0;
        };
    }

    /**
     * Recalculate totalPrice
     */
    private void recalculateTotalPrice(TempDetailInvoiceDTO item) {
        if (item == null)
            return;
        BigDecimal totalPrice = item.getSellingPrice().multiply(new BigDecimal(item.getQuantity()));
        item.setTotalPrice(totalPrice);
        updateInvoiceTotals();
    }

    /**
     * Handle remove selected item
     */
    private void handleRemoveSelectedItem() {
        TempDetailInvoiceDTO selectedItem = tbvDetailInvoiceProduct.getSelectionModel().getSelectedItem();
        if (selectedItem == null) {
            Stage currentStage = (Stage) btnInvoiceListProductRemove.getScene().getWindow();
            NotificationUtils.showToast(currentStage, AppMessages.text("import-product-controller.product.selection-required"));
            return;
        }
        detailInvoiceList.remove(selectedItem);
        tbvDetailInvoiceProduct.refresh();
        updateInvoiceTotals();
        Stage currentStage = (Stage) btnInvoiceListProductRemove.getScene().getWindow();
        NotificationUtils.showToast(currentStage, AppMessages.text("import-product-controller.delete.label") + selectedItem.getName());
    }

    /**
     * Handle clear all data
     */
    private void handleClearAllData() {
        detailInvoiceList.clear();
        selectedCustomer = null;
        selectedDiscount = null;
        selectedDetailDiscountList.clear();
        discountPrice = BigDecimal.ZERO;
        tbvDetailInvoiceProduct.refresh();
        txtCustomerName.setText(AppMessages.text("ui.sellingproduct.select"));
        txtCodeDiscount.setText(AppMessages.text("ui.sellingproduct.select.promotion"));
        updateInvoiceTotals();
        if (scrollPane != null) {
            scrollPane.setHvalue(0);
        }
        Stage currentStage = (Stage) btnInvoiceListProductClear.getScene().getWindow();
        NotificationUtils.showToast(currentStage, AppMessages.text("selling-product-controller.rows.clear.success"));
    }

    /**
     * Update invoice totals with discount calculation
     */
    private void updateInvoiceTotals() {
        BigDecimal subtotal = BigDecimal.ZERO;
        for (TempDetailInvoiceDTO item : detailInvoiceList) {
            if (item.getTotalPrice() != null) {
                subtotal = subtotal.add(item.getTotalPrice());
            }
        }
        totalPriceInvoice = subtotal;
        if (selectedDiscount != null && selectedDetailDiscountList != null) {
            setDiscountPrice();
        } else {
            discountPrice = BigDecimal.ZERO;
        }
        finalTotalPriceInvoice = totalPriceInvoice.subtract(discountPrice);
        lbTotalInvoicePrice.setText(validationUtils.formatCurrency(totalPriceInvoice) + AppMessages.text("ui.confirmimportmodal.currency"));
        lbDiscountPrice.setText(validationUtils.formatCurrency(discountPrice) + AppMessages.text("ui.confirmimportmodal.currency"));
        lbFinalTotalInvoicePrice.setText(validationUtils.formatCurrency(finalTotalPriceInvoice) + AppMessages.text("ui.confirmimportmodal.currency"));
    }

    /**
     * Open customer selection modal
     */
    private void onMouseClickedShowCustomerContainer() {
        CusForSellingModalController modalController = UiUtils.gI().openStageWithController(
                "/GUI/CusForSellingModal.fxml", null, AppMessages.text("ui.sellingproduct.list.customer"));
        if (modalController != null && modalController.getSelectedCustomer() != null) {
            setSelectedCustomer(modalController.getSelectedCustomer());
            Stage currentStage = (Stage) btnGetCusInfo.getScene().getWindow();
            txtCustomerName.setText(AppMessages.text("ui.confirmsellingmodal.id") + selectedCustomer.getId() + " - " + selectedCustomer.getFullName());
            NotificationUtils.showToast(currentStage, AppMessages.text("selling-product-controller.customer.label") + selectedCustomer.getFullName());
        }
    }

    /**
     * Open discount selection modal
     */
    private void onMouseClickedShowDiscountContainer() {
        DiscountForSellingModalController modalController = UiUtils.gI().openStageWithController(
                "/GUI/DiscountForSellingModal.fxml",
                discountForSellingModalController -> discountForSellingModalController.setPrice(totalPriceInvoice),
                AppMessages.text("ui.sellingproduct.list.promotion"));
        if (modalController != null && modalController.getSelectedDiscount() != null
                && modalController.isSelectSuccess()) {
            setSelectedDiscount(modalController.getSelectedDiscount());
            selectedDetailDiscountList = selectedDiscount.getDetailDiscountList();
            setDiscountPrice();
            updateInvoiceTotals();
            Stage currentStage = (Stage) btnGetDiscount.getScene().getWindow();
            NotificationUtils.showToast(currentStage, AppMessages.text("selling-product-controller.discount.label") + selectedDiscount.getCode());
        }
    }

    /**
     * Calculate discount price based on selected tier
     */
    private void setDiscountPrice() {
        int length = selectedDetailDiscountList.size();
        for (int i = length - 1; i >= 0; i--) {
            if (totalPriceInvoice.compareTo(selectedDetailDiscountList.get(i).getTotalPriceInvoice()) >= 0) {
                if (selectedDiscount.getType() == 0) {
                    discountPrice = totalPriceInvoice.multiply(
                            selectedDetailDiscountList.get(i).getDiscountAmount()
                                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
                } else {
                    discountPrice = selectedDetailDiscountList.get(i).getDiscountAmount();
                }
                selectedDetailDiscount = new DetailDiscountDTO(selectedDetailDiscountList.get(i));
                txtCodeDiscount.setText(AppMessages.text("ui.confirmsellingmodal.code") + selectedDiscount.getCode() + " - " + selectedDiscount.getName()
                        + AppMessages.text("ui.sellingproduct.message") + selectedDetailDiscount.getDiscountAmount()
                        + (selectedDiscount.getType() == 0 ? "%" : AppMessages.text("ui.confirmimportmodal.currency")));
                return;
            }
        }
        discountPrice = BigDecimal.ZERO;

    }

    /**
     * Handle invoice submission
     */
    private void handleInvoice() {
        if (detailInvoiceList.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("selling-product-controller.product.required"), AppMessages.text("dialog.title"));
            return;
        }
        if (selectedCustomer == null) {
            NotificationUtils.showErrorAlert(AppMessages.text("selling-product-controller.customer.selection-required"), AppMessages.text("dialog.title"));
            return;
        }
        if (selectedDiscount != null && selectedDetailDiscount != null) {
            if (totalPriceInvoice.compareTo(selectedDetailDiscount.getTotalPriceInvoice()) < 0) {
                NotificationUtils.showErrorAlert(
                        AppMessages.text("selling-product-controller.discount.minimum-order-not-met"), AppMessages.text("dialog.title"));
                selectedDiscount = null;
                selectedDetailDiscount = null;
                txtCodeDiscount.setText("");
                discountPrice = BigDecimal.ZERO;
                updateInvoiceTotals();
                return;
            }
        }

        ConfirmSellingModalController modalController = new ModalBuilder<ConfirmSellingModalController>(
                "/GUI/ConfirmSellingModal.fxml", ConfirmSellingModalController.class)
                .setTitle(AppMessages.text("ui.sellingproduct.confirm.sales"))
                .configure(e -> e.setConfirmData(selectedCustomer, new ArrayList<>(detailInvoiceList),
                        selectedDiscount != null ? selectedDiscount.getCode() : null, discountPrice))
                .open();

        if (modalController != null && modalController.isSaved()) {
            handleClearAllData();
            applyFilters();
            updateInvoiceId();
            InvoiceDTO selectedInvoice = modalController.getInvoiceDTO();
            Stage currentStage = (Stage) btnSubmitInvoice.getScene().getWindow();
            File targetFile = FileDialogUtils.chooseSavePdf(
                    currentStage, AppMessages.text("ui.invoice.save.invoice.pdf"), "HoaDon_" + selectedInvoice.getId() + ".pdf");
            if (targetFile != null) {
                TaskUtil.executePublic(loadingOverlay,
                        () -> PrintService.getInstance().printInvoiceForm(selectedInvoice.getId(), targetFile),
                        result -> {
                            if (result.isSuccess()) {
                                NotificationUtils.showToast(currentStage, result.getMessage());
                            } else {
                                NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.text("excel-file-handler.error.title"));
                            }
                        });
            }
        }

    }

    /**
     * Make nodes read-only
     */
    private void makeReadOnly(Node node) {
        node.setDisable(false);
        node.setMouseTransparent(true);
        node.setFocusTraversable(false);
        if (node instanceof TextInputControl textInput) {
            textInput.setEditable(false);
        }
        if (node instanceof ComboBox<?> comboBox) {
            comboBox.setEditable(false);
            Platform.runLater(() -> {
                Node arrow = comboBox.lookup(".arrow-button");
                if (arrow != null) {
                    arrow.setStyle("-fx-background-color: #999999; -fx-opacity: 0.75;");
                }
            });
        }
        if (node instanceof Button button) {
            button.setDisable(true);
            button.setStyle("-fx-background-color: #999999; -fx-opacity: 0.75;");
        }
    }

    /**
     * Make nodes editable
     */
    private void makeEditable(Node node) {
        node.setDisable(false);
        node.setMouseTransparent(false);
        node.setFocusTraversable(true);
        if (node instanceof Button) {
            node.setStyle("");
        }
    }
}
