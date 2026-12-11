package com.legoshop.controller;

import com.legoshop.service.CategoryService;
import com.legoshop.service.ProductService;
import com.legoshop.service.StatusService;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.CategoryDTO;
import com.legoshop.dto.ProductDTO;
import com.legoshop.dto.StatusDTO;
import com.legoshop.enums.PermissionKey;
import com.legoshop.enums.Status;
import com.legoshop.enums.StatusType;
import com.legoshop.service.ImageService;
import com.legoshop.controller.ModalController;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.ui.component.SearchableDropdown;
import com.legoshop.validation.ValidationUtils;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import lombok.Getter;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URL;
import java.util.ArrayList;

public class ProductModalController implements ModalController {
    @FXML
    private Label modalName;
    @FXML
    private TextField txtProductId;
    @FXML
    private TextField txtProductName;
    @FXML
    private TextArea txtDescription;
    @FXML
    private TextField txtSellingPrice;
    @FXML
    private TextField txtImportPrice;
    @FXML
    private TextField txtStockQuantity;
    @FXML
    private TextField txtCreatedAt, txtUpdatedAt;
    @FXML
    private Button saveBtn, closeBtn, addCategorySubBtn;
    @FXML
    private Button choseImg, resetImgBtn;
    @FXML
    private ImageView imageView;
    @FXML
    private VBox metaData;
    private String imageUrl = null;
    @FXML
    private HBox functionBtns, subCategoryBox, functionImg;
    @FXML
    private ComboBox<CategoryDTO> cbSelectCategory;
    @FXML
    private ComboBox<StatusDTO> cbSelectStatus;
    @FXML
    private StackPane loadingOverlay;
    @Getter
    private boolean isSaved;
    @Getter
    private String resultMessage; // Lưu message để trả về stage cha
    private int typeModal;
    private ProductDTO product; // Full product data from BUS
    private ProductService productService;
    private StatusService statusService;
    private CategoryService categoryService;

    // =====================
    // 1️⃣ LIFECYCLE & INITIALIZATION
    // =====================
    @FXML
    public void initialize() {
        productService = ProductService.getInstance();
        statusService = StatusService.getInstance();
        categoryService = CategoryService.getInstance();

        setupListeners();
    }

    // =====================
    // 2️⃣ UI SETUP (ComboBox & Listeners)
    // =====================
    private void setupComboBoxData() {
        // 1. Tải dữ liệu vào Items
        ArrayList<StatusDTO> statusOptions = statusService.getAllByType(StatusType.PRODUCT);
        cbSelectStatus.setItems(FXCollections.observableArrayList(statusOptions));

        ArrayList<CategoryDTO> categoryOptions = categoryService.getAll();
        cbSelectCategory.setItems(FXCollections.observableArrayList(categoryOptions));
        SearchableDropdown.attach(cbSelectCategory, CategoryDTO::getName);

        // 2. Định dạng hiển thị (Chữ xám, in nghiêng cho Inactive)
        int inactiveCateId = statusService
                .getByTypeAndStatusName(StatusType.CATEGORY, Status.Category.INACTIVE).getId();

        UiUtils.gI().formatInactiveComboBox(
                cbSelectCategory,
                CategoryDTO::getName,
                CategoryDTO::getStatusId,
                inactiveCateId);
    }

    private void attachCategoryWarning(int initialCateId) {
        int inactiveCateId = statusService
                .getByTypeAndStatusName(StatusType.CATEGORY, Status.Category.INACTIVE).getId();

        UiUtils.gI().addSmartInactiveWarningListener(
                cbSelectCategory,
                CategoryDTO::getId,
                CategoryDTO::getStatusId,
                inactiveCateId,
                initialCateId, // Truyền giá trị mốc vào đây
                AppMessages.CATEGORY_DELETED_WARNING);
    }

    public void setupListeners() {
        saveBtn.setOnAction(e -> {
            try {
                handleSave();
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }
        });
        closeBtn.setOnAction(e -> handleClose());
        addCategorySubBtn.setOnAction(e -> handleAddCategorySub());
        choseImg.setOnAction(e -> handleChoseImg());
        resetImgBtn.setOnAction(e -> handleResetImg());
    }

    // =====================
    // 3️⃣ MODAL CONFIGURATION
    // =====================
    @Override
    public void setTypeModal(int type) {
        if (type != 0 && type != 1 && type != 2) {
            handleClose();
        }
        typeModal = type;
        if (typeModal == 0) {
            modalName.setText(AppMessages.text("ui.product.add.product"));
            txtProductId.clear();
            UiUtils.gI().setReadOnlyItem(txtSellingPrice);
            UiUtils.gI().setVisibleItem(metaData);
            // CHẠY LOGIC CHO ADD
            prepareCategorySelection(-1); // Truyền -1 để không có giá trị nào được chọn lúc đầu
            cbSelectStatus.getSelectionModel().selectFirst();
            cbSelectCategory.getSelectionModel().selectFirst();
        } else if (typeModal == 1) {
            modalName.setText(AppMessages.text("ui.product.edit.product"));

        } else if (typeModal == 2) {
            modalName.setText(AppMessages.text("ui.product.view.details.product"));
        }
    }

    /**
     * Set product by ID - tự động lấy full data từ BUS
     * 
     * @param productId ID sản phẩm cần load
     */
    public void setProduct(String productId) {
        // Lấy full product data từ BUS
        this.product = productService.getById(productId);
        if (this.product == null) {
            handleClose();
            return;
        }
        // Điền dữ liệu vào form
        txtProductName.setText(product.getName());
        txtProductId.setText(product.getId());
        txtDescription.setText(product.getDescription() == null ? "" : product.getDescription());
        txtSellingPrice.setText(product.getSellingPrice().toString());
        txtImportPrice.setText(product.getImportPrice().toString());
        txtStockQuantity.setText(String.valueOf(product.getStockQuantity()));
        txtCreatedAt.setText(ValidationUtils.getInstance().formatDateTimeWithHour(product.getCreatedAt()));
        txtUpdatedAt.setText(ValidationUtils.getInstance().formatDateTimeWithHour(product.getUpdatedAt()));
        this.imageUrl = product.getImageUrl();
        loadProductImage();

        // Gắn listener với ID thật của sản phẩm đang sửa
        prepareCategorySelection(product.getCategoryId());
        // Select Category
        CategoryDTO selectedCategory = categoryService.getById(product.getCategoryId());
        if (selectedCategory != null) {
            cbSelectCategory.getItems().stream()
                    .filter(item -> item != null && item.getId() == selectedCategory.getId())
                    .findFirst()
                    .ifPresent(item -> cbSelectCategory.getSelectionModel().select(item));
        }

        // Select Status
        StatusDTO statusToSelect = statusService.getById(product.getStatusId());
        if (statusToSelect != null) {
            cbSelectStatus.getItems().stream()
                    .filter(item -> item != null && item.getId() == statusToSelect.getId())
                    .findFirst()
                    .ifPresent(item -> cbSelectStatus.getSelectionModel().select(item));
        }
        if (typeModal == 2) {
            setupReadOnlyMode();
        }
    }

    private void prepareCategorySelection(int initialId) {
        setupComboBoxData();
        attachCategoryWarning(initialId);
    }

    private void setupReadOnlyMode() {
        txtProductId.setEditable(false);
        txtProductName.setEditable(false);
        txtDescription.setEditable(false);
        txtSellingPrice.setEditable(false);
        txtImportPrice.setEditable(false);
        txtStockQuantity.setEditable(false);

        cbSelectCategory.setMouseTransparent(true);
        cbSelectCategory.setFocusTraversable(false);
        cbSelectCategory.setPrefWidth(406.4);
        cbSelectStatus.setMouseTransparent(true);
        cbSelectStatus.setFocusTraversable(false);

        functionBtns.getChildren().remove(saveBtn);
        subCategoryBox.getChildren().remove(addCategorySubBtn);
        choseImg.setVisible(false);
        resetImgBtn.setVisible(false);
    }

    // =====================
    // 4️⃣ IMAGE HANDLERS
    // =====================
    private void loadProductImage() {
        File imageFile = null;
        Image image = null;

        if (imageUrl != null && !imageUrl.isEmpty()) {
            imageFile = new File(imageUrl);
        }

        if (imageFile != null && imageFile.exists()) {
            image = new Image(imageFile.toURI().toString());
        } else {
            URL resource = getClass().getResource("/images/default/default.png");
            if (resource != null) {
                image = new Image(resource.toExternalForm());
            } else {
                System.err.println("Resource not found: /images/default/default.png");
            }
        }

        if (image != null) {
            imageView.setImage(image);
        }
    }

    private void handleChoseImg() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg"));

        File file = fileChooser.showOpenDialog(null);
        if (file != null) {
            Image image = new Image(file.toURI().toString());
            imageView.setImage(image);
            imageUrl = file.toURI().toString();
        }
    }

    private void handleResetImg() {
        if (!UiUtils.gI().showConfirmAlert(AppMessages.PRODUCT_IMAGE_RESET_CONFIRM, AppMessages.DIALOG_TITLE_CONFIRM)) {
            return;
        }

        Image image = null;
        URL resource = getClass().getResource("/images/default/default.png");
        if (resource != null) {
            image = new Image(resource.toExternalForm());
        } else {
            System.err.println("Resource not found: /images/default/default.png");
        }

        if (image != null) {
            imageView.setImage(image);
            imageUrl = null;
            NotificationUtils.showInfoAlert(AppMessages.PRODUCT_IMAGE_RESET_SUCCESS, AppMessages.DIALOG_TITLE);
        }
    }

    // =====================
    // 5️⃣ EVENT HANDLERS
    // =====================
    private void handleSave() throws IOException {
        if (typeModal == 0) {
            insertProduct();
        } else {
            updateProduct();
        }
    }

    private void handleClose() {
        if (closeBtn.getScene() != null && closeBtn.getScene().getWindow() != null) {
            Stage stage = (Stage) closeBtn.getScene().getWindow();
            stage.close();
        }
    }

    private void handleAddCategorySub() {
        CategoryModalController modalController = UiUtils.gI().openStageWithController(
                "/GUI/CategoryModal.fxml",
                controller -> controller.setTypeModal(0),
                AppMessages.text("ui.category.add.category"));
        if (modalController != null && modalController.isSaved()) {
            // 1. Lưu lại Category hiện đang được chọn (tránh bị reset sau khi load lại)
            CategoryDTO currentSelection = cbSelectCategory.getValue();
            StatusDTO currentStatusSelection = cbSelectStatus.getValue();
            // 2. Load lại dữ liệu mới nhất từ BUS vào ComboBox
            setupComboBoxData();

            // 3. Khôi phục lại lựa chọn cũ
            if (currentSelection != null) {
                cbSelectCategory.getItems().stream()
                        .filter(item -> item.getId() == currentSelection.getId())
                        .findFirst()
                        .ifPresent(item -> cbSelectCategory.getSelectionModel().select(item));
            }
            if (currentStatusSelection != null) {
                cbSelectStatus.getItems().stream()
                        .filter(item -> item.getId() == currentStatusSelection.getId())
                        .findFirst()
                        .ifPresent(item -> cbSelectStatus.getSelectionModel().select(item));
            }
        }
    }

    // =====================
    // 6️⃣ VALIDATION & BUSINESS LOGIC
    // =====================
    private boolean isValidInput() {
        boolean isValid = true;
        String name = txtProductName.getText().trim();
        String description = txtDescription.getText().trim();
        ValidationUtils validator = ValidationUtils.getInstance();

        // Check product name
        if (name.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("product-modal-controller.name.required"), AppMessages.DIALOG_TITLE);
            focus(txtProductName);
            isValid = false;
        } else if (!validator.validateVietnameseText255(name)) {
            NotificationUtils.showErrorAlert(
                    AppMessages.text("product-modal-controller.name.invalid"),
                    AppMessages.DIALOG_TITLE);
            focus(txtProductName);
            isValid = false;
        }

        // Check description
        if (isValid && !description.isEmpty() && !validator.validateVietnameseText65k4(description)) {
            NotificationUtils.showErrorAlert(
                    AppMessages.text("product-modal-controller.description.invalid"),
                    AppMessages.DIALOG_TITLE);
            focus(txtDescription);
            isValid = false;
        }

        // Check selling price
        String sellingPrice = txtSellingPrice.getText().trim();
        if (isValid && sellingPrice.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("product-modal-controller.sale-price.required"), AppMessages.DIALOG_TITLE);
            focus(txtSellingPrice);
            isValid = false;
        } else if (isValid) {
            try {
                BigDecimal sellingPriceValue = new BigDecimal(sellingPrice);
                if (!validator.validateBigDecimal(sellingPriceValue, 10, 2, false)) {
                    NotificationUtils.showErrorAlert(
                            AppMessages.text("product-modal-controller.sale-price.invalid"),
                            AppMessages.DIALOG_TITLE);
                    focus(txtSellingPrice);
                    isValid = false;
                }
            } catch (NumberFormatException e) {
                NotificationUtils.showErrorAlert(AppMessages.text("product-modal-controller.sale-price.numeric-required"), AppMessages.DIALOG_TITLE);
                focus(txtSellingPrice);
                isValid = false;
            }
        }

        return isValid;
    }

    private void insertProduct() throws IOException {
        if (!isValidInput())
            return;

        // 1. Tiền xử lý dữ liệu: Trống -> Null
        String desc = (txtDescription.getText() == null || txtDescription.getText().trim().isEmpty())
                ? null
                : txtDescription.getText().trim();

        // 2. Xử lý ảnh: Nếu imageUrl (từ FileChooser) null thì không lưu, trả về null
        // luôn
        String newImgUrl = null;
        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            newImgUrl = ImageService.gI().saveProductImage(java.util.UUID.randomUUID().toString(), imageUrl);
        }

        // 3. Tạo DTO
        ProductDTO temp = new ProductDTO(
                null,
                txtProductName.getText().trim(),
                0,
                new BigDecimal(txtSellingPrice.getText().trim()),
                BigDecimal.ZERO,
                cbSelectStatus.getValue().getId(),
                desc,
                newImgUrl, // Có thể là null
                cbSelectCategory.getValue().getId());

        TaskUtil.executeSecure(loadingOverlay, PermissionKey.PRODUCT_INSERT,
                () -> productService.insert(temp),
                result -> {
                    if (result.isSuccess()) {
                        isSaved = true;
                        resultMessage = result.getMessage();
                        handleClose();
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    private void updateProduct() throws IOException {
        if (!isValidInput())
            return;

        // 1. Xử lý Description
        String desc = (txtDescription.getText() == null || txtDescription.getText().trim().isEmpty())
                ? null
                : txtDescription.getText().trim();

        // 2. Xử lý ImageUrl (Logic 3 trường hợp)
        String finalImgUrl = product.getImageUrl(); // Mặc định giữ ảnh cũ

        if (imageUrl != null && !imageUrl.equals(product.getImageUrl())) {
            // Trường hợp 1: Có chọn ảnh mới và khác ảnh cũ -> Lưu ảnh mới
            finalImgUrl = ImageService.gI().saveProductImage(txtProductId.getText().trim(), imageUrl);
        } else if (imageUrl == null) {
            // Trường hợp 2: UI không có ảnh (người dùng đã xóa hoặc không chọn) -> Set null
            finalImgUrl = null;
        }
        // Trường hợp 3: imageUrl giống product.getImageUrl() -> Giữ nguyên (finalImgUrl
        // không đổi)

        // 3. Tạo DTO cập nhật
        ProductDTO temp = new ProductDTO(
                txtProductId.getText().trim(),
                txtProductName.getText().trim(),
                product.getStockQuantity(),
                new BigDecimal(txtSellingPrice.getText().trim()),
                product.getImportPrice(),
                cbSelectStatus.getValue().getId(),
                desc,
                finalImgUrl,
                cbSelectCategory.getValue().getId());

        TaskUtil.executeSecure(loadingOverlay, PermissionKey.PRODUCT_UPDATE,
                () -> productService.update(temp),
                result -> {
                    if (result.isSuccess()) {
                        isSaved = true;
                        resultMessage = result.getMessage();
                        handleClose();
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    private void handleResult(BUSResult result) {
        if (result.isSuccess()) {
            NotificationUtils.showInfoAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
            isSaved = true;
            handleClose();
        } else {
            NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
        }
    }

    // =====================
    // 7️⃣ UTILITY METHODS
    // =====================
    private void focus(TextField textField) {
        textField.requestFocus();
    }

    private void focus(TextArea textArea) {
        textArea.requestFocus();
    }
}
