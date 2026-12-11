package com.legoshop.repository;

import com.legoshop.repository.jdbc.SqlLoader;
import com.legoshop.repository.jdbc.JdbcBatch;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.EmployeeDTO;
import com.legoshop.dto.EmployeeSessionDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.dto.EmployeeDetailDTO;
import com.legoshop.dto.EmployeeDisplayDTO;
import com.legoshop.dto.EmployeePersonalInfoDTO;
import com.legoshop.dto.EmployeeAccountInfoDTO;
import com.legoshop.dto.EmployeeJobInfoDTO;
import com.legoshop.dto.EmployeeExcelDTO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class EmployeeRepository extends BaseRepository<EmployeeDTO, Integer> {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(EmployeeRepository.class);
    public static final EmployeeRepository INSTANCE = new EmployeeRepository();

    private EmployeeRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "employee", "id");
    }

    public static EmployeeRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected EmployeeDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        return new EmployeeDTO(
                resultSet.getInt("id"),
                resultSet.getString("first_name"),
                resultSet.getString("last_name"),
                resultSet.getString("phone"),
                resultSet.getString("email"),
                resultSet.getDate("date_of_birth") != null
                        ? resultSet.getDate("date_of_birth").toLocalDate()
                        : null,
                resultSet.getObject("department_id") != null ? resultSet.getInt("department_id") : null,
                resultSet.getInt("status_id"),
                resultSet.getString("gender"),
                resultSet.getObject("account_id") != null ? resultSet.getInt("account_id") : null,
                resultSet.getString("avatar_url"),
                resultSet.getObject("position_id") != null ? resultSet.getInt("position_id") : null,
                resultSet.getString("health_insurance_code"),
                resultSet.getString("social_insurance_code"),
                resultSet.getString("unemployment_insurance_code"),
                resultSet.getBoolean("is_meal_support"),
                resultSet.getBoolean("is_transportation_support"),
                resultSet.getBoolean("is_accommodation_support"),
                resultSet.getObject("num_dependents") != null ? resultSet.getInt("num_dependents") : 0,
                resultSet.getTimestamp("created_at") != null
                        ? resultSet.getTimestamp("created_at").toLocalDateTime()
                        : null,
                resultSet.getTimestamp("updated_at") != null
                        ? resultSet.getTimestamp("updated_at").toLocalDateTime()
                        : null);
    }

    @Override
    protected String getInsertQuery() {
        return "(first_name, last_name, phone, email, date_of_birth, department_id, status_id, gender, account_id, position_id, health_insurance_code, social_insurance_code, unemployment_insurance_code, is_meal_support, is_transportation_support, is_accommodation_support, num_dependents, avatar_url) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, EmployeeDTO obj) throws SQLException {
        statement.setString(1, obj.getFirstName());
        statement.setString(2, obj.getLastName());
        statement.setString(3, obj.getPhone());
        statement.setString(4, obj.getEmail());
        statement.setObject(5, obj.getDateOfBirth());
        statement.setObject(6, obj.getDepartmentId());
        statement.setInt(7, obj.getStatusId());
        statement.setString(8, obj.getGender());
        statement.setObject(9, obj.getAccountId());
        statement.setObject(10, obj.getPositionId());
        statement.setString(11, obj.getHealthInsCode());
        statement.setString(12, obj.getSocialInsCode());
        statement.setString(13, obj.getUnemploymentInsCode());
        statement.setBoolean(14, obj.isMealSupport());
        statement.setBoolean(15, obj.isTransportationSupport());
        statement.setBoolean(16, obj.isAccommodationSupport());
        statement.setInt(17, obj.getNumDependents());
        statement.setString(18, obj.getAvatarUrl());
    }

    @Override
    protected String getUpdateQuery() {
        throw new UnsupportedOperationException("Cannot update Employee records.");
    }

    /**
     * Cập nhật TAB 1: Thông tin cá nhân
     * Update: firstName, lastName, phone, email, dateOfBirth, gender, healthInsCode
     */
    public boolean updatePersonalInfoBySelf(EmployeeDTO obj) {
        String query = SqlLoader.sql("employee/update-personal-info-by-self.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setString(1, obj.getFirstName());
            statement.setString(2, obj.getLastName());
            statement.setString(3, obj.getPhone());
            statement.setString(4, obj.getEmail());
            statement.setDate(5, obj.getDateOfBirth() != null ? java.sql.Date.valueOf(obj.getDateOfBirth()) : null);
            statement.setInt(6, obj.getId());

            return statement.executeUpdate() >= 0;
        } catch (SQLException e) {
            System.err.println("Error updating personal info (self): " + e.getMessage());
            return false;
        }
    }

    public boolean updatePersonalInfoByAdmin(EmployeeDTO obj) {
        String query = SqlLoader.sql("employee/update-personal-info-by-admin.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setString(1, obj.getFirstName());
            statement.setString(2, obj.getLastName());
            statement.setString(3, obj.getPhone());
            statement.setString(4, obj.getEmail());
            statement.setDate(5, obj.getDateOfBirth() != null ? java.sql.Date.valueOf(obj.getDateOfBirth()) : null);
            statement.setString(6, obj.getGender());
            statement.setString(7, obj.getAvatarUrl());
            statement.setInt(8, obj.getStatusId());
            statement.setInt(9, obj.getId());

            return statement.executeUpdate() >= 0;
        } catch (SQLException e) {
            System.err.println("Error updating personal info (admin): " + e.getMessage());
            return false;
        }
    }

    /**
     * Cập nhật TAB 2: Vị trí công tác
     * Update: departmentId, statusId trong employee table
     * Ghi nhật ký lịch sử điều chuyển trong employment_history table
     */
    public boolean updateJobPosition(EmployeeDTO obj) {
        String query = SqlLoader.sql("employee/update-job-position.sql");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setObject(1, obj.getDepartmentId());
            statement.setInt(2, obj.getStatusId());
            statement.setObject(3, obj.getUpdatedAt());
            statement.setInt(4, obj.getId());

            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error updating job position: " + e.getMessage());
            return false;
        }
    }

    public boolean updateJobInfo(Connection conn, EmployeeDTO obj) {
        String query = SqlLoader.sql("employee/update-job-info.sql");

        // Không dùng try-with-resources cho Connection ở đây vì BUS quản lý vòng đời
        // của nó
        try (PreparedStatement statement = conn.prepareStatement(query)) {

            statement.setObject(1, obj.getDepartmentId());
            statement.setInt(2, obj.getPositionId());
            statement.setInt(3, obj.getId());

            return statement.executeUpdate() >= 0;
        } catch (SQLException e) {
            System.err.println("Error updating job info in DAL: " + e.getMessage());
            return false;
        }
    }

    /**
     * Get employee by account ID - [STATELESS] Direct DB query, no cache
     * 
     * @param accountId Account ID to search for
     * @return EmployeeDTO or null if not found
     */
    public EmployeeDTO getByAccountId(int accountId) {
        String query = SqlLoader.sql("employee/get-by-account-id.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, accountId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapResultSetToObject(resultSet);
                }
            }
        } catch (SQLException e) {
            System.err.println("Error getting employee by account ID: " + e.getMessage());
        }
        return null;
    }

    public EmployeeSessionDTO getEmployeeSessionByAccountId(int accountId) {
        String sql = SqlLoader.sql("employee/get-employee-session-by-account-id.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    EmployeeSessionDTO session = new EmployeeSessionDTO();
                    session.setAccountId(rs.getInt("account_id"));
                    session.setEmployeeId(rs.getInt("employee_id"));
                    session.setUsername(rs.getString("username"));
                    session.setFullName(rs.getString("first_name") + " " + rs.getString("last_name"));
                    session.setRoleId(rs.getInt("role_id"));
                    session.setRoleName(rs.getString("role_name"));
                    session.setPositionId(rs.getInt("position_id"));
                    session.setPositionName(rs.getString("position_name"));

                    return session;
                }
            }
        } catch (SQLException e) {
            log.error("Operation failed", e);
        }
        return null;
    }

    public int countByRoleId(int roleId) {
        if (roleId <= 0) {
            return 0; // Trả về 0 nếu roleId không hợp lệ
        }

        String query = SqlLoader.sql("employee/count-by-role-id.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, roleId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt(1); // Lấy số lượng nhân viên
                }
            }
        } catch (SQLException e) {
            System.err.println("Error counting employees by role ID: " + e.getMessage());
        }
        return 0; // Trả về 0 nếu có lỗi xảy ra
    }

    /**
     * Query EmployeeDetailDTO - JOIN tất cả bảng cần thiết 1 lần
     * Thay thế cho EmployeeViewProvider (không cần gọi nhiều getById)
     * 
     * @param employeeId ID của employee
     * @return EmployeeDetailDTO hoặc null nếu không tìm thấy
     */
    public EmployeeDetailDTO getDetailById(int employeeId) {
        String sql = SqlLoader.sql("employee/get-detail-by-id.sql");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, employeeId);
            System.out.println("DEBUG: Executing query for employee ID: " + employeeId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    System.out.println("DEBUG: Found employee record for ID: " + employeeId);
                    EmployeeDetailDTO result = mapResultSetToDetailDTO(resultSet);
                    System.out.println("DEBUG: Mapped EmployeeDetailDTO: " + result);
                    return result;
                } else {
                    System.out.println("DEBUG: No employee record found for ID: " + employeeId);
                }
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving employee detail: " + e.getMessage());
            log.error("Operation failed", e);
        }

        return null;
    }

    /**
     * Map ResultSet từ getDetailById() → EmployeeDetailDTO
     */
    private EmployeeDetailDTO mapResultSetToDetailDTO(ResultSet rs) throws SQLException {
        try {
            int empId = rs.getInt("id");
            String firstName = rs.getString("first_name");
            String lastName = rs.getString("last_name");
            System.out.println("DEBUG: Mapping employee - ID: " + empId + ", Name: " + firstName + " " + lastName);

            EmployeeDetailDTO result = EmployeeDetailDTO.builder()
                    // Base info
                    .id(empId)
                    .employeeId(empId)
                    .firstName(firstName)
                    .lastName(lastName)
                    .gender(rs.getString("gender"))
                    .dateOfBirth(rs.getDate("date_of_birth") != null ? rs.getDate("date_of_birth").toLocalDate() : null)
                    .phone(rs.getString("phone"))
                    .email(rs.getString("email"))
                    .healthInsCode(rs.getString("health_insurance_code"))

                    // Department & Role
                    .departmentId(rs.getObject("department_id") != null ? rs.getInt("department_id") : null)
                    .departmentName(rs.getString("department_name"))
                    .roleId(rs.getInt("role_id"))
                    .roleName(rs.getString("role_name"))

                    // Account info
                    .accountId(rs.getObject("account_id_mapped") != null ? rs.getInt("account_id_mapped") : 0)
                    .username(rs.getString("username"))
                    .accountStatusId(rs.getObject("account_status_id") != null ? rs.getInt("account_status_id") : 0)
                    .accountStatus(rs.getString("account_status_desc"))

                    // Employee status
                    .statusId(rs.getInt("status_id"))
                    .statusDescription(rs.getString("emp_status_desc"))

                    // Salary
                    .positionId(rs.getInt("position_id"))
                    .positionName(rs.getString("position_name"))
                    .wage(rs.getObject("wage") != null ? rs.getBigDecimal("wage") : null)

                    .numDependents(rs.getObject("num_dependents") != null ? rs.getInt("num_dependents") : null)

                    // Insurance & Support flags
                    .socialInsCode(rs.getString("social_insurance_code"))
                    .unemploymentInsCode(rs.getString("unemployment_insurance_code"))
                    .isMealSupport(rs.getBoolean("is_meal_support"))
                    .isTransportationSupport(rs.getBoolean("is_transportation_support"))
                    .isAccommodationSupport(rs.getBoolean("is_accommodation_support"))

                    // Timestamps
                    .createdAt(
                            rs.getTimestamp("created_at") != null ? rs.getTimestamp("created_at").toLocalDateTime()
                                    : null)
                    .updatedAt(
                            rs.getTimestamp("updated_at") != null ? rs.getTimestamp("updated_at").toLocalDateTime()
                                    : null)

                    .build();

            System.out.println("DEBUG: Built EmployeeDetailDTO: " + result.toString());
            return result;
        } catch (SQLException e) {
            System.err.println("DEBUG: Error mapping ResultSet to EmployeeDetailDTO: " + e.getMessage());
            log.error("Operation failed", e);
            throw e;
        }
    }

    public PagedResponse<EmployeeDisplayDTO> filterEmployeesPagedForManageDisplay(
            String keyword, int filterPosId, int statusId, int pageIndex, int pageSize,
            int excludeId, int currentAccountRoleId) {
        return filterEmployeesPagedForManageDisplay(keyword, filterPosId, statusId, -1, -1, "", null, null,
                pageIndex, pageSize, excludeId, currentAccountRoleId);
    }

    public PagedResponse<EmployeeDisplayDTO> filterEmployeesPagedForManageDisplay(
            String keyword, int filterPosId, int statusId, int departmentId, int filterRoleId,
            String gender, java.math.BigDecimal minSalary, java.math.BigDecimal maxSalary,
            int pageIndex, int pageSize, int excludeId, int currentAccountRoleId) {

        List<EmployeeDisplayDTO> items = new ArrayList<>();
        int totalItems = 0;
        int offset = pageIndex * pageSize;

        String sql = SqlLoader.sql("employee/filter-employees-paged-for-manage-display.sql");

        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            String cleanKeyword = (keyword == null) ? "" : keyword.trim();
            String searchKey = "%" + cleanKeyword.toLowerCase() + "%";
            String cleanGender = (gender == null) ? "" : gender.trim();

            int idx = 1;
            ps.setInt(idx++, excludeId);

            ps.setString(idx++, cleanKeyword);
            ps.setString(idx++, searchKey);
            ps.setString(idx++, searchKey);
            ps.setString(idx++, searchKey);
            ps.setString(idx++, searchKey);
            ps.setString(idx++, searchKey);

            // Filter theo Position ID
            ps.setInt(idx++, filterPosId);
            ps.setInt(idx++, filterPosId);

            // Filter theo Status ID
            ps.setInt(idx++, statusId);
            ps.setInt(idx++, statusId);

            // Filter theo Department ID
            ps.setInt(idx++, departmentId);
            ps.setInt(idx++, departmentId);

            // Filter theo Role ID
            ps.setInt(idx++, filterRoleId);
            ps.setInt(idx++, filterRoleId);

            // Filter theo Gender
            ps.setString(idx++, cleanGender);
            ps.setString(idx++, cleanGender);

            // Filter theo Khoảng lương (pos.wage)
            if (minSalary != null) {
                ps.setBigDecimal(idx++, minSalary);
                ps.setBigDecimal(idx++, minSalary);
            } else {
                ps.setNull(idx++, Types.DECIMAL);
                ps.setNull(idx++, Types.DECIMAL);
            }

            if (maxSalary != null) {
                ps.setBigDecimal(idx++, maxSalary);
                ps.setBigDecimal(idx++, maxSalary);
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

                    // Lưu ý: Nhớ thêm RoleId vào DTO nếu bạn muốn xử lý ẩn nút trên JavaFX
                    items.add(mapResultSetToDisplayObject(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi lọc nhân viên: " + e.getMessage());
        }

        return new PagedResponse<>(items, totalItems, pageIndex, pageSize);
    }

    /**
     * Map ResultSet to EmployeeDisplayDTO for manage display
     * 
     * @param rs ResultSet from filterEmployeesPagedForManageDisplay
     * @return EmployeeDisplayDTO
     */
    private EmployeeDisplayDTO mapResultSetToDisplayObject(ResultSet rs) throws SQLException {
        return new EmployeeDisplayDTO(
                rs.getInt("id"),
                rs.getString("first_name") + " " + rs.getString("last_name"),
                rs.getString("gender"),
                rs.getInt("position_id"),
                rs.getString("positionName"),
                rs.getObject("wage") != null ? rs.getBigDecimal("wage") : null,
                rs.getString("username"),
                rs.getInt("status_id"),
                rs.getString("statusDescription"));
    }
    // ==================== 4 NEW GETTER METHODS (per tab) ====================

    /**
     * Lấy thông tin cá nhân của nhân viên (TAB 1: PERSONAL INFO)
     * 
     * @param employeeId ID của employee
     * @return EmployeePersonalInfoDTO hoặc null nếu không tìm thấy
     */
    public EmployeePersonalInfoDTO getPersonalInfo(int employeeId) {
        String sql = SqlLoader.sql("employee/get-personal-info.sql");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, employeeId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return EmployeePersonalInfoDTO.builder()
                            .employeeId(resultSet.getInt("employee_id"))
                            .firstName(resultSet.getString("first_name"))
                            .lastName(resultSet.getString("last_name"))
                            .dateOfBirth(resultSet.getDate("date_of_birth") != null
                                    ? resultSet.getDate("date_of_birth").toLocalDate()
                                    : null)
                            .gender(resultSet.getString("gender"))
                            .phone(resultSet.getString("phone"))
                            .email(resultSet.getString("email"))
                            .statusId(resultSet.getInt("status_id"))
                            .statusName(resultSet.getString("status_name"))
                            .avatarUrl(resultSet.getString("avatar_url"))
                            .createdAt(resultSet.getTimestamp("created_at") != null
                                    ? resultSet.getTimestamp("created_at").toLocalDateTime()
                                    : null)
                            .updatedAt(resultSet.getTimestamp("updated_at") != null
                                    ? resultSet.getTimestamp("updated_at").toLocalDateTime()
                                    : null)
                            .build();
                }
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving employee personal info: " + e.getMessage());
        }

        return null;
    }

    /**
     * Lấy thông tin tài khoản của nhân viên (TAB 2: ACCOUNT INFO)
     * 
     * @param employeeId ID của employee
     * @return EmployeeAccountInfoDTO hoặc null nếu không tìm thấy
     */
    public EmployeeAccountInfoDTO getAccountInfo(int employeeId) {
        String sql = SqlLoader.sql("employee/get-account-info.sql");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, employeeId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return EmployeeAccountInfoDTO.builder()
                            .accountId(
                                    resultSet.getObject("account_id") != null ? resultSet.getInt("account_id") : null)
                            .username(resultSet.getString("username"))
                            .roleId(resultSet.getObject("role_id") != null ? resultSet.getInt("role_id") : null)
                            .roleName(resultSet.getString("role_name"))
                            .accountStatusId(resultSet.getObject("account_status_id") != null
                                    ? resultSet.getInt("account_status_id")
                                    : null)
                            .accountStatus(resultSet.getString("account_status"))
                            .lastLogin(resultSet.getTimestamp("last_login") != null
                                    ? resultSet.getTimestamp("last_login").toLocalDateTime()
                                    : null)
                            .createdAt(resultSet.getTimestamp("created_at") != null
                                    ? resultSet.getTimestamp("created_at").toLocalDateTime()
                                    : null)
                            .updatedAt(resultSet.getTimestamp("updated_at") != null
                                    ? resultSet.getTimestamp("updated_at").toLocalDateTime()
                                    : null)
                            .build();
                }
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving employee account info: " + e.getMessage());
        }

        return null;
    }

    /**
     * Lấy thông tin công việc của nhân viên (TAB 3: JOB INFO)
     * Note: employmentHistoryDetail sẽ được load riêng thông qua BUS
     * 
     * @param employeeId ID của employee
     * @return EmployeeJobInfoDTO hoặc null nếu không tìm thấy
     */
    public EmployeeJobInfoDTO getJobInfo(int employeeId) {
        // Câu SQL JOIN các bảng để lấy Position từ Employee
        String sql = SqlLoader.sql("employee/get-job-info.sql");

        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, employeeId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return EmployeeJobInfoDTO.builder()
                            .departmentId(
                                    resultSet.getObject("department_id") != null ? resultSet.getInt("department_id")
                                            : null)
                            .departmentName(resultSet.getString("department_name"))

                            // Lấy thông tin Position (Vị trí công việc & Lương)
                            .positionId(
                                    resultSet.getObject("position_id") != null ? resultSet.getInt("position_id") : null)
                            .positionName(resultSet.getString("position_name"))
                            .wage(resultSet.getBigDecimal("wage"))

                            .statusId(resultSet.getObject("status_id") != null ? resultSet.getInt("status_id") : null)
                            .statusDescription(resultSet.getString("status_description"))

                            .createdAt(resultSet.getTimestamp("created_at") != null
                                    ? resultSet.getTimestamp("created_at").toLocalDateTime()
                                    : null)
                            .updatedAt(resultSet.getTimestamp("updated_at") != null
                                    ? resultSet.getTimestamp("updated_at").toLocalDateTime()
                                    : null)
                            .build();
                }
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving employee job info: " + e.getMessage());
        }
        return null;
    }

    /**
     * Insert Employee sử dụng Connection truyền vào (phục vụ Transaction)
     * 
     * @param conn Connection từ Master BUS
     * @param obj  EmployeeDTO cần lưu
     * @return true nếu insert thành công
     * @throws SQLException
     */
    public boolean insertWithConn(Connection conn, EmployeeDTO obj) throws SQLException {
        String sql = (SqlLoader.sql("employee/insert-with-conn.sql") + " ") + getInsertQuery();

        // Sử dụng RETURN_GENERATED_KEYS để lấy ID tự tăng sau khi chèn thành công
        try (PreparedStatement statement = conn.prepareStatement(sql, new String[] { "id" })) {

            // 1. Gán các tham số (Dùng lại hàm setInsertParameters bạn đã viết ở trên)
            setInsertParameters(statement, obj);

            // 2. Thực thi lệnh
            int affectedRows = statement.executeUpdate();

            if (affectedRows > 0) {
                // 3. Lấy ID vừa sinh ra gán ngược lại cho đối tượng DTO
                try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                    if (generatedKeys.next()) {
                        obj.setId(generatedKeys.getInt(1));
                        return true;
                    }
                }
            }
            return false;
        }
    }

    public boolean updateStatus(int id, int newStatusId) {
        String query = SqlLoader.sql("employee/update-status.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, newStatusId);
            statement.setInt(2, id);

            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error updating employee status: " + e.getMessage());
            return false;
        }
    }

    /**
     * Get all employees with a specific status ID
     */
    public ArrayList<EmployeeDTO> getByStatusId(int statusId) {
        ArrayList<EmployeeDTO> list = new ArrayList<>();
        String query = SqlLoader.sql("employee/get-by-status-id.sql");
        try (Connection connection = connectionFactory.newConnection();
                PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setInt(1, statusId);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    list.add(mapResultSetToObject(resultSet));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error getting employees by status: " + e.getMessage());
        }
        return list;
    }

    /**
     * Lấy danh sách nhân viên với thông tin đầy đủ để export Excel
     * JOINs: Position, Department, Account, Status
     */
    public ArrayList<EmployeeExcelDTO> getAllEmployeesForExcel() {
        ArrayList<EmployeeExcelDTO> rows = new ArrayList<>();
        try {
            streamForExcel(rows::add);
            return rows;
        } catch (SQLException error) {
            throw new IllegalStateException("Could not read employee export", error);
        }
    }

    public void streamForExcel(java.util.function.Consumer<EmployeeExcelDTO> sink) throws SQLException {
        JdbcBatch.read(connectionFactory, SqlLoader.sql("employee/get-all-employees-for-excel.sql"),
                this::mapExcelRow, sink);
    }

    private EmployeeExcelDTO mapExcelRow(ResultSet rs) throws SQLException {
        EmployeeExcelDTO emp = new EmployeeExcelDTO();
        emp.setId(rs.getInt("id"));
        emp.setFullName(rs.getString("full_name"));
        emp.setGender(rs.getString("gender"));
        emp.setPositionName(rs.getString("position_name"));
        emp.setDepartmentName(rs.getString("department_name"));
        emp.setHealthInsCode(rs.getString("health_insurance_code"));
        emp.setSocialInsCode(rs.getString("social_insurance_code"));
        emp.setUnemploymentInsCode(rs.getString("unemployment_insurance_code"));
        emp.setMealSupport(rs.getBoolean("is_meal_support"));
        emp.setTransportationSupport(rs.getBoolean("is_transportation_support"));
        emp.setAccommodationSupport(rs.getBoolean("is_accommodation_support"));
        emp.setNumDependents(rs.getInt("num_dependents"));
        emp.setUsername(rs.getString("username"));
        emp.setStatusDescription(rs.getString("status_description"));

        Object wage = rs.getObject("wage");
        if (wage != null) {
            emp.setWage(rs.getBigDecimal("wage"));
        } else {
            emp.setWage(java.math.BigDecimal.ZERO);
        }
        return emp;
    }

    /**
     * Insert batch employees in single transaction
     * Tạo batch nhân viên 1 lượt (đã có account_id được set sẵn)
     *
     * @param conn      Database connection (from BUS transaction)
     * @param employees List of EmployeeDTO to insert
     * @return Number of successfully inserted employees
     * @throws SQLException
     */
    public int insertBatchWithConn(Connection conn, java.util.List<EmployeeDTO> employees) throws SQLException {
        if (employees == null || employees.isEmpty()) {
            return 0;
        }

        String sql = (SqlLoader.sql("employee/insert-with-conn.sql") + " ") + getInsertQuery();
        int successCount = 0;

        try (PreparedStatement statement = conn.prepareStatement(sql, new String[] { "id" })) {

            // Add all employees to batch
            for (EmployeeDTO emp : employees) {
                setInsertParameters(statement, emp);
                statement.addBatch();
            }

            // Execute batch
            JdbcBatch.execute(statement, employees.size());

            // Get generated keys and assign to objects
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                int index = 0;
                while (generatedKeys.next() && index < employees.size()) {
                    employees.get(index).setId(generatedKeys.getInt(1));
                    index++;
                    successCount++;
                }
            }

            return successCount;
        } catch (SQLException e) {
            System.err.println("Lỗi DAL insertBatchWithConn: " + e.getMessage());
            throw e;
        }
    }

    // ===== HR STATISTIC HELPERS =====

    public int countActiveEmployees() {
        final String sql = SqlLoader.sql("employee/count-active-employees.sql");
        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt("cnt");
            }
        } catch (SQLException e) {
            System.err.println("Error counting active employees: " + e.getMessage());
        }
        return 0;
    }

    public int countNewEmployeesInMonth(int month, int year) {
        final String sql = SqlLoader.sql("employee/count-new-employees-in-month.sql");
        try (Connection conn = connectionFactory.newConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, month);
            ps.setInt(2, year);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("cnt");
                }
            }
        } catch (SQLException e) {
            System.err.println("Error counting new employees in month: " + e.getMessage());
        }
        return 0;
    }

}
