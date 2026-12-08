package com.legoshop.service;

import com.legoshop.repository.HolidayRepository;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.HolidayDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.util.AppMessages;
import com.legoshop.validation.ValidationUtils;

import java.util.ArrayList;

public class HolidayService extends BaseService<HolidayDTO, Integer> {
    private static final HolidayService INSTANCE = new HolidayService();

    private HolidayService() {
    }

    public static HolidayService getInstance() {
        return INSTANCE;
    }

    @Override
    public ArrayList<HolidayDTO> getAll() {
        return HolidayRepository.getInstance().getAll();
    }

    @Override
    public HolidayDTO getById(Integer id) {
        if (id == null || id <= 0)
            return null;
        return HolidayRepository.getInstance().getById(id);
    }

    @Override
    protected Integer getKey(HolidayDTO obj) {
        return obj.getId();
    }

    public int nextId() {
        return HolidayRepository.getInstance().getLastIdEver() + 1;
    }

    public BUSResult insert(HolidayDTO obj) {
        if (obj == null)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        // Normalize
        ValidationUtils validate = ValidationUtils.getInstance();
        obj.setName(validate.normalizeWhiteSpace(obj.getName()));

        if (!isValidHolidayInput(obj))
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);

        if (HolidayRepository.getInstance().existsByNameAndDate(obj.getName(), obj.getDate(), -1))
            return new BUSResult(BUSOperationResult.CONFLICT, "Ngày lễ này (tên và ngày) đã tồn tại trong hệ thống");

        if (!HolidayRepository.getInstance().insert(obj))
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);

        return new BUSResult(BUSOperationResult.SUCCESS, "Thêm ngày lễ thành công");
    }

    public BUSResult update(HolidayDTO obj) {
        if (obj == null)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        // Normalize
        ValidationUtils validate = ValidationUtils.getInstance();
        obj.setName(validate.normalizeWhiteSpace(obj.getName()));

        if (!isValidHolidayInput(obj))
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);

        if (HolidayRepository.getInstance().existsByNameAndDate(obj.getName(), obj.getDate(), obj.getId()))
            return new BUSResult(BUSOperationResult.CONFLICT, "Ngày lễ này (tên và ngày) đã tồn tại trong hệ thống");

        if (!HolidayRepository.getInstance().update(obj))
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);

        return new BUSResult(BUSOperationResult.SUCCESS, "Cập nhật ngày lễ thành công");
    }

    public BUSResult delete(int id) {
        if (id <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        HolidayDTO holiday = HolidayRepository.getInstance().getById(id);
        if (holiday == null)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, "Ngày lễ không tồn tại");

        // Kiểm tra ngày lễ đã qua chưa - chỉ cho xóa nếu ngày lễ chưa qua (future)
        if (HolidayRepository.getInstance().isHolidayPassed(holiday.getDate()))
            return new BUSResult(BUSOperationResult.FAIL, "Không thể xóa ngày lễ đã qua");

        if (!HolidayRepository.getInstance().delete(id))
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);

        return new BUSResult(BUSOperationResult.SUCCESS, "Xóa ngày lễ thành công");
    }

    private boolean isValidHolidayInput(HolidayDTO obj) {
        if (obj.getName() == null || obj.getName().trim().isEmpty())
            return false;

        if (obj.getName().length() > 255)
            return false;

        if (obj.getDate() == null)
            return false;

        return true;
    }

    public BUSResult filterHolidaysPagedForManageDisplay(String keyword, int pageIndex, int pageSize) {
        String cleanKeyword = (keyword == null) ? "" : keyword.trim().toLowerCase();
        int finalPageIndex = Math.max(0, pageIndex);
        int finalPageSize = (pageSize <= 0) ? 15 : pageSize;

        PagedResponse<HolidayDTO> pagedResponse = HolidayRepository.getInstance()
                .filterHolidaysPagedDisplay(cleanKeyword, finalPageIndex, finalPageSize);

        return new BUSResult(BUSOperationResult.SUCCESS, null, pagedResponse);
    }
}
