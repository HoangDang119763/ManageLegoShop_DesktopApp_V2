package com.legoshop.service;

import com.legoshop.repository.CategoryRepository;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.CategoryDTO;
import com.legoshop.dto.CategoryDisplayDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.dto.StatusDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.enums.Status;
import com.legoshop.enums.StatusType;
import com.legoshop.util.AppMessages;
import com.legoshop.validation.ValidationUtils;

import java.util.ArrayList;

public class CategoryService extends BaseService<CategoryDTO, Integer> {
    private static final CategoryService INSTANCE = new CategoryService();

    private CategoryService() {
    }

    public static CategoryService getInstance() {
        return INSTANCE;
    }

    @Override
    public ArrayList<CategoryDTO> getAll() {
        return CategoryRepository.getInstance().getAll();
    }

    @Override
    public CategoryDTO getById(Integer id) {
        if (id == null || id <= 0)
            return null;
        return CategoryRepository.getInstance().getById(id);
    }

    @Override
    protected Integer getKey(CategoryDTO obj) {
        return obj.getId();
    }

    public int nextId() {
        return CategoryRepository.getInstance().getLastIdEver() + 1;
    }
    // --- NGHIỆP VỤ CHÍNH ---

    // Trong CategoryService.java
    public BUSResult insert(CategoryDTO obj) {
        if (obj == null)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        // 1. CHUẨN HÓA & VALIDATE
        ValidationUtils validate = ValidationUtils.getInstance();
        obj.setName(validate.normalizeWhiteSpace(obj.getName()));

        if (!isValidCategoryInput(obj))
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);

        if (!StatusService.getInstance().isValidStatusIdForType(StatusType.CATEGORY, obj.getStatusId()))
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.STATUS_IDForType_INVALID);

        if (CategoryRepository.getInstance().existsByName(obj.getName(), -1))
            return new BUSResult(BUSOperationResult.CONFLICT, AppMessages.CATEGORY_ADD_DUPLICATE);

        // 3. GHI DB (Gọi DB trực tiếp, không cache)
        if (!CategoryRepository.getInstance().insert(obj))
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.CATEGORY_ADD_SUCCESS);
    }

    public BUSResult update(CategoryDTO obj) {
        if (obj == null) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }

        if (obj.getId() == 1) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.CATEGORY_CANNOT_UPDATE_SYSTEM);
        }
        StatusService statusBus = StatusService.getInstance();
        if (!statusBus.isValidStatusIdForType(StatusType.CATEGORY, obj.getStatusId()))
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.STATUS_IDForType_INVALID);

        // 1. Chuẩn hóa
        ValidationUtils validate = ValidationUtils.getInstance();
        obj.setName(validate.normalizeWhiteSpace(obj.getName()));

        // 3. Validate đầu vào
        if (!isValidCategoryInput(obj)) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);
        }

        // 4. Kiểm tra tồn tại category này chưa
        if (CategoryRepository.getInstance().existsByName(obj.getName(), obj.getId())) {
            return new BUSResult(BUSOperationResult.CONFLICT, AppMessages.CATEGORY_UPDATE_DUPLICATE);
        }
        // 6. Ghi Database
        if (!CategoryRepository.getInstance().update(obj)) {
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }
        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.CATEGORY_UPDATE_SUCCESS);
    }

    public BUSResult delete(int id) {
        if (id <= 0) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }

        if (id == 1) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.CATEGORY_CANNOT_DELETE_SYSTEM);
        }

        // 3. Kiểm tra thực thể có tồn tại trong DB không
        CategoryDTO target = getById(id);
        if (target == null) {
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);
        }

        // 4. Kiểm tra ràng buộc dữ liệu (Sản phẩm có đang dùng thể loại này không?)
        boolean hasProducts = ProductService.getInstance().isCategoryInAnyProduct(id);

        boolean success;
        if (hasProducts) {
            // --- XỬ LÝ XÓA MỀM (SOFT DELETE) ---
            // Lấy ID status INACTIVE từ DB
            StatusDTO inactiveStatus = StatusService.getInstance().getByTypeAndStatusName(StatusType.CATEGORY,
                    Status.Category.INACTIVE);
            if (inactiveStatus == null) {
                return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
            }
            success = CategoryRepository.getInstance().updateStatus(id, inactiveStatus.getId());
        } else {
            // --- XỬ LÝ XÓA CỨNG (HARD DELETE) ---
            // Xóa hoàn toàn vì không có sản phẩm nào bị ảnh hưởng
            success = CategoryRepository.getInstance().delete(id);
        }

        // 5. Kiểm tra kết quả thực thi Database
        if (!success) {
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }

        // 8. Trả về kết quả thành công
        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.CATEGORY_DELETE_SUCCESS);
    }

    private boolean isValidCategoryInput(CategoryDTO obj) {
        if (obj.getName() == null || obj.getName().trim().isEmpty())
            return false;
        // Giới hạn 100 ký tự cho tên thể loại
        return ValidationUtils.getInstance().validateVietnameseText100(obj.getName());
    }

    // --- SEARCH & FILTER ---

    public ArrayList<CategoryDTO> filterCategories(String keyword, int status, int page, int pageSize) {
        String cleanKeyword = (keyword == null) ? "" : keyword.trim().toLowerCase();

        int finalStatus = (status <= 0) ? -1 : status;

        int finalPage = Math.max(1, page);
        int finalPageSize = (pageSize <= 0) ? DEFAULT_PAGE_SIZE : pageSize;

        return CategoryRepository.getInstance().getFiltered(cleanKeyword, finalStatus, finalPage, finalPageSize);
    }

    public boolean isCategoryActive(int categoryId) {
        StatusDTO activeStatus = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.CATEGORY, Status.Category.ACTIVE);
        if (activeStatus == null)
            return false;

        return CategoryRepository.getInstance().existsByIdAndStatus(categoryId, activeStatus.getId());
    }

    /**
     * Lọc danh mục cho màn hình quản lý (với statusDescription từ JOIN)
     * Tránh gọi BUS lẻ cho mỗi dòng bảng
     */
    public BUSResult filterCategoriesPagedForManageDisplay(String keyword, int statusId, int pageIndex, int pageSize) {
        return filterCategoriesPagedForManageDisplay(keyword, statusId, 0, 0, null, null, pageIndex, pageSize);
    }

    public BUSResult filterCategoriesPagedForManageDisplay(String keyword, int statusId, int searchBy, int usageFilter,
            java.time.LocalDate createdFrom, java.time.LocalDate createdTo, int pageIndex, int pageSize) {
        String cleanKeyword = (keyword == null) ? "" : keyword.trim().toLowerCase();
        int finalStatusId = (statusId <= 0) ? -1 : statusId;
        int finalSearchBy = (searchBy == 1 || searchBy == 2) ? searchBy : 0;
        int finalUsageFilter = (usageFilter == 1 || usageFilter == 2) ? usageFilter : 0;
        int finalPageIndex = Math.max(0, pageIndex);
        int finalPageSize = (pageSize <= 0) ? DEFAULT_PAGE_SIZE : pageSize;

        PagedResponse<CategoryDisplayDTO> pagedResponse = CategoryRepository.getInstance()
                .filterCategoriesPagedDisplay(cleanKeyword, finalStatusId, finalSearchBy, finalUsageFilter,
                        createdFrom, createdTo, finalPageIndex, finalPageSize);

        return new BUSResult(BUSOperationResult.SUCCESS, null, pagedResponse);
    }

    public int getNextPotentialId() {
        return CategoryRepository.getInstance().getMaxId() + 1;
    }
}