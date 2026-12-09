package com.legoshop.service;

import com.legoshop.repository.PositionRepository;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.PositionDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.util.AppMessages;
import com.legoshop.validation.ValidationUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Locale;

public class PositionService extends BaseService<PositionDTO, Integer> {
    private static final PositionService INSTANCE = new PositionService();

    private PositionService() {
    }

    public static PositionService getInstance() {
        return INSTANCE;
    }

    @Override
    public ArrayList<PositionDTO> getAll() {
        return PositionRepository.getInstance().getAll();
    }

    @Override
    protected Integer getKey(PositionDTO obj) {
        return obj.getId();
    }

    @Override
    public PositionDTO getById(Integer id) {
        if (id == null || id <= 0)
            return null;
        return PositionRepository.getInstance().getById(id);
    }

    // ===== CRUD cho Position dùng ở màn hình phòng ban & chức vụ =====

    public BUSResult insert(PositionDTO dto) {
        if (dto == null) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }

        ValidationUtils v = ValidationUtils.getInstance();
        String name = v.normalizeWhiteSpace(dto.getName());
        if (name == null || name.isEmpty() || !v.validateVietnameseText100(name)) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);
        }
        dto.setName(name);

        BigDecimal wage = dto.getWage();
        if (wage == null || !v.validateBigDecimal(wage, 15, 2, false) || wage.compareTo(BigDecimal.ZERO) <= 0) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.text("position-service.luong-co-ban-khong-hop-le"));
        }

        String lower = name.toLowerCase(Locale.ROOT);
        boolean duplicated = PositionRepository.getInstance().getAll().stream()
                .anyMatch(p -> p.getName() != null && p.getName().toLowerCase(Locale.ROOT).equals(lower));
        if (duplicated) {
            return new BUSResult(BUSOperationResult.CONFLICT, AppMessages.text("position-service.ten-chuc-vu-da-ton-tai"));
        }

        if (!PositionRepository.getInstance().insert(dto)) {
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }

        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS);
    }

    public BUSResult update(PositionDTO dto) {
        if (dto == null || dto.getId() == null || dto.getId() <= 0) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }

        ValidationUtils v = ValidationUtils.getInstance();
        String name = v.normalizeWhiteSpace(dto.getName());
        if (name == null || name.isEmpty() || !v.validateVietnameseText100(name)) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);
        }
        dto.setName(name);

        BigDecimal wage = dto.getWage();
        if (wage == null || !v.validateBigDecimal(wage, 15, 2, false) || wage.compareTo(BigDecimal.ZERO) <= 0) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.text("position-service.luong-co-ban-khong-hop-le"));
        }

        String lower = name.toLowerCase(Locale.ROOT);
        boolean duplicated = PositionRepository.getInstance().getAll().stream()
                .anyMatch(p -> !p.getId().equals(dto.getId()) && p.getName() != null
                        && p.getName().toLowerCase(Locale.ROOT).equals(lower));
        if (duplicated) {
            return new BUSResult(BUSOperationResult.CONFLICT, AppMessages.text("position-service.ten-chuc-vu-da-ton-tai"));
        }

        if (!PositionRepository.getInstance().update(dto)) {
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }

        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS);
    }

    public BUSResult delete(int id) {
        if (id <= 0) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }

        // TODO: có thể check ràng buộc với employee.position_id sau
        if (!PositionRepository.getInstance().delete(id)) {
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }

        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.OPERATION_SUCCESS);
    }
}
