package com.legoshop.repository;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.StatisticDTO;
import com.legoshop.dto.StatisticDTO.CategoryRevenue;
import com.legoshop.dto.StatisticDTO.RevenuePoint;
import com.legoshop.enums.ViewBy;
import com.legoshop.repository.jdbc.ConnectionFactory;
import com.legoshop.repository.jdbc.SqlLoader;
import java.util.Map;
import org.springframework.dao.DataAccessException;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class StatisticRepository {
    private static final String QUARTERLY_EMPLOYEE_REVENUE =
            new SqlLoader().load("statistics/quarterly-employee-revenue.sql");
    public static final StatisticRepository INSTANCE = new StatisticRepository();

    private final ConnectionFactory connectionFactory;

    private StatisticRepository() {
        this.connectionFactory = LegacyConnectionBridge.getInstance().getConnectionFactory();
    }

    public static StatisticRepository getInstance() {
        return INSTANCE;
    }

    public List<StatisticDTO.QuarterlyEmployeeRevenue> getQuarterlyEmployeeRevenue(int year) {
        try {
            return LegacyConnectionBridge.getInstance().namedJdbc().query(
                    QUARTERLY_EMPLOYEE_REVENUE, Map.of("year", year),
                    (rs, row) -> new StatisticDTO.QuarterlyEmployeeRevenue(
                            rs.getInt("employee_id"), rs.getBigDecimal("quarter1"),
                            rs.getBigDecimal("quarter2"), rs.getBigDecimal("quarter3"),
                            rs.getBigDecimal("quarter4")));
        } catch (DataAccessException e) {
            System.err.println("Error retrieving quarterly employee revenue statistics: " + e.getMessage());
            return List.of();
        }
    }

    public List<StatisticDTO.ProductRevenue> getProductRevenue(LocalDate start, LocalDate end) {
        final String query = SqlLoader.sql("statistics/get-product-revenue.sql");

        List<StatisticDTO.ProductRevenue> list = new ArrayList<>();
        try (Connection connection = connectionFactory.newConnection();
             PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setDate(1, java.sql.Date.valueOf(start));
            statement.setDate(2, java.sql.Date.valueOf(end));

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    list.add(new StatisticDTO.ProductRevenue(
                            resultSet.getString("id"),
                            resultSet.getString("product_name"),
                            resultSet.getString("category_name"),
                            resultSet.getInt("total_quantity")));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving product revenue statistics: " + e.getMessage());
        }
        return list;
    }

    /**
     * Doanh thu theo thời gian (Module 4)
     */
    public List<RevenuePoint> getRevenueTimeline(LocalDate from, LocalDate to, ViewBy viewBy, int completedStatusId) {
        String periodExpression;
        String orderByExpression;

        switch (viewBy) {
            case MONTH:
                periodExpression = "TO_CHAR(i.created_at, 'YYYY-MM')";
                orderByExpression = "TO_CHAR(i.created_at, 'YYYY-MM')";
                break;
            case QUARTER:
                periodExpression = "CONCAT(EXTRACT(YEAR FROM i.created_at), '-Q', EXTRACT(QUARTER FROM i.created_at))";
                orderByExpression = "CONCAT(EXTRACT(YEAR FROM i.created_at), '-Q', EXTRACT(QUARTER FROM i.created_at))";
                break;
            case YEAR:
                periodExpression = "TO_CHAR(i.created_at, 'YYYY')";
                orderByExpression = "TO_CHAR(i.created_at, 'YYYY')";
                break;
            case DAY:
            default:
                periodExpression = "DATE(i.created_at)";
                orderByExpression = "DATE(i.created_at)";
                break;
        }

        final String query = SqlLoader.sql("statistics/get-revenue-timeline.sql").formatted(periodExpression, orderByExpression, orderByExpression);

        List<RevenuePoint> list = new ArrayList<>();

        try (Connection connection = connectionFactory.newConnection();
             PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setDate(1, Date.valueOf(from));
            statement.setDate(2, Date.valueOf(to));
            statement.setInt(3, completedStatusId);

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    list.add(new RevenuePoint(
                            rs.getString("period_label"),
                            rs.getBigDecimal("revenue"),
                            rs.getInt("invoice_count")));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving revenue timeline statistics: " + e.getMessage());
        }
        return list;
    }

    // ===== CHI PHÍ NHẬP HÀNG =====

    public List<StatisticDTO.ImportCostPoint> getImportCostTimeline(LocalDate from, LocalDate to, ViewBy viewBy) {
        String periodExpr;
        switch (viewBy) {
            case MONTH -> periodExpr = "TO_CHAR(i.created_at, 'YYYY-MM')";
            case QUARTER -> periodExpr = "CONCAT(EXTRACT(YEAR FROM i.created_at), '-Q', EXTRACT(QUARTER FROM i.created_at))";
            case YEAR  -> periodExpr = "TO_CHAR(i.created_at, 'YYYY')";
            default    -> periodExpr = "DATE(i.created_at)";
        }
        String query = SqlLoader.sql("statistics/get-import-cost-timeline.sql").formatted(periodExpr, periodExpr, periodExpr);

        List<StatisticDTO.ImportCostPoint> list = new ArrayList<>();
        try (Connection conn = connectionFactory.newConnection();
             PreparedStatement ps = conn.prepareStatement(query)) {
            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new StatisticDTO.ImportCostPoint(
                            rs.getString("period_label"),
                            rs.getBigDecimal("cost"),
                            rs.getInt("import_count")));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving import cost timeline: " + e.getMessage());
        }
        return list;
    }

    public List<StatisticDTO.SupplierCostItem> getImportCostBySupplier(LocalDate from, LocalDate to) {
        String query = SqlLoader.sql("statistics/get-import-cost-by-supplier.sql");
        List<StatisticDTO.SupplierCostItem> list = new ArrayList<>();
        try (Connection conn = connectionFactory.newConnection();
             PreparedStatement ps = conn.prepareStatement(query)) {
            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new StatisticDTO.SupplierCostItem(
                            rs.getString("supplier_name"),
                            rs.getBigDecimal("cost")));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving import cost by supplier: " + e.getMessage());
        }
        return list;
    }


    /**
     * Doanh thu theo danh mục sản phẩm (Module 4)
     */
    public List<CategoryRevenue> getCategoryRevenue(LocalDate from, LocalDate to, int completedStatusId) {
        final String query = SqlLoader.sql("statistics/get-category-revenue.sql");

        List<CategoryRevenue> list = new ArrayList<>();

        try (Connection connection = connectionFactory.newConnection();
             PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setDate(1, Date.valueOf(from));
            statement.setDate(2, Date.valueOf(to));
            statement.setInt(3, completedStatusId);

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    list.add(new CategoryRevenue(
                            rs.getString("category_name"),
                            rs.getBigDecimal("revenue")));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving category revenue statistics: " + e.getMessage());
        }
        return list;
    }
}

