package com.legoshop.service;

import com.legoshop.repository.RolePermissionRepository;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.RolePermissionDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.util.AppMessages;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class RolePermissionService extends BaseService<RolePermissionDTO, Integer> {
    private static final RolePermissionService INSTANCE = new RolePermissionService();

    private RolePermissionService() {
    }

    public static RolePermissionService getInstance() {
        return INSTANCE;
    }

    @Override
    public ArrayList<RolePermissionDTO> getAll() {
        return RolePermissionRepository.getInstance().getAll();
    }

    @Override
    public RolePermissionDTO getById(Integer id) {
        // Với bảng quan hệ n-n, getById thường không dùng theo 1 ID duy nhất
        return null;
    }

    public ArrayList<RolePermissionDTO> getAllByRoleId(int roleId) {
        return RolePermissionRepository.getInstance().getAllRolePermissionByRoleId(roleId);
    }

    /**
     * Logic Mới: Cập nhật quyền (Toggle)
     * Nếu isSelected = true -> Thêm vào DB
     * Nếu isSelected = false -> Xóa khỏi DB
     */
    public BUSResult togglePermission(int roleId, int permissionId, boolean isSelected) {
        if (roleId <= 0 || permissionId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        // Chặn chỉnh sửa Admin (RoleID = 1)
        if (roleId == 1)
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("role-permission-service.khong-the-chinh-sua-quyen-cua-admin-he"));

        boolean success;
        if (isSelected) {
            // Cấp quyền: Thêm bản ghi
            if (RolePermissionRepository.getInstance().exists(roleId, permissionId))
                return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("role-permission-service.da-co-quyen-nay"));
            success = RolePermissionRepository.getInstance().insert(new RolePermissionDTO(roleId, permissionId));
        } else {
            // Tước quyền: Xóa bản ghi
            success = RolePermissionRepository.getInstance().revokePermission(roleId, permissionId);
        }

        if (!success)
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);

        // Đánh dấu yêu cầu đăng nhập lại cho các User thuộc Role này
        AccountService.getInstance().setRequireReloginByRoleId(roleId, true);

        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS);
    }

    public boolean hasPermission(int roleId, int permissionId) {
        return RolePermissionRepository.getInstance().exists(roleId, permissionId);
    }

    /**
     * Cập nhật toàn bộ danh sách quyền cho một Role dựa trên tập permissionId mới.
     * Được dùng khi nhấn nút "Lưu" trong màn phân quyền.
     */
    public BUSResult updateRolePermissions(int roleId, Set<Integer> newPermissionIds) {
        if (roleId <= 0 || newPermissionIds == null) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }

        // Không cho chỉnh sửa quyền của Admin hệ thống
        if (roleId == 1) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("role-permission-service.khong-the-chinh-sua-quyen-cua-admin-he"));
        }

        // Lấy danh sách hiện tại từ DB
        ArrayList<RolePermissionDTO> current = getAllByRoleId(roleId);
        Set<Integer> currentIds = new HashSet<>();
        for (RolePermissionDTO rp : current) {
            currentIds.add(rp.getPermissionId());
        }

        // Tính toán tập cần thêm / cần xóa
        Set<Integer> toInsert = new HashSet<>(newPermissionIds);
        toInsert.removeAll(currentIds);

        Set<Integer> toDelete = new HashSet<>(currentIds);
        toDelete.removeAll(newPermissionIds);

        boolean success = true;

        if (!toInsert.isEmpty()) {
            success = RolePermissionRepository.getInstance()
                    .insertListRolePermission(roleId, new ArrayList<>(toInsert));
        }

        if (success && !toDelete.isEmpty()) {
            for (Integer permissionId : toDelete) {
                if (!RolePermissionRepository.getInstance().revokePermission(roleId, permissionId)) {
                    success = false;
                    break;
                }
            }
        }

        if (!success) {
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }

        // Đánh dấu yêu cầu đăng nhập lại cho các User thuộc Role này
        AccountService.getInstance().setRequireReloginByRoleId(roleId, true);

        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS);
    }

    public int countByRoleId(int roleId) {
        if (roleId <= 0) {
            return 0;
        }
        return RolePermissionRepository.getInstance().countByRoleId(roleId);
    }

    public boolean deleteAllByRoleId(int roleId) {
        if (roleId <= 0) return false;
        return RolePermissionRepository.getInstance().deleteAllByRoleId(roleId);
    }

    @Override
    protected Integer getKey(RolePermissionDTO obj) {
        return obj.getPermissionId();
    }

    public Set<Integer> getAllowedModuleIdsByRoleId(int roleId) {
        if (roleId <= 0)
            return new HashSet<>();
        return RolePermissionRepository.getInstance().getAllowedModuleIdsByRoleId(roleId);
    }
}
