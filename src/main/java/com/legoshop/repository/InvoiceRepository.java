package com.legoshop.repository;

import com.legoshop.repository.jdbc.SqlLoader;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.InvoiceDTO;
import com.legoshop.dto.InvoiceDisplayDTO;
import com.legoshop.dto.InvoicePDFDTO;
import com.legoshop.dto.DetailInvoicePDFDTO;
import com.legoshop.dto.PagedResponse;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class InvoiceRepository extends BaseRepository<InvoiceDTO, Integer> {
    public static final InvoiceRepository INSTANCE = new InvoiceRepository();

    private InvoiceRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "invoice", "id");
    }

    public static InvoiceRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected InvoiceDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        return new InvoiceDTO(
                resultSet.getInt("id"),
                resultSet.getTimestamp("created_at") != null
                        ? resultSet.getTimestamp("created_at").toLocalDateTime()
                        : null,
                resultSet.getInt("employee_id"),
                resultSet.getInt("customer_id"),
                resultSet.getString("discount_code"),
                resultSet.getBigDecimal("discount_amount") != null ? resultSet.getBigDecimal("discount_amount")
                        : BigDecimal.ZERO,
                resultSet.getBigDecimal("total_price"),
                resultSet.getInt("status_id"));
    }

    @Override
    protected boolean shouldUseGeneratedKeys() {
        return true; // ID là AUTO_INCREMENT
    }

    @Override
    protected void setGeneratedKey(InvoiceDTO obj, ResultSet generatedKeys) throws SQLException {
        if (generatedKeys.next()) {
            obj.setId(generatedKeys.getInt(1));
        }
    }

    @Override
    protected String getInsertQuery() {
        return "(created_at, employee_id, customer_id, discount_code, discount_amount, total_price, status_id) VALUES (?, ?, ?, ?, ?, ?, ?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, InvoiceDTO obj) throws SQLException {
        statement.setTimestamp(1, Timestamp.valueOf(obj.getCreatedAt()));
        statement.setInt(2, obj.getEmployeeId());
        statement.setInt(3, obj.getCustomerId());

        // Xử lý discount_code có thể null
        if (obj.getDiscountCode() != null) {
            statement.setString(4, obj.getDiscountCode());
        } else {
            statement.setNull(4, Types.VARCHAR);
        }

        // Luôn đặt giá trị cho discountAmount
        statement.setBigDecimal(5, obj.getDiscountAmount() != null ? obj.getDiscountAmount() : BigDecimal.ZERO);

        statement.setBigDecimal(6, obj.getTotalPrice());
        statement.setInt(7, obj.getStatusId());
    }

    @Override
    protected String getUpdateQuery() {
        throw new UnsupportedOperationException("Cannot update permission records.");
    }

    /**
     * [OPTIMIZED] Get all invoices with status description, employee name, and
     * customer name (JOINs)
     * Tránh gọi BUS lẻ lẻ từng dòng
     */
    public PagedResponse<InvoiceDisplayDTO> getAllInvoicesPagedForManage(int pageIndex, int pageSize) {
        List<InvoiceDisplayDTO> items = new ArrayList<>();
        int totalItems = 0;
        int offset = pageIndex * pageSize;

        // JOIN với status, employee, customer tables để lấy description, employeeName,
        // customerName
        String sql = SqlLoader.sql("invoice/get-all-invoices-paged-for-manage.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, pageSize);
            ps.setInt(2, offset);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (totalItems == 0)
                        totalItems = rs.getInt("total_count");
                    items.add(mapResultSetToInvoiceDisplay(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi lấy danh sách hóa đơn phân trang: " + e.getMessage());
        }
        return new PagedResponse<>(items, totalItems, pageIndex, pageSize);
    }

    /**
     * [OPTIMIZED] Filter invoices with pagination for manage display
     */
    public PagedResponse<InvoiceDisplayDTO> filterInvoicesPagedForManage(
            int searchId, int statusId, int pageIndex, int pageSize) {
        return filterInvoicesPagedForManage(searchId, statusId, -1, -1, pageIndex, pageSize);
    }

    public PagedResponse<InvoiceDisplayDTO> filterInvoicesPagedForManage(
            int searchId, int statusId, int employeeId, int customerId, int pageIndex, int pageSize) {
        return filterInvoicesPagedForManage(searchId, statusId, employeeId, customerId,
                null, null, null, null, 0, pageIndex, pageSize);
    }

    public PagedResponse<InvoiceDisplayDTO> filterInvoicesPagedForManage(
            int searchId, int statusId, int employeeId, int customerId,
            java.time.LocalDate fromDate, java.time.LocalDate toDate,
            BigDecimal minTotal, BigDecimal maxTotal, int discountFilter,
            int pageIndex, int pageSize) {
        List<InvoiceDisplayDTO> items = new ArrayList<>();
        int totalItems = 0;
        int offset = pageIndex * pageSize;

        // JOIN với status, employee, customer tables để lấy description, employeeName,
        // customerName
        String sql = SqlLoader.sql("invoice/filter-invoices-paged-for-manage.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            int idx = 1;
            ps.setInt(idx++, searchId);
            ps.setInt(idx++, searchId);
            ps.setInt(idx++, statusId);
            ps.setInt(idx++, statusId);
            ps.setInt(idx++, employeeId);
            ps.setInt(idx++, employeeId);
            ps.setInt(idx++, customerId);
            ps.setInt(idx++, customerId);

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

            ps.setInt(idx++, discountFilter);
            ps.setInt(idx++, discountFilter);
            ps.setInt(idx++, discountFilter);

            ps.setInt(idx++, pageSize);
            ps.setInt(idx++, offset);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (totalItems == 0)
                        totalItems = rs.getInt("total_count");
                    items.add(mapResultSetToInvoiceDisplay(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi lọc hóa đơn phân trang: " + e.getMessage());
        }
        return new PagedResponse<>(items, totalItems, pageIndex, pageSize);
    }

    /**
     * Map ResultSet to InvoiceDisplayDTO (với status description, employee name,
     * customer name)
     */
    private InvoiceDisplayDTO mapResultSetToInvoiceDisplay(ResultSet rs) throws SQLException {
        return new InvoiceDisplayDTO(
                rs.getInt("id"),
                rs.getTimestamp("created_at") != null
                        ? rs.getTimestamp("created_at").toLocalDateTime()
                        : null,
                rs.getInt("employee_id"),
                rs.getString("employee_name"),
                rs.getInt("customer_id"),
                rs.getString("customer_name"),
                rs.getString("discount_code"),
                rs.getBigDecimal("discount_amount") != null ? rs.getBigDecimal("discount_amount") : BigDecimal.ZERO,
                rs.getBigDecimal("total_price"),
                rs.getInt("status_id"),
                rs.getString("status_description"));
    }

    public boolean existsByCustomerId(int customerId) {
        // Sử dụng SELECT 1 và EXISTS để tối ưu tốc độ tối đa
        String sql = SqlLoader.sql("invoice/exists-by-customer-id.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next(); // Trả về true nếu có ít nhất 1 dòng
            }
        } catch (SQLException e) {
            System.err.println("Error checking invoice existence: " + e.getMessage());
            return false;
        }
    }

    public boolean existsByEmployeeId(int employeeId) {
        // Sử dụng SELECT 1 và EXISTS để tối ưu tốc độ tối đa
        String sql = SqlLoader.sql("invoice/exists-by-employee-id.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, employeeId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next(); // Trả về true nếu có ít nhất 1 dòng
            }
        } catch (SQLException e) {
            System.err.println("Error checking invoice existence: " + e.getMessage());
            return false;
        }
    }

    public boolean existsByDiscountCode(String discountCode) {
        if (discountCode == null || discountCode.trim().isEmpty())
            return false;

        // Kiểm tra xem mã KM này đã từng xuất hiện trong hóa đơn nào chưa
        String sql = SqlLoader.sql("invoice/exists-by-discount-code.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, discountCode.trim().toLowerCase());

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next(); // Trả về true nếu đã có hóa đơn sử dụng mã này
            }
        } catch (SQLException e) {
            System.err.println("Error checking invoice existence by discount code: " + e.getMessage());
            return false;
        }
    }

    public boolean insert(Connection connection, InvoiceDTO obj) {
        // SQL: Chèn các thông tin cơ bản của hóa đơn bán hàng
        // Giả định bảng invoice có các cột: customer_id, employee_id, total_price,
        // discount_code, discount_amount
        String sql = SqlLoader.sql("invoice/insert.sql");

        try (PreparedStatement statement = connection.prepareStatement(sql, new String[] { "id" })) {

            // 1. Set các tham số (Mapping từ DTO sang DB)
            statement.setInt(1, obj.getCustomerId());

            statement.setInt(2, obj.getEmployeeId());
            statement.setBigDecimal(3, obj.getTotalPrice());

            // Xử lý mã giảm giá (Nếu không có thì để null)
            if (obj.getDiscountCode() != null && !obj.getDiscountCode().isEmpty()) {
                statement.setString(4, obj.getDiscountCode());
            } else {
                statement.setNull(4, java.sql.Types.VARCHAR);
            }

            statement.setBigDecimal(5, obj.getDiscountAmount());
            statement.setInt(6, obj.getStatusId());

            // 2. Thực thi lệnh
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                return false;
            }

            // 3. Lấy ID tự tăng vừa được sinh ra (Dùng để chèn vào invoice_detail)
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    obj.setId(generatedKeys.getInt(1)); // Gán ngược ID vào object DTO
                } else {
                    throw new SQLException("Inserting invoice failed, no ID obtained.");
                }
            }

            return true;

        } catch (SQLException e) {
            System.err.println("Error inserting into invoice table: " + e.getMessage());
            return false;
        }
    }

    /**
     * Lấy invoice data để in PDF
     * Chỉ lấy được nếu invoice có trạng thái là Completed
     */
    public InvoicePDFDTO getInvoiceForPDF(int invoiceId) {
        String query = SqlLoader.sql("invoice/get-invoice-for-pdf.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement pstmt = conn.prepareStatement(query)) {

            pstmt.setInt(1, invoiceId);
            ResultSet rs = pstmt.executeQuery();

            if (rs.next()) {
                InvoicePDFDTO invoice = new InvoicePDFDTO();
                invoice.setId(rs.getInt("id"));

                Timestamp createdAt = rs.getTimestamp("created_at");
                invoice.setCreatedAt(createdAt != null ? createdAt.toLocalDateTime() : null);

                invoice.setEmployeeName(rs.getString("employee_name"));
                invoice.setCustomerName(rs.getString("customer_name"));

                invoice.setDiscountCode(rs.getString("discount_code"));
                invoice.setDiscountAmount(rs.getBigDecimal("discount_amount"));
                invoice.setTotalPrice(rs.getBigDecimal("total_price"));

                // Lấy details
                invoice.setDetails(getInvoiceDetailsForPDF(invoiceId));

                return invoice;
            }
        } catch (SQLException e) {
            System.err.println("Lỗi DAL get invoice for PDF: " + e.getMessage());
        }
        return null;
    }

    /**
     * Lấy chi tiết hóa đơn (sản phẩm) để in PDF
     */
    private ArrayList<DetailInvoicePDFDTO> getInvoiceDetailsForPDF(int invoiceId) {
        String query = SqlLoader.sql("invoice/get-invoice-details-for-pdf.sql");

        ArrayList<DetailInvoicePDFDTO> details = new ArrayList<>();

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement pstmt = conn.prepareStatement(query)) {

            pstmt.setInt(1, invoiceId);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                DetailInvoicePDFDTO detail = new DetailInvoicePDFDTO();
                detail.setProductId(rs.getString("product_id"));
                detail.setProductName(rs.getString("name"));
                detail.setQuantity(rs.getInt("quantity"));
                detail.setPrice(rs.getBigDecimal("price"));
                detail.setTotalPrice(rs.getBigDecimal("total_price"));

                details.add(detail);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi DAL get invoice details for PDF: " + e.getMessage());
        }
        return details;
    }
}
