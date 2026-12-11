package com.legoshop.repository;

import com.legoshop.repository.jdbc.SqlLoader;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.RoleDTO;
import java.sql.*;
import java.time.LocalDateTime;

public class RoleRepository extends BaseRepository<RoleDTO, Integer> {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(RoleRepository.class);
    private static final RoleRepository INSTANCE = new RoleRepository();

    private RoleRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "role", "id");
    }

    public static RoleRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected RoleDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        return new RoleDTO(
                resultSet.getInt("id"),
                resultSet.getString("name"),
                resultSet.getString("description"),
                resultSet.getTimestamp("created_at") != null ? resultSet.getTimestamp("created_at").toLocalDateTime()
                        : null,
                resultSet.getTimestamp("updated_at") != null ? resultSet.getTimestamp("updated_at").toLocalDateTime()
                        : null);
    }

    // --- CẤU HÌNH INSERT ---

    @Override
    protected String getInsertQuery() {
        // Bao gồm tất cả các trường để Java nắm quyền kiểm soát thời gian
        return "(name, description, created_at, updated_at) VALUES (?, ?, ?, ?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, RoleDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setString(2, obj.getDescription());

        // Chuyển đổi LocalDateTime sang Timestamp để SQL hiểu
        statement.setTimestamp(3, obj.getCreatedAt() != null ? Timestamp.valueOf(obj.getCreatedAt()) : null);
        statement.setTimestamp(4, obj.getUpdatedAt() != null ? Timestamp.valueOf(obj.getUpdatedAt()) : null);
    }

    // --- CẤU HÌNH UPDATE ---

    @Override
    protected String getUpdateQuery() {
        return "SET name = ?, description = ?, updated_at = ? WHERE id = ?";
    }

    @Override
    protected void setUpdateParameters(PreparedStatement statement, RoleDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setString(2, obj.getDescription());
        statement.setTimestamp(3, obj.getUpdatedAt() != null ? Timestamp.valueOf(obj.getUpdatedAt()) : null);
        statement.setInt(4, obj.getId());
    }

    // --- CÁC HÀM BỔ SUNG CHO STATELESS BUS ---

    /**
     * Kiểm tra trùng tên chức vụ (Thay thế hoàn toàn cho việc duyệt arrLocal)
     */
    public boolean existsByName(String name, int excludeId) {
        String query = SqlLoader.sql("role/exists-by-name.sql");
        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(query)) {
            ps.setString(1, name);
            ps.setInt(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next())
                    return rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            log.error("Operation failed", e);
        }
        return false;
    }

    /**
     * Cập nhật nhanh thông tin cơ bản
     * Đã thêm updated_at để Java quản lý thời gian đồng bộ
     */
    public boolean updateBasic(RoleDTO obj) {
        String query = SqlLoader.sql("role/update-basic.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setString(1, obj.getName());
            statement.setString(2, obj.getDescription());
            statement.setTimestamp(3, Timestamp.valueOf(LocalDateTime.now()));
            statement.setInt(4, obj.getId());

            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error updating basic role: " + e.getMessage());
            return false;
        }
    }

    @Override
    protected boolean shouldUseGeneratedKeys() {
        return true;
    }

    @Override
    protected void setGeneratedKey(RoleDTO obj, ResultSet generatedKeys) throws SQLException {
        if (generatedKeys.next()) {
            obj.setId(generatedKeys.getInt(1));
        }
    }
}
