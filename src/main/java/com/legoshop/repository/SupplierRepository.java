package com.legoshop.repository;

import com.legoshop.repository.jdbc.SqlLoader;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;
import com.legoshop.repository.jdbc.PagedJdbcQuery;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

import com.legoshop.dto.SupplierDTO;
import com.legoshop.dto.SupplierDisplayDTO;
import com.legoshop.dto.SupplierForImportDTO;
import com.legoshop.dto.PagedResponse;

import java.sql.*;
import java.util.ArrayList;

public class SupplierRepository extends BaseRepository<SupplierDTO, Integer> {
    public static final SupplierRepository INSTANCE = new SupplierRepository();

    private SupplierRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "supplier", "id");
    }

    public static SupplierRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected SupplierDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        return new SupplierDTO(
                resultSet.getInt("id"),
                resultSet.getString("name"),
                resultSet.getString("phone"),
                resultSet.getString("address"),
                resultSet.getString("email"),
                resultSet.getInt("status_id"));
    }

    @Override
    protected boolean shouldUseGeneratedKeys() {
        return true;
    }

    @Override
    protected void setGeneratedKey(SupplierDTO obj, ResultSet generatedKeys) throws SQLException {
        if (generatedKeys.next()) {
            obj.setId(generatedKeys.getInt(1));
        }
    }

    @Override
    protected String getInsertQuery() {
        return "(name, phone, address, email, status_id) VALUES (?, ?, ?, ?, ?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, SupplierDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setString(2, obj.getPhone());
        statement.setString(3, obj.getAddress());
        statement.setString(4, obj.getEmail());
        statement.setInt(5, obj.getStatusId());
    }

    @Override
    protected String getUpdateQuery() {
        return "SET name = ?, phone = ?, address = ?, email = ?, status_id = ? WHERE id = ?";
    }

    @Override
    protected void setUpdateParameters(PreparedStatement statement, SupplierDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setString(2, obj.getPhone());
        statement.setString(3, obj.getAddress());
        statement.setString(4, obj.getEmail());
        statement.setInt(5, obj.getStatusId());
        statement.setInt(6, obj.getId());
    }

    public boolean updateStatus(int id, int newStatusId) {
        String query = SqlLoader.sql("supplier/update-status.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, newStatusId);
            statement.setInt(2, id);

            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error updating supplier status: " + e.getMessage());
            return false;
        }
    }

    public PagedResponse<SupplierDisplayDTO> filterSuppliersPagedForManageDisplay(
            String keyword, int statusId, int pageIndex, int pageSize) {
        return filterSuppliersPagedForManageDisplay(keyword, statusId, "", 0, 0, pageIndex, pageSize);
    }

    public PagedResponse<SupplierDisplayDTO> filterSuppliersPagedForManageDisplay(
            String keyword, int statusId, String addressKeyword, int importHistory, int emailFilter,
            int pageIndex, int pageSize) {
        String sql = SqlLoader.sql("supplier/filter-suppliers-paged-for-manage-display.sql");
        String term = keyword == null ? "" : keyword.trim().toLowerCase(java.util.Locale.ROOT);
        String cleanAddr = addressKeyword == null ? "" : addressKeyword.trim().toLowerCase(java.util.Locale.ROOT);
        var filters = new MapSqlParameterSource("statusId", statusId)
                .addValue("pattern", "%" + term + "%")
                .addValue("addressFilter", cleanAddr)
                .addValue("addressPattern", "%" + cleanAddr + "%")
                .addValue("importHistory", importHistory)
                .addValue("emailFilter", emailFilter);
        return PagedJdbcQuery.query(sql, filters, pageIndex, pageSize,
                (row, index) -> mapResultSetToDisplayObject(row));
    }

    private SupplierDisplayDTO mapResultSetToDisplayObject(ResultSet rs) throws SQLException {
        return new SupplierDisplayDTO(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getString("phone"),
                rs.getString("address"),
                rs.getString("email"),
                rs.getInt("status_id"),
                rs.getString("status_description"));
    }

    public boolean existsBySupplierData(String name, String phone, String address, String email, int currentId) {
        // Sử dụng SELECT 1 để tối ưu: Chỉ cần biết có tồn tại hay không, không cần lấy
        // dữ liệu
        StringBuilder sql = new StringBuilder((SqlLoader.sql("supplier/exists-by-supplier-data.sql") + " "));

        // Các trường NOT NULL dùng so sánh trực tiếp
        sql.append("name = ? AND phone = ? AND address = ? ");

        // Trường email có thể NULL nên cần xử lý logic so sánh NULL an toàn
        sql.append("AND (email = ? OR (CAST(? AS text) IS NULL AND email IS NULL)) ");

        // Loại trừ bản ghi hiện tại khi Update
        sql.append("AND id != ? LIMIT 1");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(sql.toString())) {

            int idx = 1;
            statement.setString(idx++, name);
            statement.setString(idx++, phone);
            statement.setString(idx++, address);

            // Xử lý tham số email (xuất hiện 2 lần trong logic check NULL)
            statement.setString(idx++, email);
            statement.setString(idx++, email);

            statement.setInt(idx++, currentId);

            try (ResultSet rs = statement.executeQuery()) {
                return rs.next(); // Trả về true nếu tìm thấy bản ghi trùng
            }
        } catch (SQLException e) {
            System.err.println("Error checking duplicate supplier: " + e.getMessage());
        }
        return false;
    }

    public ArrayList<SupplierForImportDTO> filterSuppliersByKeywordForImport(String keyword, int statusId) {
        ArrayList<SupplierForImportDTO> result = new ArrayList<>();

        String sql = SqlLoader.sql("supplier/filter-suppliers-by-keyword-for-import.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            String cleanKeyword = (keyword == null) ? "" : keyword.trim();
            String searchKey = "%" + cleanKeyword.toLowerCase() + "%";

            int idx = 1;

            // 1. Filter Status
            ps.setInt(idx++, statusId);
            ps.setInt(idx++, statusId);

            // 2. Search Keyword
            ps.setString(idx++, cleanKeyword);
            ps.setString(idx++, searchKey);
            ps.setString(idx++, searchKey);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new SupplierForImportDTO(
                            rs.getInt("id"),
                            rs.getString("name"),
                            rs.getString("phone"),
                            rs.getString("address")));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error filtering suppliers by keyword for import: " + e.getMessage());
        }

        return result;
    }
}
