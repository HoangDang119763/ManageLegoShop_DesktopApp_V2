package com.legoshop.repository;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.CategoryDTO;
import com.legoshop.dto.CategoryDisplayDTO;
import com.legoshop.dto.PagedResponse;
import java.sql.*;
import java.util.ArrayList;
import java.util.Map;
import org.springframework.dao.DataAccessException;

public class CategoryRepository extends BaseRepository<CategoryDTO, Integer> {
    public static final CategoryRepository INSTANCE = new CategoryRepository();

    private CategoryRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "category", "id");
    }

    public static CategoryRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected CategoryDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        return new CategoryDTO(
                resultSet.getInt("id"),
                resultSet.getString("name"),
                resultSet.getInt("status_id"),
                resultSet.getTimestamp("created_at") != null ? resultSet.getTimestamp("created_at").toLocalDateTime()
                        : null,
                resultSet.getTimestamp("updated_at") != null ? resultSet.getTimestamp("updated_at").toLocalDateTime()
                        : null);
    }

    @Override
    protected boolean shouldUseGeneratedKeys() {
        return true;
    }

    @Override
    protected void setGeneratedKey(CategoryDTO obj, ResultSet generatedKeys) throws SQLException {
        if (generatedKeys.next()) {
            obj.setId(generatedKeys.getInt(1));
        }
    }

    @Override
    protected String getInsertQuery() {
        // Thêm created_at và updated_at vào danh sách cột
        return "(name, status_id) VALUES (?, ?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, CategoryDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setInt(2, obj.getStatusId());
    }

    @Override
    protected String getUpdateQuery() {
        // Thêm updated_at vào câu lệnh SET
        return "SET name = ?, status_id = ? WHERE id = ?";
    }

    @Override
    protected void setUpdateParameters(PreparedStatement statement, CategoryDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setInt(2, obj.getStatusId());
        // Tham số cuối là ID để WHERE
        statement.setInt(3, obj.getId());
    }

    public boolean updateStatus(int id, int newStatusId) {
        String query = "UPDATE category SET status_id = ? WHERE id = ?";
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, newStatusId);
            statement.setInt(2, id);

            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error updating category status: " + e.getMessage());
            return false;
        }
    }

    public int getMaxId() {
        try {
            Integer value = LegacyConnectionBridge.getInstance().namedJdbc().queryForObject(
                    "SELECT MAX(id) FROM category", Map.of(), Integer.class);
            return value == null ? 0 : value;
        } catch (DataAccessException e) {
            System.err.println("Error getting max category ID: " + e.getMessage());
            return 0;
        }
    }

    /**
     * Kiểm tra xem tên category đã tồn tại hay chưa (loại trừ ID được chỉ định)
     * 
     * @param name      Tên category cần kiểm tra
     * @param excludeId ID để loại trừ (dùng -1 nếu không muốn loại trừ)
     * @return true nếu tên đã tồn tại, false nếu chưa
     */
    public boolean existsByName(String name, int excludeId) {
        try {
            Boolean found = LegacyConnectionBridge.getInstance().namedJdbc().queryForObject(
                    "SELECT EXISTS(SELECT 1 FROM category WHERE LOWER(name) = LOWER(:name) AND id != :excludeId)",
                    Map.of("name", name == null ? "" : name.trim(), "excludeId", excludeId), Boolean.class);
            return Boolean.TRUE.equals(found);
        } catch (DataAccessException e) {
            System.err.println("Error checking category name existence: " + e.getMessage());
            return false;
        }
    }

    public ArrayList<CategoryDTO> getFiltered(String keyword, int status, int page, int pageSize) {
        ArrayList<CategoryDTO> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM category WHERE 1=1");
        ArrayList<Object> params = new ArrayList<>();

        // 1. Lọc theo trạng thái
        if (status != -1) {
            sql.append(" AND status_id = ?");
            params.add(status);
        }

        // 2. Tìm kiếm thông minh (Mã hoặc Tên)
        if (keyword != null && !keyword.isEmpty()) {
            sql.append(" AND (CAST(id AS TEXT) LIKE ? OR LOWER(name) LIKE ?)");
            String dbKeyword = "%" + keyword + "%"; // Keyword đã được BUS xử lý lowercase
            params.add(dbKeyword);
            params.add(dbKeyword);
        }

        // 4. PHÂN TRANG (PAGINATION)
        if (page > 0 && pageSize > 0) {
            sql.append(" LIMIT ? OFFSET ?");
            int offset = (page - 1) * pageSize;
            params.add(pageSize);
            params.add(offset);
        }

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToObject(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    public boolean existsByIdAndStatus(int id, int activeStatusId) {
        try {
            Boolean found = LegacyConnectionBridge.getInstance().namedJdbc().queryForObject(
                    "SELECT EXISTS(SELECT 1 FROM category WHERE id = :id AND status_id = :statusId)",
                    Map.of("id", id, "statusId", activeStatusId), Boolean.class);
            return Boolean.TRUE.equals(found);
        } catch (DataAccessException e) {
            return false;
        }
    }

    /**
     * Lọc danh mục với JOIN để lấy statusDescription
     * Tránh gọi BUS lẻ nhiều lần cho mỗi dòng bảng
     */
    public PagedResponse<CategoryDisplayDTO> filterCategoriesPagedDisplay(
            String keyword, int statusId, int pageIndex, int pageSize) {
        ArrayList<CategoryDisplayDTO> list = new ArrayList<>();
        int totalCount = 0;

        StringBuilder sql = new StringBuilder(
                "SELECT c.id, c.name, c.status_id, s.description as status_description, " +
                        "c.created_at, c.updated_at, COUNT(*) OVER() as total_count " +
                        "FROM category c " +
                        "LEFT JOIN status s ON c.status_id = s.id " +
                        "WHERE 1=1");

        ArrayList<Object> params = new ArrayList<>();

        // 1. Lọc theo trạng thái
        if (statusId != -1) {
            sql.append(" AND c.status_id = ?");
            params.add(statusId);
        }

        // 2. Tìm kiếm (Mã hoặc Tên)
        if (keyword != null && !keyword.isEmpty()) {
            sql.append(" AND (CAST(c.id AS TEXT) LIKE ? OR LOWER(c.name) LIKE ?)");
            String dbKeyword = "%" + keyword + "%";
            params.add(dbKeyword);
            params.add(dbKeyword);
        }

        // 3. PHÂN TRANG
        sql.append(" LIMIT ? OFFSET ?");
        int offset = pageIndex * pageSize;
        params.add(pageSize);
        params.add(offset);

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (totalCount == 0) {
                        totalCount = rs.getInt("total_count");
                    }
                    list.add(mapResultSetToCategoryDisplay(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return new PagedResponse<>(list, pageIndex, pageSize, totalCount);
    }

    private CategoryDisplayDTO mapResultSetToCategoryDisplay(ResultSet rs) throws SQLException {
        return new CategoryDisplayDTO(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getInt("status_id"),
                rs.getString("status_description"),
                rs.getTimestamp("created_at") != null ? rs.getTimestamp("created_at").toLocalDateTime() : null,
                rs.getTimestamp("updated_at") != null ? rs.getTimestamp("updated_at").toLocalDateTime() : null);
    }
}
