package com.legoshop.repository;

import com.legoshop.repository.jdbc.SqlLoader;
import com.legoshop.repository.jdbc.JdbcBatch;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.PagedResponse;
import com.legoshop.dto.ProductDTO;
import com.legoshop.dto.ProductDisplayDTO;
import com.legoshop.dto.ProductDisplayForImportDTO;
import com.legoshop.dto.ProductDisplayForSellingDTO;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ProductRepository extends BaseRepository<ProductDTO, String> {
    public static final ProductRepository INSTANCE = new ProductRepository();

    private ProductRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "product", "id");
    }

    public static ProductRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected ProductDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        return new ProductDTO(
                resultSet.getString("id"),
                resultSet.getString("name"),
                resultSet.getInt("stock_quantity"),
                resultSet.getBigDecimal("selling_price"),
                resultSet.getBigDecimal("import_price"),
                resultSet.getInt("status_id"),
                resultSet.getString("description"),
                resultSet.getString("image_url"),
                resultSet.getInt("category_id"),
                resultSet.getTimestamp("created_at") != null ? resultSet.getTimestamp("created_at").toLocalDateTime()
                        : null,
                resultSet.getTimestamp("updated_at") != null ? resultSet.getTimestamp("updated_at").toLocalDateTime()
                        : null);
    }

    @Override
    protected String getInsertQuery() {
        // PostgreSQL assigns the identity and default timestamps.
        return "(name, stock_quantity, selling_price, import_price, status_id, description, image_url, category_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, ProductDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setInt(2, obj.getStockQuantity());
        statement.setBigDecimal(3, obj.getSellingPrice());
        statement.setBigDecimal(4, obj.getImportPrice());
        statement.setInt(5, obj.getStatusId());
        statement.setString(6, obj.getDescription());
        statement.setString(7, obj.getImageUrl());
        statement.setInt(8, obj.getCategoryId());
    }

    @Override
    protected boolean shouldUseGeneratedKeys() {
        return true;
    }

    @Override
    protected void setGeneratedKey(ProductDTO product, ResultSet keys) throws SQLException {
        if (keys.next()) {
            product.setId(keys.getString("id"));
        }
    }

    @Override
    protected void setIdParameter(PreparedStatement statement, String id, int index) throws SQLException {
        bindProductId(statement, index, id);
    }

    static void bindProductId(PreparedStatement statement, int index, String id) throws SQLException {
        try {
            statement.setInt(index, Integer.parseInt(id));
        } catch (NumberFormatException invalid) {
            throw new SQLException("Invalid numeric product ID", invalid);
        }
    }

    @Override
    protected String getUpdateQuery() {
        // Loại bỏ import_price để tránh làm sai lệch giá vốn khi chỉ sửa thông tin sản
        // phẩm
        return "SET name = ?, selling_price = ?, status_id = ?, description = ?, image_url = ?, category_id = ? WHERE id = ?";
    }

    @Override
    protected void setUpdateParameters(PreparedStatement statement, ProductDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setBigDecimal(2, obj.getSellingPrice());
        statement.setInt(3, obj.getStatusId());
        statement.setString(4, obj.getDescription());
        statement.setString(5, obj.getImageUrl());
        statement.setInt(6, obj.getCategoryId());
        bindProductId(statement, 7, obj.getId()); // Tham số cho điều kiện WHERE
    }

    public boolean updateProductQuantityAndSellingPrice(ArrayList<ProductDTO> list) {
        String query = SqlLoader.sql("product/update-product-quantity-and-selling-price.sql");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            for (ProductDTO obj : list) {
                statement.setInt(1, obj.getStockQuantity());
                statement.setBigDecimal(2, obj.getSellingPrice());
                statement.setBigDecimal(3, obj.getImportPrice());
                statement.setObject(4, obj.getUpdatedAt());
                bindProductId(statement, 5, obj.getId());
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
            System.err.println("Error updating stock quantity, selling price product: " + e.getMessage());
            return false;
        }
    }

    public boolean insertListProductExcel(ArrayList<ProductDTO> products) {
        String sql = SqlLoader.sql("product/insert-list-product-excel.sql");
        try (Connection connection = connectionFactory.newConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                int pending = 0;
                int batchSize = JdbcBatch.importSize();
                for (ProductDTO product : products) {
                    setInsertParameters(statement, product);
                    statement.setObject(9, product.getCreatedAt());
                    statement.setObject(10, product.getUpdatedAt());
                    statement.addBatch();
                    if (++pending == batchSize) {
                        JdbcBatch.execute(statement, pending);
                        pending = 0;
                    }
                }
                if (pending > 0) {
                    JdbcBatch.execute(statement, pending);
                }
                connection.commit();
                return true;
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        } catch (SQLException error) {
            System.err.println("Product import batch failed: " + error.getMessage());
            return false;
        }
    }

    public boolean updateStatus(String id, int newStatusId) {
        String query = SqlLoader.sql("product/update-status.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, newStatusId);
            bindProductId(statement, 2, id);

            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error updating product status: " + e.getMessage());
            return false;
        }
    }

    /**
     * [STATELESS] Check if product name already exists (case-insensitive)
     * No local cache needed
     * 
     * @param exceptId product ID to exclude (for update validation)
     * @param name     product name to check
     * @return true if name exists in DB, false otherwise
     */
    public boolean isProductNameExists(String exceptId, String name) {
        if (name == null || name.isEmpty()) {
            return false;
        }

        String query = SqlLoader.sql("product/is-product-name-exists.sql");
        if (exceptId != null && !exceptId.isEmpty()) {
            query += " AND id != ?";
        }

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setString(1, name);
            if (exceptId != null && !exceptId.isEmpty()) {
                bindProductId(statement, 2, exceptId);
            }

            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("count") > 0;
                }
            }
        } catch (SQLException e) {
            System.err.println("Error checking product name exists: " + e.getMessage());
        }
        return false;
    }

    /**
     * [STATELESS] Check if category is used in any product
     * No local cache needed
     * 
     * @param categoryId category ID to check
     * @return true if category is used, false otherwise
     */
    public boolean isCategoryInUse(int categoryId) {
        String query = SqlLoader.sql("product/is-category-in-use.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, categoryId);

            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            System.err.println("Error checking category in use: " + e.getMessage());
        }
        return false;
    }

    public PagedResponse<ProductDTO> filterProductsPaged(
            String keyword, int categoryId, int statusId,
            BigDecimal startPrice, BigDecimal endPrice,
            boolean inStockOnly, int pageIndex, int pageSize) {

        List<ProductDTO> items = new ArrayList<>();
        int totalItems = 0;
        int offset = pageIndex * pageSize;

        // Sử dụng SQL động để lọc đa điều kiện
        // ? = -1 hoặc ? = '' là mẹo để bỏ qua filter nếu người dùng chọn "Tất cả"
        String sql = SqlLoader.sql("product/filter-products-paged.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            String searchKey = "%" + (keyword == null ? "" : keyword.trim()) + "%";
            ps.setString(1, keyword == null ? "" : keyword.trim());
            ps.setString(2, searchKey);
            ps.setString(3, searchKey);

            ps.setInt(4, categoryId);
            ps.setInt(5, categoryId);

            ps.setInt(6, statusId);
            ps.setInt(7, statusId);

            ps.setBigDecimal(8, startPrice);
            ps.setBigDecimal(9, startPrice);

            ps.setBigDecimal(10, endPrice);
            ps.setBigDecimal(11, endPrice);

            ps.setInt(12, inStockOnly ? 1 : 0);

            ps.setInt(13, pageSize);
            ps.setInt(14, offset);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (totalItems == 0)
                        totalItems = rs.getInt("total_count");
                    items.add(mapResultSetToObject(rs)); // Tận dụng hàm map sẵn có của Hoàng
                }
            }
        } catch (SQLException e) {
            System.out.println("Lỗi lọc sản phẩm phân trang: " + e.getMessage());
        }
        return new PagedResponse<>(items, totalItems, pageIndex, pageSize);
    }

    /**
     * [OPTIMIZED] Filter products with category name & status description (JOIN)
     * Tránh gọi BUS lẻ lẻ từng dòng
     */
    public PagedResponse<ProductDisplayDTO> filterProductsPagedForManageDisplay(
            String keyword, int categoryId, int statusId,
            BigDecimal startPrice, BigDecimal endPrice,
            boolean inStockOnly, int pageIndex, int pageSize) {
        return filterProductsPagedForManageDisplay(keyword, categoryId, statusId, startPrice, endPrice,
                inStockOnly ? 1 : 0, pageIndex, pageSize);
    }

    public PagedResponse<ProductDisplayDTO> filterProductsPagedForManageDisplay(
            String keyword, int categoryId, int statusId,
            BigDecimal startPrice, BigDecimal endPrice,
            int stockFilter, int pageIndex, int pageSize) {
        return filterProductsPagedForManageDisplay(keyword, categoryId, statusId, startPrice, endPrice,
                stockFilter, null, null, "ID_ASC", pageIndex, pageSize);
    }

    public PagedResponse<ProductDisplayDTO> filterProductsPagedForManageDisplay(
            String keyword, int categoryId, int statusId,
            BigDecimal startPrice, BigDecimal endPrice,
            int stockFilter, Integer minStock, Integer maxStock, String sortBy,
            int pageIndex, int pageSize) {

        List<ProductDisplayDTO> items = new ArrayList<>();
        int totalItems = 0;
        int offset = pageIndex * pageSize;

        // JOIN với category và status tables để lấy name và description
        String orderClause = switch (sortBy == null ? "" : sortBy) {
            case "PRICE_ASC" -> "ORDER BY p.selling_price ASC, p.id ASC";
            case "PRICE_DESC" -> "ORDER BY p.selling_price DESC, p.id ASC";
            case "STOCK_ASC" -> "ORDER BY p.stock_quantity ASC, p.id ASC";
            case "STOCK_DESC" -> "ORDER BY p.stock_quantity DESC, p.id ASC";
            case "NAME_ASC" -> "ORDER BY LOWER(p.name) ASC, p.id ASC";
            default -> "ORDER BY p.id ASC";
        };
        String sql = SqlLoader.sql("product/filter-products-paged-for-manage-display.sql")
                .replace("ORDER BY p.id ASC", orderClause);

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            String searchKey = "%" + (keyword == null ? "" : keyword.trim().toLowerCase()) + "%";
            int idx = 1;
            ps.setString(idx++, keyword == null ? "" : keyword.trim());
            ps.setString(idx++, searchKey);
            ps.setString(idx++, searchKey);

            ps.setInt(idx++, categoryId);
            ps.setInt(idx++, categoryId);

            ps.setInt(idx++, statusId);
            ps.setInt(idx++, statusId);

            ps.setBigDecimal(idx++, startPrice);
            ps.setBigDecimal(idx++, startPrice);

            ps.setBigDecimal(idx++, endPrice);
            ps.setBigDecimal(idx++, endPrice);

            ps.setInt(idx++, stockFilter);
            ps.setInt(idx++, stockFilter);
            ps.setInt(idx++, stockFilter);
            ps.setInt(idx++, stockFilter);

            if (minStock != null) {
                ps.setInt(idx++, minStock);
                ps.setInt(idx++, minStock);
            } else {
                ps.setNull(idx++, Types.INTEGER);
                ps.setNull(idx++, Types.INTEGER);
            }

            if (maxStock != null) {
                ps.setInt(idx++, maxStock);
                ps.setInt(idx++, maxStock);
            } else {
                ps.setNull(idx++, Types.INTEGER);
                ps.setNull(idx++, Types.INTEGER);
            }

            ps.setInt(idx++, pageSize);
            ps.setInt(idx++, offset);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (totalItems == 0)
                        totalItems = rs.getInt("total_count");
                    items.add(mapResultSetToProductDisplay(rs));
                }
            }
        } catch (SQLException e) {
            System.out.println("Lỗi lọc sản phẩm chi tiết phân trang: " + e.getMessage());
        }
        return new PagedResponse<>(items, totalItems, pageIndex, pageSize);
    }

    /**
     * Map ResultSet sang ProductDisplayDTO (với category name và status
     * description)
     */
    private ProductDisplayDTO mapResultSetToProductDisplay(ResultSet rs) throws SQLException {
        return new ProductDisplayDTO(
                rs.getString("id"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getString("image_url"),
                rs.getInt("category_id"),
                rs.getString("category_name"), // JOIN từ category table
                rs.getInt("stock_quantity"),
                rs.getBigDecimal("selling_price"),
                rs.getInt("status_id"),
                rs.getString("status_description"), // JOIN từ status table
                rs.getTimestamp("created_at") != null ? rs.getTimestamp("created_at").toLocalDateTime() : null,
                rs.getTimestamp("updated_at") != null ? rs.getTimestamp("updated_at").toLocalDateTime() : null);
    }

    /**
     * Lấy tất cả sản phẩm với thông tin category và status (không phân trang)
     * Dùng cho export Excel, list toàn bộ sản phẩm
     * 
     * @return List of ProductDisplayDTO với category_name và status_description
     *         JOIN từ DB
     */
    public void streamForDisplay(java.util.function.Consumer<ProductDisplayDTO> sink) throws SQLException {
        JdbcBatch.read(connectionFactory, SqlLoader.sql("product/get-all-for-display.sql"),
                this::mapResultSetToProductDisplay, sink);
    }

    public List<ProductDisplayDTO> getAllForDisplay() {
        List<ProductDisplayDTO> items = new ArrayList<>();

        String sql = SqlLoader.sql("product/get-all-for-display.sql");

        try (Connection conn = connectionFactory.newConnection();
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                items.add(mapResultSetToProductDisplay(rs));
            }
        } catch (SQLException e) {
            System.out.println("Lỗi lấy toàn bộ sản phẩm cho display: " + e.getMessage());
        }
        return items;
    }

    /**
     * Filter sản phẩm cho giao diện nhập hàng
     * Chỉ hiển thị sản phẩm có tồn kho > 0
     * Hỗ trợ tìm kiếm theo tên sản phẩm + lọc theo thể loại
     * 
     * @param keyword    Tìm kiếm theo tên sản phẩm
     * @param categoryId Lọc theo thể loại (-1 = tất cả)
     * @param pageIndex  Trang hiện tại (0-based)
     * @param pageSize   Số item/trang
     * @return PagedResponse chứa danh sách ProductDisplayForImportDTO
     */
    public PagedResponse<ProductDisplayForImportDTO> filterProductsPagedForImport(
            String keyword, int categoryId, String priceOrder, int inactiveStatusId, int pageIndex, int pageSize) {
        return filterProductsPagedForImport(keyword, categoryId, priceOrder, null, null, 0,
                inactiveStatusId, pageIndex, pageSize);
    }

    public PagedResponse<ProductDisplayForImportDTO> filterProductsPagedForImport(
            String keyword, int categoryId, String priceOrder,
            BigDecimal minPrice, BigDecimal maxPrice, int stockFilter,
            int inactiveStatusId, int pageIndex, int pageSize) {

        List<ProductDisplayForImportDTO> items = new ArrayList<>();
        int totalItems = 0;
        int offset = pageIndex * pageSize;

        // Build ORDER BY clause
        String orderByClause;
        if ("ASC".equalsIgnoreCase(priceOrder)) {
            orderByClause = "ORDER BY p.import_price ASC, p.id ASC";
        } else if ("DESC".equalsIgnoreCase(priceOrder)) {
            orderByClause = "ORDER BY p.import_price DESC, p.id ASC";
        } else if ("STOCK_ASC".equalsIgnoreCase(priceOrder)) {
            orderByClause = "ORDER BY p.stock_quantity ASC, p.id ASC";
        } else if ("NAME_ASC".equalsIgnoreCase(priceOrder)) {
            orderByClause = "ORDER BY LOWER(p.name) ASC, p.id ASC";
        } else {
            orderByClause = "ORDER BY p.id ASC";
        }

        // Sửa SQL: Thêm điều kiện (LOWER(p.name) LIKE ? OR LOWER(p.id) LIKE ?)
        String sql = (SqlLoader.sql("product/filter-products-paged-for-import.sql") + " ") +
                orderByClause + " " +
                "LIMIT ? OFFSET ?";

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            String searchKey = "%" + (keyword == null ? "" : keyword.trim().toLowerCase()) + "%";
            String keywordParam = (keyword == null ? "" : keyword.trim());

            int idx = 1;
            ps.setInt(idx++, inactiveStatusId);
            ps.setString(idx++, keywordParam);
            ps.setString(idx++, searchKey); // searchKey cho p.name
            ps.setString(idx++, searchKey); // searchKey cho p.id
            ps.setInt(idx++, categoryId);
            ps.setInt(idx++, categoryId);

            if (minPrice != null) {
                ps.setBigDecimal(idx++, minPrice);
                ps.setBigDecimal(idx++, minPrice);
            } else {
                ps.setNull(idx++, Types.DECIMAL);
                ps.setNull(idx++, Types.DECIMAL);
            }

            if (maxPrice != null) {
                ps.setBigDecimal(idx++, maxPrice);
                ps.setBigDecimal(idx++, maxPrice);
            } else {
                ps.setNull(idx++, Types.DECIMAL);
                ps.setNull(idx++, Types.DECIMAL);
            }

            ps.setInt(idx++, stockFilter);
            ps.setInt(idx++, stockFilter);
            ps.setInt(idx++, stockFilter);
            ps.setInt(idx++, stockFilter);

            ps.setInt(idx++, pageSize);
            ps.setInt(idx++, offset);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (totalItems == 0)
                        totalItems = rs.getInt("total_count");

                    ProductDisplayForImportDTO dto = new ProductDisplayForImportDTO();
                    dto.setId(rs.getString("id"));
                    dto.setName(rs.getString("name"));
                    dto.setImageUrl(rs.getString("image_url"));
                    dto.setImportPrice(rs.getBigDecimal("import_price"));
                    dto.setStockQuantity(rs.getInt("stock_quantity"));
                    dto.setCategoryId(rs.getInt("category_id"));
                    dto.setCategoryName(rs.getString("category_name"));
                    dto.setStatusName(rs.getString("status_name"));
                    dto.setStatusDescription(rs.getString("status_description"));

                    items.add(dto);
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi tại ProductRepository (Import): " + e.getMessage());
        }
        return new PagedResponse<>(items, totalItems, pageIndex, pageSize);
    }

    /**
     * Get stock quantities for multiple products (1 query)
     * Lấy tồn kho của nhiều sản phẩm cùng lúc
     */
    public Map<String, Integer> getStocksByProductIds(Connection conn, List<String> productIds) {
        Map<String, Integer> stockMap = new HashMap<>();

        if (productIds == null || productIds.isEmpty()) {
            return stockMap;
        }

        // Build placeholders (?, ?, ...)
        StringBuilder placeholders = new StringBuilder();
        for (int i = 0; i < productIds.size(); i++) {
            if (i > 0)
                placeholders.append(", ");
            placeholders.append("?");
        }

        String sql = SqlLoader.sql("product/get-stocks-by-product-ids.sql") + placeholders + ")";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            // Set parameters
            for (int i = 0; i < productIds.size(); i++) {
                bindProductId(ps, i + 1, productIds.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    stockMap.put(rs.getString("id"), rs.getInt("stock_quantity"));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error getting stocks: " + e.getMessage());
        }

        return stockMap;
    }

    /**
     * Get both stock quantity and selling price for products (1 query)
     * Lấy cả tồn kho và giá bán hiện tại của sản phẩm (dùng cho thống kê lợi nhuận)
     */
    public Map<String, com.legoshop.dto.ProductStockPriceInfoDTO> getStockAndPriceByProductIds(Connection conn,
            List<String> productIds) {
        Map<String, com.legoshop.dto.ProductStockPriceInfoDTO> resultMap = new HashMap<>();

        if (productIds == null || productIds.isEmpty()) {
            return resultMap;
        }

        // Build placeholders (?, ?, ...)
        StringBuilder placeholders = new StringBuilder();
        for (int i = 0; i < productIds.size(); i++) {
            if (i > 0)
                placeholders.append(", ");
            placeholders.append("?");
        }

        String sql = SqlLoader.sql("product/get-stock-and-price-by-product-ids.sql") + placeholders
                + ")";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            // Set parameters
            for (int i = 0; i < productIds.size(); i++) {
                bindProductId(ps, i + 1, productIds.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String productId = rs.getString("id");
                    int stockQuantity = rs.getInt("stock_quantity");
                    java.math.BigDecimal importPrice = rs.getBigDecimal("import_price");
                    resultMap.put(productId,
                            new com.legoshop.dto.ProductStockPriceInfoDTO(productId, stockQuantity, importPrice));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error getting stock and price: " + e.getMessage());
        }

        return resultMap;
    }

    /**
     * Batch update stock quantities (1 query)
     * Cập nhật tồn kho nhiều sản phẩm cùng lúc
     */
    public boolean batchUpdateStock(Connection conn, List<com.legoshop.dto.UpdateStockInfoDTO> stockUpdateList) {
        if (stockUpdateList == null || stockUpdateList.isEmpty()) {
            return true;
        }

        String sql = SqlLoader.sql("product/batch-update-stock.sql");

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (com.legoshop.dto.UpdateStockInfoDTO info : stockUpdateList) {
                ps.setInt(1, info.getQuantity());
                bindProductId(ps, 2, info.getProductId());
                ps.addBatch();
            }

            int[] results = ps.executeBatch();
            for (int result : results) {
                if (result < 0) {
                    return false;
                }
            }
            return true;
        } catch (SQLException e) {
            System.err.println("Error batch updating stocks: " + e.getMessage());
            return false;
        }
    }

    /**
     * Batch update prices after import (1 query)
     * Cập nhật giá bán sau nhập hàng
     */
    public boolean batchUpdatePriceAfterImport(Connection conn, List<com.legoshop.dto.PriceUpdateInfoDTO> priceUpdateList) {
        if (priceUpdateList == null || priceUpdateList.isEmpty()) {
            return true;
        }

        String sql = SqlLoader.sql("product/batch-update-price-after-import.sql");

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (com.legoshop.dto.PriceUpdateInfoDTO info : priceUpdateList) {
                ps.setBigDecimal(1, info.getImportPrice());
                ps.setBigDecimal(2, info.getSellingPrice());
                bindProductId(ps, 3, info.getProductId());
                ps.addBatch();
            }

            int[] results = ps.executeBatch();
            for (int result : results) {
                if (result < 0) {
                    return false;
                }
            }
            return true;
        } catch (SQLException e) {
            System.err.println("Error batch updating prices: " + e.getMessage());
            return false;
        }
    }

    /**
     * Filter products for selling with pagination
     * Returns ACTIVE products for customer orders
     */
    public PagedResponse<ProductDisplayForSellingDTO> filterProductsPagedForSelling(
            String keyword, int categoryId, String priceOrder, int activeStatusId, int pageIndex, int pageSize) {
        return filterProductsPagedForSelling(keyword, categoryId, priceOrder, null, null, 0,
                activeStatusId, pageIndex, pageSize);
    }

    public PagedResponse<ProductDisplayForSellingDTO> filterProductsPagedForSelling(
            String keyword, int categoryId, String priceOrder,
            BigDecimal minPrice, BigDecimal maxPrice, int stockLevel,
            int activeStatusId, int pageIndex, int pageSize) {

        List<ProductDisplayForSellingDTO> items = new ArrayList<>();
        int totalItems = 0;
        int offset = pageIndex * pageSize;

        String orderByClause;
        if ("ASC".equalsIgnoreCase(priceOrder)) {
            orderByClause = "ORDER BY p.selling_price ASC, p.id ASC";
        } else if ("DESC".equalsIgnoreCase(priceOrder)) {
            orderByClause = "ORDER BY p.selling_price DESC, p.id ASC";
        } else if ("STOCK_DESC".equalsIgnoreCase(priceOrder)) {
            orderByClause = "ORDER BY p.stock_quantity DESC, p.id ASC";
        } else if ("NAME_ASC".equalsIgnoreCase(priceOrder)) {
            orderByClause = "ORDER BY LOWER(p.name) ASC, p.id ASC";
        } else {
            orderByClause = "ORDER BY p.id ASC";
        }

        // Sửa chỗ này: Thêm p.id LIKE ? vào điều kiện tìm kiếm
        String sql = (SqlLoader.sql("product/filter-products-paged-for-selling.sql") + " ") +
                orderByClause + " " +
                "LIMIT ? OFFSET ?";

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            String searchKey = "%" + (keyword == null ? "" : keyword.trim().toLowerCase()) + "%";
            String keywordParam = (keyword == null ? "" : keyword.trim());

            int idx = 1;
            ps.setInt(idx++, activeStatusId);
            ps.setString(idx++, keywordParam);
            ps.setString(idx++, searchKey); // Cho p.name
            ps.setString(idx++, searchKey); // Cho p.id
            ps.setInt(idx++, categoryId);
            ps.setInt(idx++, categoryId);

            if (minPrice != null) {
                ps.setBigDecimal(idx++, minPrice);
                ps.setBigDecimal(idx++, minPrice);
            } else {
                ps.setNull(idx++, Types.DECIMAL);
                ps.setNull(idx++, Types.DECIMAL);
            }

            if (maxPrice != null) {
                ps.setBigDecimal(idx++, maxPrice);
                ps.setBigDecimal(idx++, maxPrice);
            } else {
                ps.setNull(idx++, Types.DECIMAL);
                ps.setNull(idx++, Types.DECIMAL);
            }

            ps.setInt(idx++, stockLevel);
            ps.setInt(idx++, stockLevel);
            ps.setInt(idx++, stockLevel);

            ps.setInt(idx++, pageSize);
            ps.setInt(idx++, offset);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (totalItems == 0)
                        totalItems = rs.getInt("total_count");

                    ProductDisplayForSellingDTO dto = new ProductDisplayForSellingDTO();
                    // ... (phần mapping DTO giữ nguyên như code của bạn)
                    dto.setId(rs.getString("id"));
                    dto.setName(rs.getString("name"));
                    dto.setImageUrl(rs.getString("image_url"));
                    dto.setSellPrice(rs.getBigDecimal("selling_price"));
                    dto.setStockQuantity(rs.getInt("stock_quantity"));
                    dto.setCategoryId(rs.getInt("category_id"));
                    dto.setCategoryName(rs.getString("category_name"));
                    dto.setStatusName(rs.getString("status_name"));
                    dto.setStatusDescription(rs.getString("status_description"));

                    items.add(dto);
                }
            }
        } catch (SQLException e) {
            System.err.println("Error at ProductRepository: " + e.getMessage());
        }
        return new PagedResponse<>(items, totalItems, pageIndex, pageSize);
    }

    /**
     * Batch SET stock_quantity (replace the value) when pushing imports
     * Cập nhật số lượng tồn kho khi đẩy lô nhập
     * 
     * @param conn        Database connection
     * @param stockSetMap Map of productId -> quantity to set
     * @return true if successful, false otherwise
     */
    public boolean batchSetStockQuantity(Connection conn, Map<String, Integer> stockSetMap) {
        if (stockSetMap == null || stockSetMap.isEmpty()) {
            return true;
        }

        String sql = SqlLoader.sql("product/batch-set-stock-quantity.sql");

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Map.Entry<String, Integer> entry : stockSetMap.entrySet()) {
                ps.setInt(1, entry.getValue()); // SET stock_quantity = ?
                bindProductId(ps, 2, entry.getKey()); // WHERE id = ?
                ps.addBatch();
            }

            int[] results = ps.executeBatch();
            for (int result : results) {
                if (result < 0) {
                    return false;
                }
            }
            System.out.println("[ProductRepository] Successfully set stock_quantity for " + stockSetMap.size() + " products");
            return true;
        } catch (SQLException e) {
            System.err.println("Error batch setting stock quantity: " + e.getMessage());
            return false;
        }
    }

    /**
     * Get all products with specific status ID
     * Lấy tất cả sản phẩm có status_id cụ thể, trả về ProductDisplayForImportDTO
     * 
     * @param statusId Status ID (e.g., 4 = ACTIVE)
     * @return List of ProductDisplayForImportDTO, empty list if none found
     */
    public ArrayList<ProductDisplayForImportDTO> getAllValidImportProduct(int inActiveStatusId) {
        ArrayList<ProductDisplayForImportDTO> result = new ArrayList<>();
        String query = (SqlLoader.sql("product/get-all-valid-import-product.sql") + " ");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, inActiveStatusId);

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    ProductDisplayForImportDTO dto = new ProductDisplayForImportDTO();
                    dto.setId(rs.getString("id"));
                    dto.setName(rs.getString("name"));
                    dto.setImageUrl(rs.getString("image_url"));
                    dto.setImportPrice(rs.getBigDecimal("import_price"));
                    dto.setStockQuantity(rs.getInt("stock_quantity"));
                    dto.setCategoryId(rs.getInt("category_id"));
                    dto.setCategoryName(rs.getString("category_name"));
                    dto.setStatusName(rs.getString("status_name"));
                    dto.setStatusDescription(rs.getString("status_description"));

                    result.add(dto);
                }
            }
        } catch (SQLException e) {
            System.err.println("Error getting products by status ID: " + e.getMessage());
        }

        return result;
    }
}
