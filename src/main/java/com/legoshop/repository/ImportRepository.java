package com.legoshop.repository;

import com.legoshop.repository.jdbc.SqlLoader;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.ImportDTO;
import com.legoshop.dto.ImportDisplayDTO;
import com.legoshop.dto.PagedResponse;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ImportRepository extends BaseRepository<ImportDTO, Integer> {
    public static final ImportRepository INSTANCE = new ImportRepository();

    private ImportRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "import", "id");
    }

    public static ImportRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected ImportDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        return new ImportDTO(
                resultSet.getInt("id"),
                resultSet.getTimestamp("created_at") != null
                        ? resultSet.getTimestamp("created_at").toLocalDateTime()
                        : null,
                resultSet.getInt("employee_id"),
                resultSet.getInt("supplier_id"),
                resultSet.getBigDecimal("total_price"),
                resultSet.getInt("status_id"));
    }

    @Override
    protected boolean shouldUseGeneratedKeys() {
        return true;
    }

    @Override
    protected void setGeneratedKey(ImportDTO obj, ResultSet generatedKeys) throws SQLException {
        if (generatedKeys.next()) {
            obj.setId(generatedKeys.getInt(1));
        }
    }

    @Override
    protected String getInsertQuery() {
        return "(created_at, employee_id, supplier_id, total_price, status_id) VALUES (?, ?, ?, ?, ?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, ImportDTO obj) throws SQLException {
        statement.setTimestamp(1, Timestamp.valueOf(obj.getCreatedAt()));
        statement.setInt(2, obj.getEmployeeId());
        statement.setInt(3, obj.getSupplierId());
        statement.setBigDecimal(4, obj.getTotalPrice());
        statement.setInt(5, obj.getStatusId());
    }

    @Override
    protected String getUpdateQuery() {
        throw new UnsupportedOperationException("Cannot update permission records.");
    }

    private ImportDisplayDTO mapResultSetToImportDisplay(ResultSet rs) throws SQLException {
        return new ImportDisplayDTO(
                rs.getInt("id"),
                rs.getTimestamp("created_at") != null
                        ? rs.getTimestamp("created_at").toLocalDateTime()
                        : null,
                rs.getInt("employee_id"),
                rs.getString("employee_name"),
                rs.getInt("supplier_id"),
                rs.getString("supplier_name"),
                rs.getBigDecimal("total_price"),
                rs.getInt("status_id"),
                rs.getString("status_description"));
    }

    /**
     * [OPTIMIZED] Get imports with filter and pagination for manage display
     */
    public PagedResponse<ImportDisplayDTO> filterImportsPagedForManage(
            int searchId, int statusId, int pageIndex, int pageSize) {
        return filterImportsPagedForManage(searchId, statusId, -1, -1, pageIndex, pageSize);
    }

    public PagedResponse<ImportDisplayDTO> filterImportsPagedForManage(
            int searchId, int statusId, int employeeId, int supplierId, int pageIndex, int pageSize) {
        return filterImportsPagedForManage(searchId, statusId, employeeId, supplierId,
                null, null, null, null, pageIndex, pageSize);
    }

    public PagedResponse<ImportDisplayDTO> filterImportsPagedForManage(
            int searchId, int statusId, int employeeId, int supplierId,
            java.time.LocalDate fromDate, java.time.LocalDate toDate,
            java.math.BigDecimal minTotal, java.math.BigDecimal maxTotal,
            int pageIndex, int pageSize) {
        List<ImportDisplayDTO> items = new ArrayList<>();
        int totalItems = 0;
        int offset = pageIndex * pageSize;

        // JOIN với status, employee, supplier tables để lấy statusDescription,
        // employeeName, supplierName
        String sql = SqlLoader.sql("import/filter-imports-paged-for-manage.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            int idx = 1;
            ps.setInt(idx++, searchId);
            ps.setInt(idx++, searchId);
            ps.setInt(idx++, statusId);
            ps.setInt(idx++, statusId);
            ps.setInt(idx++, employeeId);
            ps.setInt(idx++, employeeId);
            ps.setInt(idx++, supplierId);
            ps.setInt(idx++, supplierId);

            if (fromDate != null) {
                Timestamp ts = Timestamp.valueOf(fromDate.atStartOfDay());
                ps.setTimestamp(idx++, ts);
                ps.setTimestamp(idx++, ts);
            } else {
                ps.setNull(idx++, Types.TIMESTAMP);
                ps.setNull(idx++, Types.TIMESTAMP);
            }

            if (toDate != null) {
                Timestamp ts = Timestamp.valueOf(toDate.plusDays(1).atStartOfDay());
                ps.setTimestamp(idx++, ts);
                ps.setTimestamp(idx++, ts);
            } else {
                ps.setNull(idx++, Types.TIMESTAMP);
                ps.setNull(idx++, Types.TIMESTAMP);
            }

            if (minTotal != null) {
                ps.setBigDecimal(idx++, minTotal);
                ps.setBigDecimal(idx++, minTotal);
            } else {
                ps.setNull(idx++, Types.DECIMAL);
                ps.setNull(idx++, Types.DECIMAL);
            }

            if (maxTotal != null) {
                ps.setBigDecimal(idx++, maxTotal);
                ps.setBigDecimal(idx++, maxTotal);
            } else {
                ps.setNull(idx++, Types.DECIMAL);
                ps.setNull(idx++, Types.DECIMAL);
            }

            ps.setInt(idx++, pageSize);
            ps.setInt(idx++, offset);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (totalItems == 0)
                        totalItems = rs.getInt("total_count");
                    items.add(mapResultSetToImportDisplay(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi lọc phiếu nhập phân trang: " + e.getMessage());
        }
        return new PagedResponse<>(items, totalItems, pageIndex, pageSize);
    }

    public boolean existsBySupplierId(int supplierId) {
        // Sử dụng SELECT 1 và EXISTS để tối ưu tốc độ tối đa
        String sql = SqlLoader.sql("import/exists-by-supplier-id.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, supplierId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next(); // Trả về true nếu có ít nhất 1 dòng
            }
        } catch (SQLException e) {
            System.err.println("Error checking import existence: " + e.getMessage());
            return false;
        }
    }

    public boolean existsByEmployeeId(int employeeId) {
        // Sử dụng SELECT 1 và EXISTS để tối ưu tốc độ tối đa
        String sql = SqlLoader.sql("import/exists-by-employee-id.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next(); // Trả về true nếu có ít nhất 1 dòng
            }
        } catch (SQLException e) {
            System.err.println("Error checking import existence: " + e.getMessage());
            return false;
        }
    }

    /**
     * Insert Import using provided connection (for transaction)
     * Thêm phiếu nhập sử dụng connection được cung cấp (cho transaction)
     */
    public boolean insert(Connection connection, ImportDTO obj) {
        // SQL: id tự tăng nên không cần chèn, created_at mặc định CURRENT_TIMESTAMP
        String sql = SqlLoader.sql("import/insert.sql");

        try (PreparedStatement statement = connection.prepareStatement(sql, new String[] { "id" })) {

            // 1. Set các tham số (Mapping trực tiếp từ DTO sang DB)
            statement.setInt(1, obj.getEmployeeId());
            statement.setInt(2, obj.getSupplierId());
            statement.setBigDecimal(3, obj.getTotalPrice());
            statement.setInt(4, obj.getStatusId());

            // 2. Thực thi lệnh
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                return false;
            }

            // 3. Lấy ID tự tăng vừa được sinh ra (Cực kỳ quan trọng để lưu Detail)
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    obj.setId(generatedKeys.getInt(1)); // Gán ngược ID vào object DTO
                } else {
                    throw new SQLException("Inserting import failed, no ID obtained.");
                }
            }

            return true;

        } catch (SQLException e) {
            System.err.println("Error inserting into import table: " + e.getMessage());
            return false;
        }
    }

    public boolean updateStatus(Connection conn, int importId, int newStatusId) throws SQLException {
        String sql = SqlLoader.sql("import/update-status.sql");

        // Không dùng try-with-resources cho Connection ở đây vì conn được truyền từ BUS
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, newStatusId);
            ps.setInt(2, importId);

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            // Log lỗi và ném ra ngoài để BUS thực hiện Rollback
            System.err.println("Error updating import status: " + e.getMessage());
            throw e;
        }
    }

    /**
     * Delete import using provided connection (for transaction)
     * Xóa phiếu nhập sử dụng connection được cung cấp (cho transaction)
     */
    public boolean delete(Connection conn, int importId) {
        String sql = SqlLoader.sql("import/delete.sql");

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, importId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error deleting import: " + e.getMessage());
            return false;
        }
    }

}
