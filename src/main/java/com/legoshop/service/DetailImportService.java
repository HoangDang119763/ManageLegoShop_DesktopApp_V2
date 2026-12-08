package com.legoshop.service;

import com.legoshop.repository.DetailImportRepository;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.DetailImportDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.util.AppMessages;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;

public class DetailImportService extends BaseService<DetailImportDTO, Integer> {
    private static final DetailImportService INSTANCE = new DetailImportService();

    public static DetailImportService getInstance() {
        return INSTANCE;
    }

    @Override
    public ArrayList<DetailImportDTO> getAll() {
        return DetailImportRepository.getInstance().getAll();
    }

    @Override
    protected Integer getKey(DetailImportDTO obj) {
        return obj.getImportId();
    }

    public BUSResult getAllDetailImportByImportId(int importId) {
        if (importId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS, new ArrayList<>());
        ArrayList<DetailImportDTO> detailImports = DetailImportRepository.getInstance().getAllDetailImportByImportId(importId);
        if (detailImports.isEmpty())
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND, new ArrayList<>());
        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.IMPORT_DETAIL_LOAD_SUCCESS, detailImports);
    }

    @Override
    public DetailImportDTO getById(Integer id) {
        if (id == null || id <= 0)
            return null;
        return DetailImportRepository.getInstance().getById(id);
    }

    /**
     * Insert Detail Imports using provided connection (for transaction)
     * Thêm chi tiết phiếu nhập sử dụng connection được cung cấp (cho transaction)
     *
     * @param conn       the database connection
     * @param importId   the import id
     * @param detailList the list of detail import records
     * @return true if success, false otherwise
     */
    public boolean insertDetailImportWithConn(Connection conn, int importId, List<DetailImportDTO> detailList) {
        if (conn == null || importId <= 0 || detailList == null || detailList.isEmpty())
            return false;

        return DetailImportRepository.getInstance().insertAllDetailImportByImportId(conn, importId,
                new ArrayList<>(detailList));
    }
}
