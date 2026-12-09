package com.legoshop.repository;

import com.legoshop.repository.jdbc.SqlLoader;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.DetailInvoiceDTO;
import java.sql.*;
import java.util.ArrayList;

/*
+ Remain getAll
+ Remain getById
+ Override insert - Not Need GENERATED_KEYS
+ Override update - Update product_id, quantity, price, and total_price
+ Override delete - Allowed (hard delete)
+ Need Insert ArrayList
*/

public class DetailInvoiceRepository extends BaseRepository<DetailInvoiceDTO, Integer> {
    public static final DetailInvoiceRepository INSTANCE = new DetailInvoiceRepository();

    private DetailInvoiceRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "detail_invoice", "invoice_id");
    }

    public static DetailInvoiceRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected DetailInvoiceDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        return new DetailInvoiceDTO(
                resultSet.getInt("invoice_id"),
                resultSet.getString("product_id"),
                resultSet.getInt("quantity"),
                resultSet.getBigDecimal("price"),
                resultSet.getBigDecimal("cost_price"),
                resultSet.getBigDecimal("total_price"));
    }

    @Override
    protected String getInsertQuery() {
        return "(invoice_id, product_id, quantity, price, cost_price, total_price) VALUES (?, ?, ?, ?, ?, ?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, DetailInvoiceDTO obj) throws SQLException {
        statement.setInt(1, obj.getInvoiceId());
        ProductRepository.bindProductId(statement, 2, obj.getProductId());
        statement.setInt(3, obj.getQuantity());
        statement.setBigDecimal(4, obj.getPrice());
        statement.setBigDecimal(5, obj.getCostPrice());
        statement.setBigDecimal(6, obj.getTotalPrice());
    }

    @Override
    protected String getUpdateQuery() {
        throw new UnsupportedOperationException("Cannot update permission records.");
    }

    public boolean insertAllDetailInvoiceByInvoiceId(int invoiceId, ArrayList<DetailInvoiceDTO> list) {
        final String query = SqlLoader.sql("detail-invoice/insert-all-detail-invoice-by-invoice-id.sql");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            for (DetailInvoiceDTO detail : list) {
                statement.setInt(1, invoiceId);
                ProductRepository.bindProductId(statement, 2, detail.getProductId());
                statement.setInt(3, detail.getQuantity());
                statement.setBigDecimal(4, detail.getPrice());
                statement.setBigDecimal(5, detail.getCostPrice());
                statement.setBigDecimal(6, detail.getTotalPrice());
                statement.addBatch();
            }

            int[] results = statement.executeBatch();

            for (int result : results) {
                if (result < 0) {
                    return false;
                }
            }

            return true;

        } catch (SQLException e) {
            System.err.println("Error inserting detail invoice: " + e.getMessage());
            return false;
        }
    }

    public boolean deleteAllDetailInvoiceByInvoiceId(int invoiceId) {
        final String query = SqlLoader.sql("detail-invoice/delete-all-detail-invoice-by-invoice-id.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, invoiceId);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error deleting from " + table + ": " + e.getMessage());
            return false;
        }
    }

    public ArrayList<DetailInvoiceDTO> getAllDetailInvoiceByInvoiceId(int invoiceId) {
        final String query = SqlLoader.sql("detail-invoice/get-all-detail-invoice-by-invoice-id.sql");
        ArrayList<DetailInvoiceDTO> list = new ArrayList<>();

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, invoiceId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    list.add(mapResultSetToObject(resultSet));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving " + table + ": " + e.getMessage());
        }
        return list;
    }

    /**
     * Insert Detail Invoices using provided connection (for transaction)
     * Thêm chi tiết phiếu bán sử dụng connection được cung cấp (cho transaction)
     */
    public boolean insertAllDetailInvoiceByInvoiceId(Connection connection, int invoiceId,
            ArrayList<DetailInvoiceDTO> list) {
        // SQL: id hóa đơn, id sản phẩm, số lượng, giá bán, giá vốn (snapshot), thành
        // tiền
        final String query = SqlLoader.sql("detail-invoice/insert-all-detail-invoice-by-invoice-id.sql");

        try (PreparedStatement statement = connection.prepareStatement(query)) {
            for (DetailInvoiceDTO detail : list) {
                statement.setInt(1, invoiceId);
                ProductRepository.bindProductId(statement, 2, detail.getProductId());
                statement.setInt(3, detail.getQuantity());
                statement.setBigDecimal(4, detail.getPrice()); // Giá bán cho khách
                statement.setBigDecimal(5, detail.getCostPrice()); // Giá vốn tại thời điểm bán
                statement.setBigDecimal(6, detail.getTotalPrice()); // Thành tiền của sản phẩm đó

                statement.addBatch();
            }

            int[] results = statement.executeBatch();
            for (int result : results) {
                // SUCCESS_NO_INFO (-2) vẫn là thành công, chỉ return false nếu thực sự thất bại
                if (result == PreparedStatement.EXECUTE_FAILED) {
                    return false;
                }
            }
            return true;
        } catch (SQLException e) {
            System.err.println("Error inserting detail invoice Batch: " + e.getMessage());
            return false;
        }
    }

}
