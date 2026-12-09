package com.legoshop.service;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;
import com.legoshop.repository.DetailImportRepository;
import com.legoshop.repository.ImportRepository;
import com.legoshop.repository.ProductRepository;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.DetailImportDTO;
import com.legoshop.dto.DetailPushedInfoDTO;
import com.legoshop.dto.ImportDTO;
import com.legoshop.dto.ImportDisplayDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.dto.PriceUpdateInfoDTO;
import com.legoshop.dto.ProductDisplayForImportDTO;
import com.legoshop.dto.TempDetailImportDTO;
import com.legoshop.dto.UpdateStockInfoDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.enums.StatusType;
import com.legoshop.enums.Status;
import com.legoshop.util.AppMessages;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class ImportService extends BaseService<ImportDTO, Integer> {
    private static final ImportService INSTANCE = new ImportService();

    public static ImportService getInstance() {
        return INSTANCE;
    }

    @Override
    public ArrayList<ImportDTO> getAll() {
        return ImportRepository.getInstance().getAll();
    }

    @Override
    protected Integer getKey(ImportDTO obj) {
        return obj.getId();
    }

    public int nextId() {
        return ImportRepository.getInstance().getLastIdEver() + 1;
    }

    public boolean isProductInAnyImport(String productId) {
        DetailImportService detailImportService = DetailImportService.getInstance();

        // 2. Sử dụng Stream để tìm kiếm nhanh và hiện đại
        // Kiểm tra xem có bất kỳ dòng chi tiết nhập hàng nào chứa mã sản phẩm này không
        return detailImportService.getAll().stream()
                .anyMatch(detail -> detail.getProductId().equals(productId));
    }

    @Override
    public ImportDTO getById(Integer id) {
        if (id == null || id <= 0)
            return null;
        return ImportRepository.getInstance().getById(id);
    }

    public boolean isSupplierInAnyImport(int supplierId) {
        if (supplierId <= 0)
            return false;
        return ImportRepository.getInstance().existsBySupplierId(supplierId);
    }

    public boolean isEmployeeInAnyImport(int employeeId) {
        if (employeeId <= 0)
            return false;
        return ImportRepository.getInstance().existsByEmployeeId(employeeId);
    }

    /**
     * [OPTIMIZED] Filter imports with pagination for manage display
     */
    public BUSResult filterImportsPagedForManage(String keyword, int statusId, int pageIndex, int pageSize) {
        return filterImportsPagedForManage(keyword, statusId, -1, -1, pageIndex, pageSize);
    }

    public BUSResult filterImportsPagedForManage(String keyword, int statusId, int employeeId, int supplierId,
            int pageIndex, int pageSize) {
        int finalPageIndex = Math.max(0, pageIndex);
        int finalPageSize = (pageSize <= 0) ? 10 : pageSize;
        int finalSearchId = -1;
        try {
            if (keyword != null && !keyword.trim().isEmpty()) {
                finalSearchId = Integer.parseInt(keyword.trim());
            }
        } catch (NumberFormatException e) {
            finalSearchId = -1;
        }
        int finalStatusId = (statusId <= 0) ? -1 : statusId;
        int finalEmployeeId = (employeeId <= 0) ? -1 : employeeId;
        int finalSupplierId = (supplierId <= 0) ? -1 : supplierId;

        // Gọi DAL với JOIN để lấy dữ liệu hoàn chỉnh
        PagedResponse<ImportDisplayDTO> pagedData = ImportRepository.getInstance()
                .filterImportsPagedForManage(finalSearchId, finalStatusId, finalEmployeeId, finalSupplierId,
                        finalPageIndex, finalPageSize);
        if (pagedData == null) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.UNKNOWN_ERROR);
        }

        return new BUSResult(BUSOperationResult.SUCCESS, null, pagedData);
    }

    /**
     * Insert Import with Detail Imports using transaction (Optimized Batch Version)
     * Tạo phiếu nhập với các chi tiết phiếu nhập sử dụng transaction - trạng thái
     * ban đầu là DRAFT
     *
     * @param importDTO        the import record
     * @param detailImportList the list of detail import records
     * @return BUSResult with status and message
     */
    public BUSResult insertFullImport(ImportDTO importDTO, List<DetailImportDTO> detailImportList) {
        // 1. Validate parameters
        if (importDTO == null || detailImportList == null || detailImportList.isEmpty())
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        Connection conn = null;
        BUSResult finalResult = null;
        String finalMessage = "";

        try {
            // Get connection from pool
            conn = LegacyConnectionBridge.getInstance().getConnectionFactory().newConnection();
            conn.setAutoCommit(false);

            // Set status to DRAFT - tạo bản nháp
            int draftStatusId = StatusService.getInstance()
                    .getByTypeAndStatusName(StatusType.IMPORT, Status.Import.DRAFT).getId();
            importDTO.setStatusId(draftStatusId);

            // Step A: Insert Import master record
            if (!ImportRepository.getInstance().insert(conn, importDTO)) {
                throw new Exception("IMPORT_MASTER_FAIL");
            }

            // Step B: Insert Detail Import records
            if (!DetailImportRepository.getInstance().insertAllDetailImportByImportId(conn, importDTO.getId(),
                    new ArrayList<>(detailImportList))) {
                throw new Exception("DETAIL_IMPORT_FAIL");
            }

            // Commit transaction
            conn.commit();

            finalMessage = "Tạo phiếu nhập thành công! (Trạng thái: DRAFT - Chưa duyệt)";
            finalResult = new BUSResult(BUSOperationResult.SUCCESS, finalMessage);

        } catch (Exception e) {
            // Rollback on any error
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ex) {
                    ex.printStackTrace();
                }
            }

            // Return appropriate error message
            String errCode = e.getMessage();
            if ("IMPORT_MASTER_FAIL".equals(errCode)) {
                finalResult = new BUSResult(BUSOperationResult.FAIL, AppMessages.text("import-service.loi-khi-tao-phieu-nhap"));
            } else if ("DETAIL_IMPORT_FAIL".equals(errCode)) {
                finalResult = new BUSResult(BUSOperationResult.FAIL, AppMessages.text("import-service.loi-khi-tao-chi-tiet-phieu-nhap"));
            } else {
                finalResult = new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR + ": " + errCode);
            }
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
        }

        return finalResult;
    }

    /**
     * Approve an import in DRAFT status - thực hiện duyệt phiếu nhập
     * Cập nhật tồn kho, giá bán sản phẩm theo quy tắc
     *
     * @param importId the import ID to approve
     * @return BUSResult with status and message
     */
    public BUSResult approveImport(Integer importId) {
        if (importId == null || importId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        Connection conn = null;
        BUSResult finalResult = null;
        String finalMessage = "";

        try {
            // Get connection from pool
            conn = LegacyConnectionBridge.getInstance().getConnectionFactory().newConnection();
            conn.setAutoCommit(false);

            // Get import and verify status is DRAFT
            ImportDTO importDTO = ImportRepository.getInstance().getById(importId);
            if (importDTO == null) {
                return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("import-service.khong-tim-thay-phieu-nhap"));
            }

            int draftStatusId = StatusService.getInstance()
                    .getByTypeAndStatusName(StatusType.IMPORT, Status.Import.DRAFT).getId();

            if (importDTO.getStatusId() != draftStatusId) {
                return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("import-service.chi-co-the-duyet-cac-phieu-nhap-o"));
            }

            // Get detail import list
            ArrayList<DetailImportDTO> detailImportList = DetailImportRepository.getInstance()
                    .getAllDetailImportByImportId(conn, importId);

            if (detailImportList == null || detailImportList.isEmpty()) {
                return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("import-service.phieu-nhap-khong-co-chi-tiet-san-pham"));
            }

            int inCompletedStatusId = StatusService.getInstance()
                    .getByTypeAndStatusName(StatusType.IMPORT, Status.Import.INCOMPLETED).getId();
            int completedStatusId = StatusService.getInstance()
                    .getByTypeAndStatusName(StatusType.IMPORT, Status.Import.COMPLETED).getId();

            // Step C: Batch lấy tồn kho của tất cả sản phẩm (1 query)
            List<String> productIds = detailImportList.stream()
                    .map(DetailImportDTO::getProductId)
                    .collect(Collectors.toList());
            Map<String, Integer> stockMap = ProductRepository.getInstance().getStocksByProductIds(conn, productIds);

            // Step D: Duyệt danh sách detail 1 lần để tạo 3 danh sách batch
            List<UpdateStockInfoDTO> stockUpdateList = new ArrayList<>();
            List<PriceUpdateInfoDTO> priceUpdateList = new ArrayList<>();
            List<DetailPushedInfoDTO> pushedUpdateList = new ArrayList<>();
            int pushedCount = 0;

            for (DetailImportDTO detail : detailImportList) {
                int currentStock = stockMap.getOrDefault(detail.getProductId(), 0);

                // Chỉ cập nhật stock và giá nếu stock = 0
                if (currentStock == 0) {
                    // Cập nhật tồn kho
                    stockUpdateList.add(new UpdateStockInfoDTO(detail.getProductId(), detail.getQuantity()));
                    // Cập nhật giá: sellingPrice = importPrice * (1 + profitPercent / 100)
                    java.math.BigDecimal importPrice = detail.getPrice();
                    java.math.BigDecimal sellingPrice = importPrice.multiply(
                            java.math.BigDecimal.ONE.add(
                                    detail.getProfitPercent().divide(BigDecimal.valueOf(100), 2,
                                            RoundingMode.HALF_UP)));
                    priceUpdateList.add(new PriceUpdateInfoDTO(detail.getProductId(), importPrice, sellingPrice));
                    // Đánh dấu là đã đẩy giá
                    pushedUpdateList.add(new DetailPushedInfoDTO(detail.getProductId(), true));
                    pushedCount++;
                } else {
                    // Stock > 0, không update stock và giá, đánh dấu là chưa đẩy
                    pushedUpdateList.add(new DetailPushedInfoDTO(detail.getProductId(), false));
                }
            }

            // Step E: Batch update stock (1 query)
            if (!ProductRepository.getInstance().batchUpdateStock(conn, stockUpdateList)) {
                throw new Exception("UPDATE_STOCK_FAIL");
            }

            // Step F: Batch update prices nếu có (1 query)
            if (!priceUpdateList.isEmpty()) {
                if (!ProductRepository.getInstance().batchUpdatePriceAfterImport(conn, priceUpdateList)) {
                    throw new Exception("UPDATE_PRICE_FAIL");
                }
            }

            // Step G: Batch update is_pushed (1 query)
            if (!DetailImportRepository.getInstance().batchUpdateIsPushed(conn, importId, pushedUpdateList)) {
                throw new Exception("UPDATE_PUSHED_FAIL");
            }

            // Step H: Update status - check xem toàn bộ được push hay không
            boolean isAllPushed = pushedCount == detailImportList.size();
            int newStatusId = isAllPushed ? completedStatusId : inCompletedStatusId;

            if (!ImportRepository.getInstance().updateStatus(conn, importId, newStatusId)) {
                throw new Exception("UPDATE_STATUS_FAIL");
            }

            // Commit transaction
            conn.commit();

            // Xây dựng Final Message
            finalMessage = String.format("Duyệt phiếu nhập thành công! (Đã đẩy giá %d/%d sản phẩm).", pushedCount,
                    detailImportList.size());
            if (!isAllPushed) {
                finalMessage += "\nLưu ý: Một số sản phẩm vẫn giữ giá cũ do còn tồn kho.";
            }

            finalResult = new BUSResult(BUSOperationResult.SUCCESS, finalMessage);

        } catch (Exception e) {
            // Rollback on any error
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ex) {
                    ex.printStackTrace();
                }
            }

            // Return appropriate error message
            String errCode = e.getMessage();
            if ("UPDATE_STOCK_FAIL".equals(errCode)) {
                finalResult = new BUSResult(BUSOperationResult.FAIL, AppMessages.text("invoice-service.loi-khi-cap-nhat-ton-kho-san-pham"));
            } else if ("UPDATE_PRICE_FAIL".equals(errCode)) {
                finalResult = new BUSResult(BUSOperationResult.FAIL, AppMessages.text("invoice-service.loi-khi-cap-nhat-gia-ban-moi"));
            } else if ("UPDATE_PUSHED_FAIL".equals(errCode)) {
                finalResult = new BUSResult(BUSOperationResult.FAIL, AppMessages.text("import-service.loi-khi-cap-nhat-trang-thai-pushed"));
            } else if ("UPDATE_STATUS_FAIL".equals(errCode)) {
                finalResult = new BUSResult(BUSOperationResult.FAIL, AppMessages.text("invoice-service.loi-khi-cap-nhat-trang-thai-phieu-nhap"));
            } else {
                finalResult = new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR + ": " + errCode);
            }
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
        }

        return finalResult;
    }

    /**
     * Delete an import in DRAFT status - xóa phiếu nhập (chỉ xóa được khi trạng
     * thái DRAFT)
     *
     * @param importId the import ID to delete
     * @return BUSResult with status and message
     */
    public BUSResult deleteImport(Integer importId) {
        if (importId == null || importId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        Connection conn = null;
        BUSResult finalResult = null;

        try {
            // Get connection from pool
            conn = LegacyConnectionBridge.getInstance().getConnectionFactory().newConnection();
            conn.setAutoCommit(false);

            // Get import and verify status is DRAFT
            ImportDTO importDTO = ImportRepository.getInstance().getById(importId);
            if (importDTO == null) {
                return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("import-service.khong-tim-thay-phieu-nhap"));
            }

            int draftStatusId = StatusService.getInstance()
                    .getByTypeAndStatusName(StatusType.IMPORT, Status.Import.DRAFT).getId();

            if (importDTO.getStatusId() != draftStatusId) {
                return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("import-service.chi-co-the-xoa-cac-phieu-nhap-o"));
            }

            // Delete detail imports first
            if (!DetailImportRepository.getInstance().deleteByImportId(conn, importId)) {
                throw new Exception("DELETE_DETAIL_FAIL");
            }

            // Delete master import
            if (!ImportRepository.getInstance().delete(conn, importId)) {
                throw new Exception("DELETE_MASTER_FAIL");
            }

            // Commit transaction
            conn.commit();

            finalResult = new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("import-service.xoa-phieu-nhap-thanh-cong"));

        } catch (Exception e) {
            // Rollback on any error
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ex) {
                    ex.printStackTrace();
                }
            }

            // Return appropriate error message
            String errCode = e.getMessage();
            if ("DELETE_DETAIL_FAIL".equals(errCode)) {
                finalResult = new BUSResult(BUSOperationResult.FAIL, AppMessages.text("import-service.loi-khi-xoa-chi-tiet-phieu-nhap"));
            } else if ("DELETE_MASTER_FAIL".equals(errCode)) {
                finalResult = new BUSResult(BUSOperationResult.FAIL, AppMessages.text("import-service.loi-khi-xoa-phieu-nhap"));
            } else {
                finalResult = new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR + ": " + errCode);
            }
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
        }

        return finalResult;
    }

    /**
     * Validate imported data from Excel
     * Check:
     * 1. Duplicate productId (nhiều hơn 1 dòng cùng productId)
     * 2. ProductId có khớp với điều kiện nhập (phải có trong danh sách sản phẩm hợp
     * lệ)
     * 
     * @param importedData  danh sách dữ liệu nhập từ Excel
     * @param validProducts danh sách sản phẩm hợp lệ (từ filter hiện tại)
     * @return BUSResult - SUCCESS nếu hợp lệ, FAIL nếu có lỗi với message chi tiết
     */
    public BUSResult validateImportData(List<TempDetailImportDTO> importedData) {
        List<ProductDisplayForImportDTO> validProducts = ProductService.getInstance().getAllActive();
        if (importedData == null || importedData.isEmpty()) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("import-service.danh-sach-du-lieu-nhap-trong"));
        }

        if (validProducts == null || validProducts.isEmpty()) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("import-service.khong-co-san-pham-hop-le-de-nhap"));
        }

        // Tạo Map các productId hợp lệ để tìm kiếm nhanh
        Set<String> validProductIds = new HashSet<>();
        for (ProductDisplayForImportDTO product : validProducts) {
            validProductIds.add(product.getId());
        }

        // Track duplicate productIds
        Set<String> seenProductIds = new HashSet<>();
        Set<String> duplicateProductIds = new HashSet<>();

        // Track invalid productIds and their row numbers
        List<String> invalidProductLines = new ArrayList<>();

        // Kiểm tra từng dòng
        for (int rowIndex = 0; rowIndex < importedData.size(); rowIndex++) {
            TempDetailImportDTO item = importedData.get(rowIndex);
            String productId = item.getProductId();
            int lineNumber = rowIndex + 1; // Dòng bắt đầu từ 1 (dòng 0 là header)

            // Check 1: Duplicate productId
            if (seenProductIds.contains(productId)) {
                duplicateProductIds.add(productId);
            }
            seenProductIds.add(productId);

            // Check 2: ProductId có hợp lệ không
            if (!validProductIds.contains(productId)) {
                invalidProductLines.add("Dòng " + lineNumber + ": Mã SP '" + productId + "' không hợp lệ");
            }
        }

        // Build error message
        StringBuilder errorMessage = new StringBuilder();

        // Report duplicate productIds
        if (!duplicateProductIds.isEmpty()) {
            errorMessage.append("Mã sản phẩm bị trùng lặp:\n");
            for (String dupId : duplicateProductIds) {
                List<Integer> lineNumbers = new ArrayList<>();
                for (int i = 0; i < importedData.size(); i++) {
                    if (importedData.get(i).getProductId().equals(dupId)) {
                        lineNumbers.add(i + 1);
                    }
                }
                errorMessage.append("- '").append(dupId).append("': ").append(lineNumbers).append("\n");
            }
            errorMessage.append("\n");
        }

        // Report invalid productIds
        if (!invalidProductLines.isEmpty()) {
            errorMessage.append("Mã sản phẩm không hợp lệ:\n");
            for (String line : invalidProductLines) {
                errorMessage.append("- ").append(line).append("\n");
            }
        }

        // If no errors, return success
        if (duplicateProductIds.isEmpty() && invalidProductLines.isEmpty()) {
            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("import-service.du-lieu-nhap-hop-le"));
        }

        // Return error with detailed message
        return new BUSResult(BUSOperationResult.FAIL, errorMessage.toString().trim());
    }
}
