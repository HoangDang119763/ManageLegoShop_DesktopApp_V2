package com.legoshop.service;

import com.legoshop.repository.RoleRepository;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.RoleDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.util.AppMessages;
import com.legoshop.validation.ValidationUtils;

import java.util.ArrayList;
import java.util.Objects;
import java.util.stream.Collectors;

public class RoleService extends BaseService<RoleDTO, Integer> {
    private static final RoleService INSTANCE = new RoleService();

    public static RoleService getInstance() {
        return INSTANCE;
    }

    @Override
    public ArrayList<RoleDTO> getAll() {
        // Luôn gọi DB để lấy danh sách mới nhất
        return RoleRepository.getInstance().getAll();
    }

    // Lấy danh sách cho UI (thường loại bỏ Admin để tránh sửa nhầm)
    public ArrayList<RoleDTO> getAllForUI() {
        return RoleRepository.getInstance().getAll().stream()
                .filter(role -> role.getId() != 1)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    // @Override
    // public RoleDTO getById(Integer id) {
    // return RoleRepository.getInstance().getById(id);
    // }

    @Override
    protected Integer getKey(RoleDTO obj) {
        return obj.getId();
    }

    // --- NGHIỆP VỤ CRUD ---

    public BUSResult insert(RoleDTO obj) {
        // 1. Validate đầu vào (Static validation)
        if (obj == null)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        // 2. Chuẩn hóa dữ liệu
        ValidationUtils validate = ValidationUtils.getInstance();
        obj.setName(validate.normalizeWhiteSpace(obj.getName()));

        // 3. Check logic nghiệp vụ trên DB (Không dùng Local nữa)
        // if (isNotValidRoleInput(obj))
        // return new BUSResult(BUSOperationResult.INVALID_DATA,
        // AppMessages.INVALID_DATA);

        if (isDuplicateRoleName(-1, obj.getName()))
            return new BUSResult(BUSOperationResult.CONFLICT, AppMessages.text("role-service.ten-chuc-vu-da-ton-tai"));

        // 4. Thực thi
        if (!RoleRepository.getInstance().insert(obj))
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);

        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS);
    }

    public BUSResult update(RoleDTO obj) {
        if (obj == null || obj.getId() <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        // Chặn chỉnh sửa Admin hệ thống (ID 1)
        if (obj.getId() == 1)
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("role-service.khong-the-chinh-sua-chuc-vu-he-thong"));

        // // 1. Kiểm tra tồn tại và lấy dữ liệu tươi từ DB
        // RoleDTO existing = getById(obj.getId());
        // if (existing == null)
        // return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);

        // // 2. Kiểm tra thay đổi dữ liệu (So sánh Object)
        // if (isDataUnchanged(obj, existing))
        // return new BUSResult(BUSOperationResult.SUCCESS,
        // AppMessages.OPERATION_SUCCESS);

        // 3. Validate & Check trùng tên (Chọc DB)
        if (isDuplicateRoleName(obj.getId(), obj.getName()))
            return new BUSResult(BUSOperationResult.CONFLICT, AppMessages.text("role-service.ten-chuc-vu-da-ton-tai"));

        // 4. Ghi xuống DB
        if (!RoleRepository.getInstance().update(obj))
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);

        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS);
    }

    public BUSResult delete(int roleId) {
        if (roleId <= 1)
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("role-service.khong-the-xoa-chuc-vu-nay"));

        // Check xem có nhân viên nào đang giữ Role này không (Ràng buộc HRM)
        if (EmployeeService.getInstance().countByRoleId(roleId) > 0) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("role-service.con-nhan-vien-thuoc-chuc-vu-nay-khong"));
        }

        // Xóa toàn bộ quyền của chức vụ trước khi xóa chức vụ
        int permCount = RolePermissionService.getInstance().countByRoleId(roleId);
        if (permCount > 0) {
            if (!RolePermissionService.getInstance().deleteAllByRoleId(roleId))
                return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.text("role-service.xoa-quyen-cua-chuc-vu-that-bai"));
        }

        if (!RoleRepository.getInstance().delete(roleId))
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);

        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS);
    }

    // --- CÁC HÀM HỖ TRỢ (PRIVATE - LUÔN CHỌC DB) ---

    private boolean isDuplicateRoleName(int id, String name) {
        // Gọi DAL thực hiện: SELECT COUNT(*) FROM role WHERE name = ? AND id != ?
        return RoleRepository.getInstance().existsByName(name.trim(), id);
    }

    private boolean isDataUnchanged(RoleDTO obj, RoleDTO existing) {
        ValidationUtils v = ValidationUtils.getInstance();
        return Objects.equals(existing.getName(), v.normalizeWhiteSpace(obj.getName())) &&
                Objects.equals(existing.getDescription(), v.normalizeWhiteSpace(obj.getDescription()));
    }

    @Override
    public RoleDTO getById(Integer id) {
        if (id == null || id <= 0)
            return null;
        return RoleRepository.getInstance().getById(id);
    }

}
