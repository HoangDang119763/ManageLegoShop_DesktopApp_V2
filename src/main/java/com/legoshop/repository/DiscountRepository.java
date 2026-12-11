package com.legoshop.repository;

import com.legoshop.repository.jdbc.SqlLoader;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.DetailDiscountDTO;
import com.legoshop.dto.DiscountDTO;
import com.legoshop.dto.PagedResponse;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

public class DiscountRepository extends BaseRepository<DiscountDTO, String> {
    private static final DiscountRepository INSTANCE = new DiscountRepository();

    private DiscountRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "discount", "code");
    }

    public static DiscountRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected DiscountDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        return new DiscountDTO(resultSet.getString("code"), resultSet.getString("name"), resultSet.getInt("type"),
                resultSet.getDate("startDate") != null ? resultSet.getDate("startDate").toLocalDate()
                        : null,
                resultSet.getDate("endDate") != null ? resultSet.getDate("endDate").toLocalDate()
                        : null);
    }

    @Override
    protected String getInsertQuery() {
        return "(code, name, type, startDate, endDate) VALUES (?, ?, ?, ?, ?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, DiscountDTO obj) throws SQLException {
        statement.setString(1, obj.getCode());
        statement.setString(2, obj.getName());
        statement.setInt(3, obj.getType());
        statement.setDate(4,
                obj.getStartDate() != null ? java.sql.Date.valueOf(obj.getStartDate()) : null);
        statement.setDate(5, obj.getEndDate() != null ? java.sql.Date.valueOf(obj.getEndDate()) : null);
    }

    @Override
    protected String getUpdateQuery() {
        return "SET name = ?, type = ?, startDate = ?, endDate = ? WHERE code = ?";
    }

    @Override
    protected void setUpdateParameters(PreparedStatement statement, DiscountDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setInt(2, obj.getType());
        statement.setDate(3,
                obj.getStartDate() != null ? java.sql.Date.valueOf(obj.getStartDate()) : null);
        statement.setDate(4, obj.getEndDate() != null ? java.sql.Date.valueOf(obj.getEndDate()) : null);
        statement.setString(5, obj.getCode());
    }

    /**
     * Get all discounts with pagination
     */
    public PagedResponse<DiscountDTO> getAllDiscountsPaged(int pageIndex, int pageSize) {
        List<DiscountDTO> items = new ArrayList<>();
        int totalItems = 0;
        int offset = pageIndex * pageSize;

        String sql = SqlLoader.sql("discount/get-all-discounts-paged.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, pageSize);
            ps.setInt(2, offset);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (totalItems == 0)
                        totalItems = rs.getInt("total_count");
                    items.add(mapResultSetToObject(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi lấy danh sách khuyến mãi phân trang: " + e.getMessage());
        }
        return new PagedResponse<>(items, totalItems, pageIndex, pageSize);
    }

    /**
     * Filter discounts by code with pagination
     */
    public PagedResponse<DiscountDTO> filterDiscountsPagedForManage(String searchCode, int pageIndex, int pageSize) {
        return filterDiscountsPagedForManage(searchCode, -1, 0, null, null, pageIndex, pageSize);
    }

    public PagedResponse<DiscountDTO> filterDiscountsPagedForManage(
            String searchCode, int typeFilter, int activeStatus,
            java.time.LocalDate fromDate, java.time.LocalDate toDate,
            int pageIndex, int pageSize) {
        List<DiscountDTO> items = new ArrayList<>();
        int totalItems = 0;
        int offset = pageIndex * pageSize;

        String sql = SqlLoader.sql("discount/filter-discounts-paged-for-manage.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            String cleanSearch = searchCode == null ? "" : searchCode.trim();
            String searchKey = "%" + cleanSearch.toLowerCase() + "%";
            int idx = 1;
            ps.setString(idx++, cleanSearch);
            ps.setString(idx++, searchKey);
            ps.setString(idx++, searchKey);

            ps.setInt(idx++, typeFilter);
            ps.setInt(idx++, typeFilter);

            ps.setInt(idx++, activeStatus);
            ps.setInt(idx++, activeStatus);
            ps.setInt(idx++, activeStatus);
            ps.setInt(idx++, activeStatus);

            if (fromDate != null) {
                Date d = Date.valueOf(fromDate);
                ps.setDate(idx++, d);
                ps.setDate(idx++, d);
            } else {
                ps.setNull(idx++, Types.DATE);
                ps.setNull(idx++, Types.DATE);
            }

            if (toDate != null) {
                Date d = Date.valueOf(toDate);
                ps.setDate(idx++, d);
                ps.setDate(idx++, d);
            } else {
                ps.setNull(idx++, Types.DATE);
                ps.setNull(idx++, Types.DATE);
            }

            ps.setInt(idx++, pageSize);
            ps.setInt(idx++, offset);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (totalItems == 0)
                        totalItems = rs.getInt("total_count");
                    items.add(mapResultSetToObject(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi lọc khuyến mãi phân trang: " + e.getMessage());
        }
        return new PagedResponse<>(items, totalItems, pageIndex, pageSize);
    }

    public boolean existsByCode(String code, String excludeCode) {
        String query = SqlLoader.sql("discount/exists-by-code.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setString(1, code != null ? code.trim() : "");
            statement.setString(2, excludeCode != null ? excludeCode.trim() : "");

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException e) {
            System.err.println("Error checking discount code existence: " + e.getMessage());
        }
        return false;
    }

    public boolean insert(Connection conn, DiscountDTO obj) throws SQLException {
        String query = (SqlLoader.sql("discount/insert.sql") + " ") + getInsertQuery();
        try (PreparedStatement statement = conn.prepareStatement(query)) {
            setInsertParameters(statement, obj);
            return statement.executeUpdate() > 0;
        }
    }

    public boolean update(Connection conn, DiscountDTO obj) throws SQLException {
        String query = (SqlLoader.sql("discount/update.sql") + " ") + getUpdateQuery();
        // Lưu ý: Không dùng try-with-resources cho Connection ở đây
        try (PreparedStatement statement = conn.prepareStatement(query)) {
            setUpdateParameters(statement, obj);
            return statement.executeUpdate() >= 0;
        }
    }

    public boolean delete(Connection conn, String code) throws SQLException {
        String query = SqlLoader.sql("discount/delete.sql");
        try (PreparedStatement statement = conn.prepareStatement(query)) {
            statement.setString(1, code);
            return statement.executeUpdate() > 0;
        }
    }

    public ArrayList<com.legoshop.dto.DiscountForInvoiceDTO> filterDiscountsByKeywordForInvoice(String keyword) {
        // Dùng LinkedHashMap để gom nhóm theo code và giữ đúng thứ tự từ SQL
        LinkedHashMap<String, com.legoshop.dto.DiscountForInvoiceDTO> map = new LinkedHashMap<>();

        // Sử dụng đúng tên cột: total_price_invoice và discount_amount
        String sql = SqlLoader.sql("discount/filter-discounts-by-keyword-for-invoice.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            String searchKey = "%" + (keyword == null ? "" : keyword.trim()) + "%";
            ps.setString(1, keyword == null ? "" : keyword.trim());
            ps.setString(2, searchKey);
            ps.setString(3, searchKey);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String code = rs.getString("code");

                    // Kiểm tra xem mã này đã được add vào map chưa
                    com.legoshop.dto.DiscountForInvoiceDTO dto = map.get(code);
                    if (dto == null) {
                        dto = new com.legoshop.dto.DiscountForInvoiceDTO();
                        dto.setCode(code);
                        dto.setName(rs.getString("name"));
                        dto.setType(rs.getInt("type"));
                        dto.setDetailDiscountList(new ArrayList<>());
                        map.put(code, dto);
                    }

                    // Kiểm tra nếu có chi tiết khuyến mãi thì add vào list
                    BigDecimal conditionPrice = rs.getBigDecimal("total_price_invoice");
                    if (conditionPrice != null) {
                        DetailDiscountDTO detail = new DetailDiscountDTO();
                        detail.setDiscountCode(code);
                        detail.setTotalPriceInvoice(conditionPrice); // Đúng tên cột bạn đặt
                        detail.setDiscountAmount(rs.getBigDecimal("discount_amount")); // Đúng tên cột bạn đặt
                        dto.getDetailDiscountList().add(detail);
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi filterDiscountsByKeywordForInvoice: " + e.getMessage());
            return null;
        }
        return new ArrayList<>(map.values());
    }
}
