package com.legoshop.service;

import com.legoshop.repository.ProductRepository;
import com.legoshop.dto.ProductDTO;
import com.legoshop.dto.ProductDisplayDTO;
import com.legoshop.dto.ProductDisplayForImportDTO;
import com.legoshop.dto.ProductDisplayForSellingDTO;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.PagedResponse;
import com.legoshop.enums.*;
import com.legoshop.util.AppMessages;
import com.legoshop.repository.jdbc.JdbcBatch;
import com.legoshop.validation.ValidationUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class ProductService extends BaseService<ProductDTO, String> {
    private static final ProductService INSTANCE = new ProductService();

    private ProductService() {
    }

    public static ProductService getInstance() {
        return INSTANCE;
    }

    @Override
    public ArrayList<ProductDTO> getAll() {
        return ProductRepository.getInstance().getAll();
    }

    /**
     * Get all products with specific status ID
     * Lấy tất cả sản phẩm có status_id cụ thể
     * 
     * @param statusId Status ID (e.g., 4 = ACTIVE)
     * @return List of ProductDisplayForImportDTO, empty list if none found
     */
    public ArrayList<ProductDisplayForImportDTO> getAllActive() {
        int inac = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.PRODUCT, Status.Product.INACTIVE).getId();
        return ProductRepository.getInstance().getAllValidImportProduct(inac);
    }

    /**
     * Lấy tất cả sản phẩm với thông tin category và status (không phân trang)
     * Dùng cho export Excel, list toàn bộ sản phẩm
     * 
     * @return List of ProductDisplayDTO với category_name và status_description
     */
    public List<ProductDisplayDTO> getAllForDisplay() {
        return ProductRepository.getInstance().getAllForDisplay();
    }

    @Override
    protected String getKey(ProductDTO obj) {
        return obj.getId();
    }

    @Override
    public ProductDTO getById(String id) {
        try {
            if (Integer.parseInt(id) <= 0) {
                return null;
            }
        } catch (NumberFormatException invalid) {
            return null;
        }
        return ProductRepository.getInstance().getById(id);
    }

    // --- NGHIỆP VỤ CHÍNH ---
    public BUSResult insert(ProductDTO obj) {
        if (obj == null)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        // 2. VALIDATE SAU
        if (!isValidProductInput(obj))
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);
        // Chuyển empty string thành null để sạch Database
        ValidationUtils validate = ValidationUtils.getInstance();
        obj.setDescription(validate.convertEmptyStringToNull(obj.getDescription()));
        obj.setImageUrl(validate.convertEmptyStringToNull(obj.getImageUrl()));
        // Validate categoryId tồn tại (nếu có set)
        CategoryService cateBus = CategoryService.getInstance();
        if (!cateBus.isCategoryActive(obj.getCategoryId()))
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.PRODUCT_ADD_CATEGORY_INVALID);

        // Đảm bảo trạng thái có id hợp lệ
        StatusService statusBus = StatusService.getInstance();
        if (!statusBus.isValidStatusIdForType(StatusType.PRODUCT, obj.getStatusId()))
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.STATUS_IDForType_INVALID);

        if (isExistProductName("", obj.getName()))
            return new BUSResult(BUSOperationResult.CONFLICT, AppMessages.PRODUCT_ADD_DUPLICATE);

        // 3. THIẾT LẬP MẶC ĐỊNH
        obj.setId(null);
        // 1. CHUẨN HÓA TRƯỚC (Rất quan trọng)
        obj.setName(validate.normalizeWhiteSpace(obj.getName()));
        obj.setDescription(validate.normalizeWhiteSpace(obj.getDescription()));
        obj.setStockQuantity(0);
        obj.setImportPrice(BigDecimal.ZERO);
        LocalDateTime now = LocalDateTime.now();
        obj.setCreatedAt(now);
        obj.setUpdatedAt(now);

        if (!ProductRepository.getInstance().insert(obj))
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        // [STATELESS] No cache update needed - data will refresh from DB on next
        // getAll()
        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.PRODUCT_ADD_SUCCESS);
    }

    public BUSResult update(ProductDTO obj) {
        if (obj == null || obj.getId() == null)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        // [STATELESS] Query database instead of local cache
        ProductDTO oldProduct = ProductRepository.getInstance().getById(obj.getId());
        if (oldProduct == null)
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);

        int inactiveId = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.PRODUCT, Status.Product.INACTIVE).getId();

        // 1. Check chuyển sang Inactive (Đồng bộ với logic Delete)
        if (oldProduct.getStatusId() != inactiveId && obj.getStatusId() == inactiveId) {
            BUSResult checkInactive = validateTransitionToInactive(oldProduct);
            if (checkInactive != null)
                return checkInactive;
        }

        // 2. Check thay đổi Category
        BUSResult checkCate = validateCategoryTransition(oldProduct.getCategoryId(), obj.getCategoryId());
        if (checkCate != null)
            return checkCate;

        // 3. Chuẩn hóa & Validate dữ liệu
        ValidationUtils val = ValidationUtils.getInstance();
        obj.setDescription(val.convertEmptyStringToNull(obj.getDescription()));
        obj.setImageUrl(val.convertEmptyStringToNull(obj.getImageUrl()));

        if (!isValidProductUpdate(obj))
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);
        if (isExistProductName(obj.getId(), obj.getName()))
            return new BUSResult(BUSOperationResult.CONFLICT, AppMessages.PRODUCT_UPDATE_DUPLICATE);

        obj.setName(val.normalizeWhiteSpace(obj.getName()));
        obj.setDescription(val.normalizeWhiteSpace(obj.getDescription()));
        obj.setCreatedAt(oldProduct.getCreatedAt()); // Giữ nguyên ngày sinh
        obj.setUpdatedAt(LocalDateTime.now());
        // 4. Lưu DB & Cache
        if (!ProductRepository.getInstance().update(obj))
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        // [STATELESS] No cache update needed - data will refresh from DB on next
        // getAll()
        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.PRODUCT_UPDATE_SUCCESS);
    }

    public BUSResult delete(String id) {
        // [STATELESS] Query database instead of local cache
        ProductDTO target = ProductRepository.getInstance().getById(id);
        if (target == null)
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);

        int inactiveId = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.PRODUCT, Status.Product.INACTIVE).getId();

        // 1. Check tồn kho trước khi cho phép "biến mất" hoặc "ngừng bán"
        BUSResult checkStock = validateTransitionToInactive(target);
        if (checkStock != null)
            return checkStock;

        // 2. Kiểm tra lịch sử
        boolean hasHistory = InvoiceService.getInstance().isProductInAnyInvoice(id) ||
                ImportService.getInstance().isProductInAnyImport(id);

        // 3. Nếu đã Inactive và có lịch sử -> Coi như đã xóa xong
        if (target.getStatusId() == inactiveId && hasHistory) {
            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.DATA_ALREADY_DELETED);
        }

        // 4. Thực thi Xóa mềm hoặc Xóa cứng
        boolean success = hasHistory ? ProductRepository.getInstance().updateStatus(id, inactiveId)
                : ProductRepository.getInstance().delete(id);

        if (!success)
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);

        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.PRODUCT_DELETE_SUCCESS);
    }

    // Kiểm tra điều kiện để một sản phẩm có thể chuyển sang Ngừng kinh doanh
    private BUSResult validateTransitionToInactive(ProductDTO product) {
        if (product.getStockQuantity() > 0) {
            return new BUSResult(BUSOperationResult.CONFLICT, AppMessages.PRODUCT_DELETE_WITH_STOCK);
        }
        return null; // Null nghĩa là hợp lệ
    }

    // Kiểm tra tính hợp lệ của Category khi thay đổi
    private BUSResult validateCategoryTransition(int oldCateId, int newCateId) {
        if (oldCateId != newCateId) {
            if (!CategoryService.getInstance().isCategoryActive(newCateId)) {
                return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.PRODUCT_ADD_CATEGORY_INVALID);
            }
        }
        return null;
    }

    // --- EXCEL IMPORT (ĐÃ ÉP CHUẨN) ---
    public int insertListProductExcel(ArrayList<ProductDTO> listProducts) {
        if (listProducts == null || listProducts.isEmpty())
            return 2;

        ValidationUtils validate = ValidationUtils.getInstance();
        Set<String> excelNames = new HashSet<>();

        // Lấy status mặc định cho hàng mới
        int activeStatusId = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.PRODUCT, Status.Product.ACTIVE).getId();

        Set<String> candidateNames = new HashSet<>();
        for (ProductDTO product : listProducts) {
            product.setName(validate.normalizeWhiteSpace(product.getName()));
            if (!isValidProductInputForExcel(product)) {
                return 3;
            }
            candidateNames.add(product.getName().toLowerCase(java.util.Locale.ROOT));
        }
        Set<String> existingNames = JdbcBatch.lookupStrings("product/find-existing-names.sql", candidateNames);
        Map<Integer, Boolean> activeCategories = new HashMap<>();

        for (ProductDTO p : listProducts) {
            String originalName = p.getName();
            String originalKey = originalName.toLowerCase(java.util.Locale.ROOT);
            if (existingNames.contains(originalKey) || excelNames.contains(originalKey)) {
                for (int suffix = 2;; suffix++) {
                    String candidate = originalName + " (" + suffix + ")";
                    if (!excelNames.contains(candidate.toLowerCase(java.util.Locale.ROOT))
                            && !isExistProductName("", candidate)) {
                        p.setName(candidate);
                        break;
                    }
                }
            }
            excelNames.add(p.getName().toLowerCase(java.util.Locale.ROOT));

            if (!activeCategories.computeIfAbsent(p.getCategoryId(), CategoryService.getInstance()::isCategoryActive))
                return 4;

            // Gán các trường bắt buộc
            p.setId(null);
            p.setStatusId(activeStatusId);
            p.setStockQuantity(0);
            p.setImportPrice(BigDecimal.ZERO);
            // Note: sellingPrice từ Excel nếu có, nếu không excel cung cấp thì UI phải
            // validate

        }

        if (!ProductRepository.getInstance().insertListProductExcel(listProducts))
            return 7;

        // [STATELESS] No cache update needed - data will refresh from DB on next
        // getAll()
        return 1;
    }

    // [STATELESS] TỐI ƯU HIỆU NĂNG CACHE
    public boolean updateQuantitySellingPriceListProduct(ArrayList<ProductDTO> listProducts, boolean isAdd) {
        if (listProducts == null || listProducts.isEmpty())
            return false;

        // [STATELESS] Get fresh data from DB for calculation instead of map Local
        for (ProductDTO p : listProducts) {
            ProductDTO dbProduct = ProductRepository.getInstance().getById(p.getId());
            if (dbProduct == null)
                return false;

            int newQty = isAdd ? (dbProduct.getStockQuantity() + p.getStockQuantity())
                    : Math.max(0, dbProduct.getStockQuantity() - p.getStockQuantity());
            p.setStockQuantity(newQty);
        }

        if (!ProductRepository.getInstance().updateProductQuantityAndSellingPrice(listProducts))
            return false;

        // [STATELESS] No cache update needed - data will refresh from DB on next
        // getAll()
        return true;
    }

    // [STATELESS] HÀM HỖ TRỢ & VALIDATE
    private boolean isExistProductName(String id, String name) {
        // [STATELESS] Query database instead of iterating local cache
        return ProductRepository.getInstance().isProductNameExists(id, name);
    }

    public boolean isValidProductInput(ProductDTO obj) {
        if (obj.getName() == null || obj.getName().isEmpty())
            return false;
        if (obj.getSellingPrice() == null)
            return false;
        ValidationUtils v = ValidationUtils.getInstance();
        return v.validateVietnameseText255(obj.getName()) &&
                v.validateBigDecimal(obj.getSellingPrice(), 10, 2, false) &&
                (obj.getDescription() == null || v.validateVietnameseText65k4(obj.getDescription()));
    }

    private boolean isValidProductUpdate(ProductDTO obj) {
        // 1. Kiểm tra các trường bắt buộc không được null
        if (obj == null || obj.getId() == null || obj.getName() == null || obj.getSellingPrice() == null) {
            return false;
        }

        // 4. Validate bằng Regex/Rules thông qua ValidationUtils
        ValidationUtils v = ValidationUtils.getInstance();

        // Tên sản phẩm: Bắt buộc
        if (!v.validateVietnameseText255(obj.getName().trim())) {
            return false;
        }

        // Giá bán: Bắt buộc (10 chữ số, 2 số thập phân, không được âm)
        if (!v.validateBigDecimal(obj.getSellingPrice(), 10, 2, false)) {
            return false;
        }

        // Mô tả: Chỉ validate nếu có nội dung (đã xử lý null ở trên)
        if (obj.getDescription() != null && !v.validateVietnameseText65k4(obj.getDescription().trim())) {
            return false;
        }

        // Đường dẫn ảnh: Chỉ validate nếu có nội dung (đã xử lý null ở trên)
        if (obj.getImageUrl() != null && !v.validateVietnameseText255(obj.getImageUrl().trim())) {
            return false;
        }

        return true;
    }

    public boolean isValidProductInputForExcel(ProductDTO obj) {
        if (obj.getName() == null || obj.getName().isEmpty())
            return false;
        ValidationUtils v = ValidationUtils.getInstance();

        // SỬA LỖI LOGIC: Trả về false nếu validate thất bại (!)
        if (obj.getDescription() != null && !v.validateVietnameseText65k4(obj.getDescription()))
            return false;
        if (obj.getImageUrl() != null && !v.validateVietnameseText255(obj.getImageUrl()))
            return false;

        return v.validateVietnameseText255(obj.getName())
                && obj.getSellingPrice() != null
                && v.validateBigDecimal(obj.getSellingPrice(), 10, 2, false);
    }

    public boolean isDuplicateImageUrl(ProductDTO obj) {
        ProductDTO existingPro = ProductRepository.getInstance().getById(obj.getId());
        return existingPro != null &&
                Objects.equals(existingPro.getImageUrl(), obj.getImageUrl());
    }

    // [STATELESS] Filter products from fresh DB data
    public BUSResult filterProductsPagedForManage(String keyword, int categoryId, int statusId,
            BigDecimal startPrice, BigDecimal endPrice,
            int pageIndex, int pageSize) {

        // 1. Tiền xử lý (Ví dụ: mặc định inStockOnly = false hoặc lấy từ setting)
        boolean inStockOnly = false;

        // 2. Gọi DAL lấy dữ liệu phân trang
        PagedResponse<ProductDTO> pagedData = ProductRepository.getInstance()
                .filterProductsPaged(keyword, categoryId, statusId, startPrice, endPrice, inStockOnly, pageIndex,
                        pageSize);

        // 3. Trả về BUSResult (Đã tích hợp hàm getPagedData() ma thuật)
        return new BUSResult(BUSOperationResult.SUCCESS, null, pagedData);
    }

    /**
     * [OPTIMIZED] Filter products với category name & status description (JOIN -
     * không cần gọi DB lẻ)
     * Sử dụng cho display trong TableView
     */
    public BUSResult filterProductsPagedForManageDisplay(String keyword, int categoryId, int statusId,
            BigDecimal startPrice, BigDecimal endPrice,
            int pageIndex, int pageSize) {
        return filterProductsPagedForManageDisplay(keyword, categoryId, statusId, startPrice, endPrice, 0, pageIndex,
                pageSize);
    }

    public BUSResult filterProductsPagedForManageDisplay(String keyword, int categoryId, int statusId,
            BigDecimal startPrice, BigDecimal endPrice, int stockFilter,
            int pageIndex, int pageSize) {
        return filterProductsPagedForManageDisplay(keyword, categoryId, statusId, startPrice, endPrice,
                stockFilter, null, null, "ID_ASC", pageIndex, pageSize);
    }

    public BUSResult filterProductsPagedForManageDisplay(String keyword, int categoryId, int statusId,
            BigDecimal startPrice, BigDecimal endPrice, int stockFilter,
            Integer minStock, Integer maxStock, String sortBy,
            int pageIndex, int pageSize) {
        String cleanKeyword = (keyword == null) ? "" : keyword.trim().toLowerCase();
        int finalCategoryId = (categoryId <= 0) ? -1 : categoryId;
        int finalStatusId = (statusId <= 0) ? -1 : statusId;
        int finalPageIndex = Math.max(0, pageIndex);
        int finalPageSize = (pageSize <= 0) ? DEFAULT_PAGE_SIZE : pageSize;
        BigDecimal finalStartPrice = (startPrice == null || startPrice.compareTo(BigDecimal.ZERO) < 0) ? null
                : startPrice;
        BigDecimal finalEndPrice = (endPrice == null || endPrice.compareTo(BigDecimal.ZERO) < 0) ? null : endPrice;
        int finalStockFilter = (stockFilter >= 1 && stockFilter <= 3) ? stockFilter : 0;
        Integer finalMinStock = (minStock != null && minStock >= 0) ? minStock : null;
        Integer finalMaxStock = (maxStock != null && maxStock >= 0) ? maxStock : null;

        // Gọi DAL với JOIN để lấy dữ liệu hoàn chỉnh
        PagedResponse<ProductDisplayDTO> pagedData = ProductRepository.getInstance()
                .filterProductsPagedForManageDisplay(cleanKeyword, finalCategoryId, finalStatusId, finalStartPrice,
                        finalEndPrice, finalStockFilter, finalMinStock, finalMaxStock, sortBy,
                        finalPageIndex, finalPageSize);

        return new BUSResult(BUSOperationResult.SUCCESS, null, pagedData);
    }

    // [STATELESS] Check if category is used in any product
    public boolean isCategoryInAnyProduct(int categoryId) {
        // [STATELESS] Query database instead of loading cache
        return ProductRepository.getInstance().isCategoryInUse(categoryId);
    }

    /**
     * Filter sản phẩm cho giao diện nhập hàng
     * Chỉ hiển thị sản phẩm có tồn kho > 0
     * 
     * @param keyword    Tìm kiếm theo tên sản phẩm
     * @param categoryId Lọc theo thể loại (-1 = tất cả)
     * @param pageIndex  Trang hiện tại (0-based)
     * @param pageSize   Số item/trang
     * @return BUSResult chứa PagedResponse<ProductDisplayForImportDTO>
     */
    public BUSResult filterProductsPagedForImport(String keyword, int categoryId, String priceOrder, int pageIndex,
            int pageSize) {
        return filterProductsPagedForImport(keyword, categoryId, priceOrder, null, null, 0, pageIndex, pageSize);
    }

    public BUSResult filterProductsPagedForImport(String keyword, int categoryId, String priceOrder,
            BigDecimal minPrice, BigDecimal maxPrice, int stockFilter,
            int pageIndex, int pageSize) {
        String cleanKeyword = (keyword == null) ? "" : keyword.trim().toLowerCase();
        int finalCategoryId = (categoryId <= 0) ? -1 : categoryId;
        String finalPriceOrder = (priceOrder == null || priceOrder.trim().isEmpty()) ? ""
                : priceOrder.trim().toUpperCase();
        int finalStockFilter = (stockFilter >= 1 && stockFilter <= 3) ? stockFilter : 0;
        BigDecimal finalMinPrice = (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) >= 0) ? minPrice : null;
        BigDecimal finalMaxPrice = (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) >= 0) ? maxPrice : null;
        int finalPageIndex = Math.max(0, pageIndex);
        int finalPageSize = (pageSize <= 0) ? DEFAULT_PAGE_SIZE : pageSize;
        int inActiveStatusId = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.PRODUCT, Status.Product.INACTIVE).getId();
        PagedResponse<ProductDisplayForImportDTO> pagedData = ProductRepository.getInstance()
                .filterProductsPagedForImport(cleanKeyword, finalCategoryId, finalPriceOrder,
                        finalMinPrice, finalMaxPrice, finalStockFilter, inActiveStatusId,
                        finalPageIndex, finalPageSize);

        return new BUSResult(BUSOperationResult.SUCCESS, null, pagedData);
    }

    /**
     * Filter products for selling with pagination
     * Returns ACTIVE products with selling price for order placement
     *
     * @param keyword    Product name keyword (empty = all)
     * @param categoryId Category filter (-1 = all categories)
     * @param priceOrder Sort order: "" (none), "ASC" (low to high), "DESC" (high to
     *                   low)
     * @param pageIndex  Page number (0-indexed)
     * @param pageSize   Items per page
     * @return BUSResult with PagedResponse<ProductDisplayForSellingDTO>
     */
    public BUSResult filterProductsPagedForSelling(String keyword, int categoryId, String priceOrder, int pageIndex,
            int pageSize) {
        return filterProductsPagedForSelling(keyword, categoryId, priceOrder, null, null, 0, pageIndex, pageSize);
    }

    public BUSResult filterProductsPagedForSelling(String keyword, int categoryId, String priceOrder,
            BigDecimal minPrice, BigDecimal maxPrice, int stockLevel,
            int pageIndex, int pageSize) {
        String cleanKeyword = (keyword == null) ? "" : keyword.trim().toLowerCase();
        int finalCategoryId = (categoryId <= 0) ? -1 : categoryId;
        String finalPriceOrder = (priceOrder == null || priceOrder.trim().isEmpty()) ? ""
                : priceOrder.trim().toUpperCase();
        int finalStockLevel = (stockLevel == 1 || stockLevel == 2) ? stockLevel : 0;
        BigDecimal finalMinPrice = (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) >= 0) ? minPrice : null;
        BigDecimal finalMaxPrice = (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) >= 0) ? maxPrice : null;
        int finalPageIndex = Math.max(0, pageIndex);
        int finalPageSize = (pageSize <= 0) ? DEFAULT_PAGE_SIZE : pageSize;

        // Get ACTIVE status ID (we want to sell active products only)
        int activeStatusId = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.PRODUCT, Status.Product.ACTIVE).getId();

        PagedResponse<ProductDisplayForSellingDTO> pagedData = ProductRepository.getInstance()
                .filterProductsPagedForSelling(cleanKeyword, finalCategoryId, finalPriceOrder,
                        finalMinPrice, finalMaxPrice, finalStockLevel, activeStatusId,
                        finalPageIndex, finalPageSize);

        return new BUSResult(BUSOperationResult.SUCCESS, null, pagedData);
    }
}
