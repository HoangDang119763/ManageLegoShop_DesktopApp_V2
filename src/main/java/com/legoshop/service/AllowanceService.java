package com.legoshop.service;

import com.legoshop.dto.AllowanceDTO;
import com.legoshop.repository.AllowanceRepository;
import com.legoshop.validation.ValidationUtils;
import java.util.ArrayList;

public class AllowanceService extends BaseService<AllowanceDTO, Integer> {
    public static final AllowanceService INSTANCE = new AllowanceService();

    private AllowanceService() {
    }

    public static AllowanceService getInstance() {
        return INSTANCE;
    }

    @Override
    public ArrayList<AllowanceDTO> getAll() {
        return AllowanceRepository.getInstance().getAll();
    }

    @Override
    protected Integer getKey(AllowanceDTO obj) {
        return obj.getId();
    }

    public AllowanceDTO getById(Integer id) {
        return AllowanceRepository.getInstance().getById(id);
    }

    public AllowanceDTO getByName(String name) {
        ArrayList<AllowanceDTO> allAllowances = getAll();
        for (AllowanceDTO allowance : allAllowances) {
            if (allowance.getName() != null && allowance.getName().equalsIgnoreCase(name)) {
                return allowance;
            }
        }
        return null;
    }

    public ArrayList<AllowanceDTO> searchByName(String keyword) {
        ArrayList<AllowanceDTO> allAllowances = getAll();
        ArrayList<AllowanceDTO> result = new ArrayList<>();
        for (AllowanceDTO allowance : allAllowances) {
            if (allowance.getName() != null && allowance.getName().toLowerCase().contains(keyword.toLowerCase())) {
                result.add(allowance);
            }
        }
        return result;
    }

    public boolean insert(AllowanceDTO obj, int employeeRoleId, int employeeLoginId) {
        if (!isValidAllowanceInput(obj)) {
            return false;
        }
        return AllowanceRepository.getInstance().insert(obj);
    }

    public boolean update(AllowanceDTO obj, int employeeRoleId, int employeeLoginId) {
        if (!isValidAllowanceInput(obj)) {
            return false;
        }
        return AllowanceRepository.getInstance().update(obj);
    }

    public boolean delete(Integer id, int employeeRoleId, int employeeLoginId) {
        if (id == null || id <= 0) {
            return false;
        }
        return AllowanceRepository.getInstance().delete(id);
    }

    private boolean isValidAllowanceInput(AllowanceDTO obj) {
        if (obj == null) {
            return false;
        }
        if (obj.getName() == null || obj.getName().trim().isEmpty()) {
            return false;
        }
        if (obj.getName().length() > 100) {
            return false;
        }
        ValidationUtils validator = ValidationUtils.getInstance();
        if (obj.getAmount() != null && !validator.validateBigDecimal(obj.getAmount(), 15, 2, true)) {
            return false;
        }
        return true;
    }
}
