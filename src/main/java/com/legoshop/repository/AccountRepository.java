package com.legoshop.repository;

import com.legoshop.repository.jdbc.SqlLoader;
import com.legoshop.repository.jdbc.JdbcBatch;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.AccountDTO;
import java.sql.*;
import java.util.List;

public class AccountRepository extends BaseRepository<AccountDTO, Integer> {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AccountRepository.class);
    private static final AccountRepository INSTANCE = new AccountRepository();

    private AccountRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "account", "id");
    }

    public static AccountRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected AccountDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        int statusId = resultSet.getInt("status_id");
        int roleId = resultSet.getInt("role_id");
        boolean requireRelogin = resultSet.getBoolean("require_relogin");

        AccountDTO account = new AccountDTO(
                resultSet.getInt("id"),
                resultSet.getString("username"),
                resultSet.getString("password"),
                resultSet.getTimestamp("created_at") != null ? resultSet.getTimestamp("created_at").toLocalDateTime()
                        : null,
                resultSet.getTimestamp("last_login") != null ? resultSet.getTimestamp("last_login").toLocalDateTime()
                        : null,
                statusId,
                roleId);
        account.setRequireRelogin(requireRelogin);
        return account;
    }

    @Override
    protected boolean shouldUseGeneratedKeys() {
        return true;
    }

    @Override
    protected void setGeneratedKey(AccountDTO obj, ResultSet generatedKeys) throws SQLException {
        if (generatedKeys.next()) {
            obj.setId(generatedKeys.getInt(1));
        }
    }

    @Override
    protected String getInsertQuery() {
        return "(username, password, created_at, last_login, status_id, role_id, require_relogin) VALUES (?, ?, ?, ?, ?, ?, ?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, AccountDTO obj) throws SQLException {
        statement.setString(1, obj.getUsername());
        statement.setString(2, obj.getPassword());
        statement.setObject(3, obj.getCreatedAt());
        statement.setObject(4, obj.getLastLogin());
        statement.setInt(5, obj.getStatusId());
        statement.setInt(6, obj.getRoleId());
        statement.setBoolean(7, obj.isRequireRelogin());
    }

    @Override
    protected String getUpdateQuery() {
        return "SET username = ?, password = ?, last_login = ?, status_id = ?, role_id = ?, require_relogin = ? WHERE id = ?";
    }

    public boolean updatePasswordAndForceRelogin(String username, String hashedNewPassword) {
        // Gộp chung vào 1 query để đảm bảo đồng bộ 100%
        String query = SqlLoader.sql("account/update-password-and-force-relogin.sql");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setString(1, hashedNewPassword);
            statement.setString(2, username);

            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Lỗi cập nhật mật khẩu và cờ relogin: " + e.getMessage());
            return false;
        }
    }

    // Cập nhật thời gian đăng nhập cuối cùng
    public void updateLastLogin(int accountId) {
        String query = SqlLoader.sql("account/update-last-login.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setTimestamp(1, new java.sql.Timestamp(System.currentTimeMillis()));
            statement.setInt(2, accountId);
            statement.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Error updating last login: " + e.getMessage());
        }
    }

    /**
     * Check require_relogin flag - used for security-sensitive operations
     * If true, user must re-authenticate (re-enter password) before proceeding
     * 
     * @param accountId Employee ID to check
     * @return true if user needs to re-login, false otherwise
     */
    public boolean isRequireRelogin(int accountId) {
        String query = SqlLoader.sql("account/is-require-relogin.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setInt(1, accountId);

            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return rs.getBoolean("require_relogin");
                }
            }
        } catch (SQLException e) {
            System.err.println("Error checking require_relogin: " + e.getMessage());
        }
        return false;
    }

    public AccountDTO getByUsername(String username) {
        String query = SqlLoader.sql("account/get-by-username.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setString(1, username);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    AccountDTO acc = new AccountDTO();
                    acc.setId(resultSet.getInt("id"));
                    acc.setUsername(resultSet.getString("username"));
                    acc.setPassword(resultSet.getString("password")); // Hash lưu trong DB
                    acc.setStatusId(resultSet.getInt("status_id"));
                    acc.setRoleId(resultSet.getInt("role_id"));
                    acc.setRequireRelogin(resultSet.getBoolean("require_relogin"));
                    return acc;
                }
            }
        } catch (SQLException e) {
            log.error("Operation failed", e);
        }
        return null;
    }

    /**
     * Set require_relogin flag - called by admin when sensitive data changed
     * 
     * @param accountId      Employee ID
     * @param requireRelogin true to force re-login on next action
     */
    public boolean setRequireRelogin(int accountId, boolean requireRelogin) {
        String query = SqlLoader.sql("account/set-require-relogin.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setBoolean(1, requireRelogin);
            statement.setInt(2, accountId);
            int affectedRows = statement.executeUpdate();
            return affectedRows > 0;
        } catch (SQLException e) {
            System.err.println("Error setting require_relogin: " + e.getMessage());
        }
        return false;
    }

    public boolean setRequireReloginByRoleId(int roleId, boolean value) {

        String query = SqlLoader.sql("account/set-require-relogin-by-role-id.sql");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setBoolean(1, value);
            statement.setInt(2, roleId);

            int affectedRows = statement.executeUpdate();

            return affectedRows > 0;

        } catch (SQLException e) {
            System.err.println("Error in Batch Update require_relogin: " + e.getMessage());
            return false;
        }
    }

    public boolean insertWithConn(Connection conn, AccountDTO obj) throws SQLException {
        String sql = SqlLoader.sql("account/insert-with-conn.sql");

        // Sử dụng Statement.RETURN_GENERATED_KEYS để lấy ID sau khi chèn
        try (PreparedStatement statement = conn.prepareStatement(sql, new String[] { "id" })) {
            // 1. Gán các tham số (Dùng lại hàm setInsertParameters đã có ở trên)
            statement.setString(1, obj.getUsername());
            statement.setString(2, obj.getPassword());
            statement.setInt(3, obj.getRoleId());
            statement.setInt(4, obj.getStatusId());
            // 2. Thực thi
            int affectedRows = statement.executeUpdate();
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                setGeneratedKey(obj, generatedKeys);
            }
            return affectedRows > 0;
        }
    }

    /**
     * Cập nhật trạng thái tài khoản
     * Update: status_id trong account table
     * ⚠️ Caller PHẢI kiểm tra quyền EMPLOYEE_ACCOUNT_UPDATE_STATUS trước khi gọi
     */
    public boolean updateAccountStatus(int accountId, int statusId) {
        String query = SqlLoader.sql("account/update-account-status.sql");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, statusId);
            statement.setInt(2, accountId);

            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error updating account status: " + e.getMessage());
            return false;
        }
    }

    public boolean updateAccountRoleAndStatus(int accountId, int roleId, int statusId) {
        String query = SqlLoader.sql("account/update-account-role-and-status.sql");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, roleId);
            statement.setInt(2, statusId);
            statement.setInt(3, accountId);

            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error updating account role and status: " + e.getMessage());
            return false;
        }
    }

    public boolean updateAccountSecurity(Connection conn, int accountId, boolean relogin, Integer statusId)
            throws SQLException {
        // Tự động xây dựng câu SQL tùy theo việc có update status hay không
        StringBuilder sql = new StringBuilder(SqlLoader.sql("account/update-account-security.sql"));
        if (statusId != null)
            sql.append(", status_id = ?");
        sql.append(" WHERE id = ?");

        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            ps.setBoolean(idx++, relogin);
            if (statusId != null)
                ps.setInt(idx++, statusId);
            ps.setInt(idx++, accountId);

            return ps.executeUpdate() > 0;
        }
    }

    /**
     * Reset mật khẩu tài khoản
     * Update: password ONLY (KHÔNG set require_relogin - để caller gọi
     * forceLogoutAndSecurityUpdate riêng)
     * ⚠️ Caller PHẢI gọi forceLogoutAndSecurityUpdate() sau để set require_relogin
     * 
     * @param username       Username của account
     * @param hashedPassword Mật khẩu đã hash
     * @return true nếu thành công, false nếu thất bại
     */
    public boolean resetPassword(String username, String hashedPassword) {
        String query = SqlLoader.sql("account/reset-password.sql");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setString(1, hashedPassword);
            statement.setString(2, username);

            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error resetting password: " + e.getMessage());
            return false;
        }
    }

    /**
     * Insert batch accounts and employees in single transaction
     * Loop insert accounts → Get IDs → Insert employees → Return count
     *
     * @param conn              Database connection (from BUS transaction)
     * @param accountsToInsert  List of AccountDTO to insert
     * @param employeesToInsert List of EmployeeDTO to insert
     * @return Number of successfully inserted employees
     * @throws SQLException
     */
    public int insertBatchAccountsAndEmployees(Connection conn,
            List<AccountDTO> accountsToInsert,
            List<com.legoshop.dto.EmployeeDTO> employeesToInsert) throws SQLException {

        if (accountsToInsert == null || accountsToInsert.isEmpty() ||
                employeesToInsert == null || employeesToInsert.size() != accountsToInsert.size()) {
            throw new SQLException("Invalid account or employee list");
        }

        String accountSql = SqlLoader.sql("account/insert-with-conn.sql");

        int count = accountsToInsert.size();
        var employees = EmployeeRepository.getInstance();
        try (PreparedStatement statement = conn.prepareStatement(accountSql, new String[] { "id" })) {
            int batchSize = JdbcBatch.importSize();
            for (int start = 0; start < count; start += batchSize) {
                int end = Math.min(start + batchSize, count);
                for (int index = start; index < end; index++) {
                    AccountDTO account = accountsToInsert.get(index);
                    statement.setString(1, account.getUsername());
                    statement.setString(2, account.getPassword());
                    statement.setInt(3, account.getRoleId());
                    statement.setInt(4, account.getStatusId());
                    statement.addBatch();
                }
                JdbcBatch.execute(statement, end - start);
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    for (int index = start; index < end; index++) {
                        if (!keys.next()) {
                            throw new SQLException("Missing account ID in import batch");
                        }
                        employeesToInsert.get(index).setAccountId(keys.getInt(1));
                    }
                }
                if (employees.insertBatchWithConn(conn, employeesToInsert.subList(start, end)) != end - start) {
                    throw new SQLException("Missing employee ID in import batch");
                }
            }
        }
        return count;
    }

}
