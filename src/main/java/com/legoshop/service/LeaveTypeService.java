package com.legoshop.service;

import com.legoshop.dto.LeaveTypeDTO;
import com.legoshop.repository.LeaveTypeRepository;
import java.util.ArrayList;

public class LeaveTypeService extends BaseService<LeaveTypeDTO, Integer> {
    public static final LeaveTypeService INSTANCE = new LeaveTypeService();

    private LeaveTypeService() {
    }

    public static LeaveTypeService getInstance() {
        return INSTANCE;
    }

    @Override
    public ArrayList<LeaveTypeDTO> getAll() {
        return LeaveTypeRepository.getInstance().getAll();
    }

    @Override
    protected Integer getKey(LeaveTypeDTO obj) {
        return obj.getId();
    }

    public LeaveTypeDTO getById(Integer id) {
        return LeaveTypeRepository.getInstance().getById(id);
    }

    public boolean insert(LeaveTypeDTO obj, int employeeRoleId, int employeeLoginId) {
        if (!isValidLeaveTypeInput(obj)) {
            return false;
        }
        return LeaveTypeRepository.getInstance().insert(obj);
    }

    public boolean update(LeaveTypeDTO obj, int employeeRoleId, int employeeLoginId) {
        if (!isValidLeaveTypeInput(obj)) {
            return false;
        }
        return LeaveTypeRepository.getInstance().update(obj);
    }

    public boolean delete(Integer id, int employeeRoleId, int employeeLoginId) {
        if (id == null || id <= 0) {
            return false;
        }
        return LeaveTypeRepository.getInstance().delete(id);
    }

    private boolean isValidLeaveTypeInput(LeaveTypeDTO obj) {
        if (obj == null) {
            return false;
        }
        if (obj.getName() == null || obj.getName().isEmpty()) {
            return false;
        }
        return true;
    }
}
