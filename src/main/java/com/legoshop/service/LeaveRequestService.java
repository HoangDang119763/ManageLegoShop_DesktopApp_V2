package com.legoshop.service;

import com.legoshop.repository.LeaveRequestRepository;
import com.legoshop.dto.LeaveRequestDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.validation.ValidationUtils;
import java.util.ArrayList;
import com.legoshop.security.SessionManagerService;
import com.legoshop.enums.PermissionKey;

public class LeaveRequestService extends BaseService<LeaveRequestDTO, Integer> {

    private static final LeaveRequestService INSTANCE = new LeaveRequestService();

    private LeaveRequestService() {}

    public static LeaveRequestService getInstance() {
        return INSTANCE;
    }

    // ================= GET =================

    @Override
    public ArrayList<LeaveRequestDTO> getAll() {
        return LeaveRequestRepository.getInstance().getAll();
    }

    @Override
    public LeaveRequestDTO getById(Integer id) {
        if (id == null || id <= 0) return null;
        return LeaveRequestRepository.getInstance().getById(id);
    }

    public ArrayList<LeaveRequestDTO> getByEmployeeId(int employeeId) {
        if (employeeId <= 0) return new ArrayList<>();
        return LeaveRequestRepository.getInstance().getByEmployeeId(employeeId);
    }

    // ================= INSERT =================

    public BUSOperationResult insert(LeaveRequestDTO obj) {
        if (!isValid(obj)) return BUSOperationResult.INVALID_DATA;

        obj.setStatusId(20); // pending

        if (obj.getContent() != null) {
            obj.setContent(ValidationUtils.getInstance()
                    .normalizeWhiteSpace(obj.getContent()));
        }

        boolean success = LeaveRequestRepository.getInstance().insert(obj);
        return success ? BUSOperationResult.SUCCESS : BUSOperationResult.DB_ERROR;
    }

    // ================= UPDATE =================

    public BUSOperationResult update(LeaveRequestDTO obj) {
        if (obj == null || obj.getId() <= 0) return BUSOperationResult.INVALID_PARAMS;

        LeaveRequestDTO old = getById(obj.getId());
        if (old == null) return BUSOperationResult.NOT_FOUND;

        if (old.getStatusId() != 20) return BUSOperationResult.CONFLICT;

        if (!isValid(obj)) return BUSOperationResult.INVALID_DATA;

        boolean success = LeaveRequestRepository.getInstance().update(obj);
        return success ? BUSOperationResult.SUCCESS : BUSOperationResult.DB_ERROR;
    }

    // ================= DELETE =================

    public BUSOperationResult delete(Integer id) {
        if (id == null || id <= 0) return BUSOperationResult.INVALID_PARAMS;

        LeaveRequestDTO existing = getById(id);
        if (existing == null) return BUSOperationResult.NOT_FOUND;

        boolean success = LeaveRequestRepository.getInstance().delete(id);
        return success ? BUSOperationResult.SUCCESS : BUSOperationResult.DB_ERROR;
    }

    // ================= STATUS =================

    public BUSOperationResult approve(int id) {
        if (!SessionManagerService.getInstance()
                .hasPermission(PermissionKey.EMPLOYEE_LEAVE_REQUEST_MANAGE)) {
            return BUSOperationResult.UNAUTHORIZED;
        }

        LeaveRequestDTO existing = getById(id);
        if (existing == null) return BUSOperationResult.NOT_FOUND;

        if (existing.getStatusId() != 20) return BUSOperationResult.CONFLICT;

        boolean success = LeaveRequestRepository.getInstance().approve(id);
        return success ? BUSOperationResult.SUCCESS : BUSOperationResult.DB_ERROR;
    }

    public BUSOperationResult reject(int id) {
        if (!SessionManagerService.getInstance()
                .hasPermission(PermissionKey.EMPLOYEE_LEAVE_REQUEST_MANAGE)) {
            return BUSOperationResult.UNAUTHORIZED;
        }

        LeaveRequestDTO existing = getById(id);
        if (existing == null) return BUSOperationResult.NOT_FOUND;

        if (existing.getStatusId() != 20) return BUSOperationResult.CONFLICT;

        boolean success = LeaveRequestRepository.getInstance().reject(id);
        return success ? BUSOperationResult.SUCCESS : BUSOperationResult.DB_ERROR;
    }

    public BUSOperationResult cancel(int id, int employeeId) {
        LeaveRequestDTO existing = getById(id);
        if (existing == null) return BUSOperationResult.NOT_FOUND;

        if (existing.getEmployeeId() != employeeId) {
            return BUSOperationResult.UNAUTHORIZED;
        }

        if (existing.getStatusId() != 20) return BUSOperationResult.CONFLICT;

        boolean success = LeaveRequestRepository.getInstance().cancel(id);
        return success ? BUSOperationResult.SUCCESS : BUSOperationResult.DB_ERROR;
    }

    // ================= VALIDATION =================

    private boolean isValid(LeaveRequestDTO obj) {
        if (obj == null) return false;

        if (obj.getLeaveTypeId() <= 0) return false;

        if (obj.getStartDate() == null || obj.getEndDate() == null) return false;

        if (obj.getEndDate().isBefore(obj.getStartDate())) return false;

        if (obj.getContent() != null && !obj.getContent().isEmpty()) {
            return ValidationUtils.getInstance()
                    .validateVietnameseText255(obj.getContent());
        }

        return true;
    }

    @Override
    protected Integer getKey(LeaveRequestDTO obj) {
        return obj.getId();
    }
}