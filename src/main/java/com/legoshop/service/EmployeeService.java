package com.legoshop.service;

import com.legoshop.repository.AccountRepository;
import com.legoshop.repository.jdbc.LegacyConnectionBridge;
import com.legoshop.repository.EmployeeRepository;
import com.legoshop.dto.EmployeeDTO;
import com.legoshop.dto.EmployeeSessionDTO;
import com.legoshop.dto.ImportEmployeeExcelDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.dto.RoleDTO;
import com.legoshop.dto.EmployeeDetailDTO;
import com.legoshop.dto.EmployeeDisplayDTO;
import com.legoshop.dto.EmployeePersonalInfoDTO;
import com.legoshop.dto.EmployeeAccountInfoDTO;
import com.legoshop.dto.EmployeeJobInfoDTO;
import com.legoshop.dto.EmployeeExcelDTO;
import com.legoshop.dto.EmployeePersonalInfoBundle;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.AccountDTO;
import com.legoshop.dto.StatusDTO;
import com.legoshop.enums.*;
import com.legoshop.service.ExcelImportService;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.repository.jdbc.JdbcBatch;
import com.legoshop.validation.ValidationUtils;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import lombok.extern.slf4j.Slf4j;

import java.util.*;

@Slf4j
public class EmployeeService extends BaseService<EmployeeDTO, Integer> {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(EmployeeService.class);
    private static final EmployeeService INSTANCE = new EmployeeService();

    private EmployeeService() {
    }

    public static EmployeeService getInstance() {
        return INSTANCE;
    }

    @Override
    public ArrayList<EmployeeDTO> getAll() {
        return EmployeeRepository.getInstance().getAll();
    }

    @Override
    protected Integer getKey(EmployeeDTO obj) {
        return obj.getId();
    }

    public int nextId() {
        return EmployeeRepository.getInstance().getLastIdEver() + 1;
    }

    public EmployeeDTO getByAccountId(int accountId) {
        if (accountId <= 0)
            return null;
        return EmployeeRepository.getInstance().getByAccountId(accountId);
    }

    public EmployeeSessionDTO getEmployeeSessionByAccountId(int accountId) {
        if (accountId <= 0)
            return null;
        return EmployeeRepository.getInstance().getEmployeeSessionByAccountId(accountId);
    }

    @Override
    public EmployeeDTO getById(Integer id) {
        if (id <= 0)
            return null;
        return EmployeeRepository.getInstance().getById(id);
    }

    public BUSResult delete(int id) {
        if (id <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS);

        SessionManagerService session = SessionManagerService.getInstance();
        int currentLoginId = session.employeeLoginId();
        // int currentUserRoleId = session.employeeRoleId();
        // 1. Không cho tự xóa chính mình
        if (currentLoginId == id)
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.EMPLOYEE_CANNOT_DELETE_SELF);

        // 2. Không cho xóa IT Admin hệ thống (ID = 1)
        if (id == 1)
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.EMPLOYEE_CANNOT_DELETE_SYSTEM);

        EmployeeDTO targetEmployee = getById(id);
        if (targetEmployee == null)
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);
        // if (currentUserRoleId != 1) {
        // // Kiểm tra xem đối tượng bị xóa (target) có quyền xóa nhân viên hay không
        // // Nếu target cũng có quyền xóa => Coi như ngang quyền => Chặn
        // boolean targetHasDeletePermission = PermissionService.getInstance()
        // .isRoleHavePermission(targetEmployee.getRoleId(),
        // PermissionKey.EMPLOYEE_DELETE);

        // if (targetHasDeletePermission) {
        // return new BUSResult(BUSOperationResult.FAIL,
        // AppMessages.EMPLOYEE_ERROR_DELETE_SAME_AUTHORITY);
        // }
        // }
        int inactiveId = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.EMPLOYEE, Status.Employee.INACTIVE).getId();

        boolean hasInvoice = InvoiceService.getInstance().isEmployeeInAnyInvoice(id);
        boolean hasImport = ImportService.getInstance().isEmployeeInAnyImport(id);
        // Có thể có thêm các ràng buộc khác ....
        boolean hasAnyTransaction = hasInvoice || hasImport;
        if (targetEmployee.getStatusId() == inactiveId && hasAnyTransaction) {
            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.DATA_ALREADY_DELETED);
        }
        boolean success = hasAnyTransaction ? EmployeeRepository.getInstance().updateStatus(id, inactiveId)
                : EmployeeRepository.getInstance().delete(id);
        if (!success)
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);

        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.EMPLOYEE_DELETE_SUCCESS);
    }

    /**
     * Insert employee full với AccountDTO (không dùng TaxDTO nữa vì numDependents
     * đã nằm trong EmployeeDTO)
     */
    public BUSResult insertEmployeeFull(EmployeeDTO employee, AccountDTO account) {
        // 1. Validate tham số đầu vào
        if (employee == null || account == null) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }
        // Kiểm tra quyền: Nếu người dùng không phải admin thì không cho tạo account với
        // role admin
        if (SessionManagerService.getInstance().employeeRoleId() != 1 && account.getRoleId() == 1) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }
        // 2. Chuẩn hóa dữ liệu
        ValidationUtils validate = ValidationUtils.getInstance();
        employee.setEmail(validate.convertEmptyStringToNull(employee.getEmail()));
        employee.setFirstName(validate.normalizeWhiteSpace(employee.getFirstName()));
        employee.setLastName(validate.normalizeWhiteSpace(employee.getLastName()));
        employee.setPhone(validate.normalizeWhiteSpace(employee.getPhone()));

        // 3. Validate logic nghiệp vụ
        if (!isValidEmployeeInputForInsert(employee))
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);

        // 4. Kiểm tra ràng buộc hệ thống
        if (!StatusService.getInstance().isValidStatusIdForType(StatusType.EMPLOYEE, employee.getStatusId()))
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.STATUS_IDForType_INVALID);

        if (!DepartmentService.getInstance().isDepartmentActive(employee.getDepartmentId()))
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.EMPLOYEE_ADD_DEPARTMENT_INVALID);

        if (AccountService.getInstance().existsByUsername(account.getUsername()))
            return new BUSResult(BUSOperationResult.CONFLICT, AppMessages.ACCOUNT_USERNAME_DUPLICATE);
        if (employee.getHealthInsCode() == null || employee.getHealthInsCode().trim().isEmpty())
            employee.setHealthInsCode("0");
        if (employee.getSocialInsCode() == null || employee.getSocialInsCode().trim().isEmpty())
            employee.setSocialInsCode("0");
        if (employee.getUnemploymentInsCode() == null || employee.getUnemploymentInsCode().trim().isEmpty())
            employee.setUnemploymentInsCode("0");
        Connection conn = null;
        BUSResult finalResult = null;

        try {
            conn = LegacyConnectionBridge.getInstance().getConnectionFactory().newConnection();
            conn.setAutoCommit(false);

            // Bước A: Insert Account trước để lấy account_id
            if (!AccountService.getInstance().insertWithConn(conn, account)) {
                throw new Exception("ACCOUNT_FAIL");
            }

            // Bước B: Gán ID tài khoản vừa tạo cho nhân viên và Insert Employee
            employee.setAccountId(account.getId());
            if (!EmployeeRepository.getInstance().insertWithConn(conn, employee)) {
                throw new Exception("EMPLOYEE_FAIL");
            }

            conn.commit();
            finalResult = new BUSResult(BUSOperationResult.SUCCESS, AppMessages.EMPLOYEE_ADD_SUCCESS);

        } catch (Exception e) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ex) {
                    log.error("Operation failed", ex);
                }
            }

            // Phân loại lỗi
            String errorMsg = e.getMessage();
            if ("ACCOUNT_FAIL".equals(errorMsg) || "EMPLOYEE_FAIL".equals(errorMsg)) {
                finalResult = new BUSResult(BUSOperationResult.FAIL, AppMessages.UNKNOWN_ERROR);
            } else {
                finalResult = new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
            }

            System.err.println("[DEBUG] Transaction failed at: " + errorMsg);
        } finally {
            if (conn != null) {
                try {
                    conn.close();
                } catch (SQLException e) {
                    log.error("Operation failed", e);
                }
            }
        }

        return finalResult;
    }

    public boolean isValidEmployeeInputForInsert(EmployeeDTO obj) {
        if (obj == null) {
            return false;
        }

        ValidationUtils validator = ValidationUtils.getInstance();

        // 1. Kiểm tra Họ đệm (Bắt buộc)
        String firstName = obj.getFirstName();
        if (firstName == null || firstName.trim().isEmpty()) {
            return false;
        }
        if (!validator.validateVietnameseText100(firstName)) {
            return false;
        }

        // 2. Kiểm tra Tên (Bắt buộc)
        String lastName = obj.getLastName();
        if (lastName == null || lastName.trim().isEmpty()) {
            return false;
        }
        if (!validator.validateVietnameseText100(lastName)) {
            return false;
        }

        // 3. Kiểm tra Số điện thoại (Bắt buộc)
        String phone = obj.getPhone();
        if (phone == null || phone.trim().isEmpty()) {
            return false;
        }
        if (!validator.validateVietnamesePhoneNumber(phone)) {
            return false;
        }

        // 4. Kiểm tra Email (BẮT BUỘC)
        String email = obj.getEmail();
        // Email không được null, không được rỗng và phải đúng định dạng
        if (email == null || email.trim().isEmpty() || !validator.validateEmail(email)) {
            return false;
        }

        // 5. Kiểm tra Ngày sinh (BẮT BUỘC)
        LocalDate dob = obj.getDateOfBirth();
        // Ngày sinh không được null và phải thỏa mãn logic (ví dụ: đủ 18 tuổi)
        if (dob == null || !validator.validateDateOfBirth(dob)) {
            return false;
        }

        return true;
    }

    public BUSResult filterEmployeesPagedForManageDisplay(String keyword, int pos, int statusFilter,
            int pageIndex, int pageSize) {
        return filterEmployeesPagedForManageDisplay(keyword, pos, statusFilter, -1, -1, "", null, null,
                pageIndex, pageSize);
    }

    public BUSResult filterEmployeesPagedForManageDisplay(String keyword, int pos, int statusFilter,
            int departmentId, int filterRoleId, String gender,
            java.math.BigDecimal minSalary, java.math.BigDecimal maxSalary,
            int pageIndex, int pageSize) {
        String cleanKeyword = (keyword == null) ? "" : keyword.trim().toLowerCase();
        int finalPos = (pos <= 0) ? -1 : pos;
        int finalStatusId = (statusFilter <= 0) ? -1 : statusFilter;
        int finalDeptId = (departmentId <= 0) ? -1 : departmentId;
        int finalRoleId = (filterRoleId <= 0) ? -1 : filterRoleId;
        String cleanGender = (gender == null) ? "" : gender.trim();
        int finalPageIndex = Math.max(0, pageIndex);
        int finalPageSize = (pageSize <= 0) ? DEFAULT_PAGE_SIZE : pageSize;
        int roleId = SessionManagerService.getInstance().employeeRoleId();
        int employeeId = SessionManagerService.getInstance().employeeLoginId();
        // Gọi DAL với JOIN để lấy dữ liệu hoàn chỉnh
        PagedResponse<EmployeeDisplayDTO> pagedData = EmployeeRepository.getInstance()
                .filterEmployeesPagedForManageDisplay(cleanKeyword, finalPos, finalStatusId,
                        finalDeptId, finalRoleId, cleanGender, minSalary, maxSalary,
                        finalPageIndex, finalPageSize, employeeId, roleId);

        return new BUSResult(BUSOperationResult.SUCCESS, null, pagedData);
    }

    public BUSResult updatePersonalInfoBySelf(EmployeeDTO obj) {
        // 1. Kiểm tra tham số cơ bản
        if (obj == null || obj.getId() <= 0) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }

        ValidationUtils validator = ValidationUtils.getInstance();

        // 2. Validate Họ và Tên (Bắt buộc)
        if (obj.getFirstName() == null || obj.getFirstName().trim().isEmpty() ||
                obj.getLastName() == null || obj.getLastName().trim().isEmpty() ||
                !validator.validateVietnameseText100(obj.getFirstName()) ||
                !validator.validateVietnameseText100(obj.getLastName())) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);
        }

        // 3. Validate Ngày sinh (Bắt buộc)
        if (obj.getDateOfBirth() == null || !validator.validateDateOfBirth(obj.getDateOfBirth())) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);
        }

        // 4. Validate Số điện thoại (Bắt buộc - Đã bỏ check !isEmpty)
        if (obj.getPhone() == null || obj.getPhone().trim().isEmpty() ||
                !validator.validateVietnamesePhoneNumber(obj.getPhone())) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);
        }

        // 5. Validate Email (Bắt buộc - Đã bỏ check !isEmpty)
        if (obj.getEmail() == null || obj.getEmail().trim().isEmpty() ||
                !validator.validateEmail(obj.getEmail())) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);
        }

        // 6. Thực thi Update
        if (!EmployeeRepository.getInstance().updatePersonalInfoBySelf(obj)) {
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }

        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.EMPLOYEE_PERSONAL_UPDATE_SUCCESS);
    }

    public BUSResult updatePersonalInfoByAdmin(EmployeeDTO obj) {
        // 1. Kiểm tra tham số đầu vào cơ bản
        if (obj == null || obj.getId() <= 0 || obj.getStatusId() <= 0) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }

        SessionManagerService session = SessionManagerService.getInstance();
        int currentLoginId = session.employeeLoginId();
        // int currentUserRoleId = session.employeeRoleId();

        // 2. Kiểm tra đối tượng đặc biệt
        if (obj.getId() == 1) { // Bảo vệ IT Admin hệ thống
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.EMPLOYEE_CANNOT_UPDATE_SYSTEM);
        }

        if (obj.getId() == currentLoginId) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.EMPLOYEE_CANNOT_UPDATE_SELF);
        }

        // 3. Lấy thông tin hiện tại của người bị sửa để check quyền
        EmployeeDTO targetEmployee = getById(obj.getId());
        if (targetEmployee == null) {
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);
        }

        // 4. CHECK QUYỀN NGANG HÀNG (Logic của bạn)
        // if (currentUserRoleId != 1) {
        // boolean targetHasAdminPermission = PermissionService.getInstance()
        // .isRoleHavePermission(targetEmployee.getRoleId(),
        // PermissionKey.EMPLOYEE_PERSONAL_UPDATE);

        // if (targetHasAdminPermission) {
        // return new BUSResult(BUSOperationResult.FAIL,
        // AppMessages.EMPLOYEE_ERROR_UPDATE_SAME_AUTHORITY);
        // }
        // }

        // 5. Validate logic "Bắt buộc điền" (Đã đồng bộ)
        ValidationUtils validator = ValidationUtils.getInstance();

        // Check null/empty cho các trường bắt buộc
        if (obj.getFirstName() == null || obj.getFirstName().trim().isEmpty() ||
                obj.getLastName() == null || obj.getLastName().trim().isEmpty() ||
                obj.getPhone() == null || obj.getPhone().trim().isEmpty() ||
                obj.getEmail() == null || obj.getEmail().trim().isEmpty() ||
                obj.getGender() == null || obj.getDateOfBirth() == null) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);
        }

        // Check định dạng
        if (!validator.validateDateOfBirth(obj.getDateOfBirth()) ||
                !validator.validateVietnameseText100(obj.getFirstName()) ||
                !validator.validateVietnameseText100(obj.getLastName()) ||
                !validator.validateVietnamesePhoneNumber(obj.getPhone()) ||
                !validator.validateEmail(obj.getEmail())) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);
        }

        // Check giới tính hợp lệ
        if (!obj.getGender().equals(Gender.MALE.getDisplayName()) &&
                !obj.getGender().equals(Gender.FEMALE.getDisplayName())) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);
        }

        // 6. Thực thi xuống DB
        if (!EmployeeRepository.getInstance().updatePersonalInfoByAdmin(obj)) {
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }

        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.EMPLOYEE_PERSONAL_UPDATE_SUCCESS);
    }

    public BUSResult updateJobInfo(EmployeeDTO obj) {
        // 1. Validate & Security
        if (obj == null || obj.getId() <= 0 || obj.getDepartmentId() == null
                || obj.getDepartmentId() <= 0 || obj.getPositionId() == null || obj.getPositionId() <= 0) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        } // <-- HOÀNG THIẾU DẤU NÀY NÈ

        SessionManagerService session = SessionManagerService.getInstance();

        // Chặn update tài khoản hệ thống hoặc tự update chính mình
        if (obj.getId() == 1)
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.EMPLOYEE_CANNOT_UPDATE_SYSTEM);
        if (obj.getId() == session.employeeLoginId())
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.EMPLOYEE_CANNOT_UPDATE_SELF);

        // Kiểm tra nhân viên có tồn tại không
        EmployeeDTO target = getById(obj.getId());
        if (target == null)
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);

        // 2. Thực thi cập nhật (Tối ưu hóa Transaction)
        try (Connection conn = LegacyConnectionBridge.getInstance().getConnectionFactory().newConnection()) {
            // Vì Hoàng đang làm module điều chuyển, mình khuyên nên giữ Transaction
            conn.setAutoCommit(false);

            try {
                // Bước A: Cập nhật thông tin công việc trong bảng employee
                if (!EmployeeRepository.getInstance().updateJobInfo(conn, obj)) {
                    throw new Exception("UPDATE_JOB_FAIL");
                }

                conn.commit();
                return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.EMPLOYEE_JOB_UPDATE_SUCCESS);
            } catch (Exception e) {
                conn.rollback();
                System.err.println("Lỗi Transaction: " + e.getMessage());
                return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("employee-service.update.failed") + e.getMessage());
            }
        } catch (Exception e) {
            System.err.println("Lỗi kết nối DB: " + e.getMessage());
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }
    }

    public BUSResult updateAccountStatus(int employeeId, int accountStatusId) {
        // 1. Validate & Security
        if (employeeId <= 0 || accountStatusId <= 0) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }

        SessionManagerService session = SessionManagerService.getInstance();
        if (employeeId == 1)
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.EMPLOYEE_CANNOT_UPDATE_SYSTEM);
        if (employeeId == session.employeeLoginId())
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.EMPLOYEE_CANNOT_UPDATE_SELF);

        EmployeeDTO target = getById(employeeId);
        if (target == null)
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);

        // if (session.employeeRoleId() != 1) {
        // boolean isTargetAdmin =
        // PermissionService.getInstance().isRoleHavePermission(target.getRoleId(),
        // PermissionKey.EMPLOYEE_ACCOUNT_UPDATE_STATUS);
        // if (isTargetAdmin)
        // return new BUSResult(BUSOperationResult.FAIL,
        // AppMessages.EMPLOYEE_ERROR_UPDATE_SAME_AUTHORITY);
        // }

        if (!StatusService.getInstance().isValidStatusIdForType(StatusType.ACCOUNT, accountStatusId)) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.STATUS_IDForType_INVALID);
        }

        // 2. Kiểm tra Account có tồn tại và Status có thay đổi không
        Integer accId = target.getAccountId();
        if (accId == null || accId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);

        AccountDTO currentAcc = AccountService.getInstance().getById(accId);
        if (currentAcc == null)
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);

        if (currentAcc.getStatusId() == accountStatusId) {
            return new BUSResult(BUSOperationResult.NO_CHANGES);
        }

        // 3. Execute Transaction - Cập nhật status + ép relogin
        try (Connection conn = LegacyConnectionBridge.getInstance().getConnectionFactory().newConnection()) {
            conn.setAutoCommit(false);
            try {
                // A. Cập nhật status_id thực tế vào account table
                if (!AccountService.getInstance().updateAccountStatus(accId, accountStatusId)) {
                    throw new Exception("UPDATE_STATUS_FAIL");
                }

                // B. Kiểm tra nếu update sang LOCKED status thì khóa luôn
                int lockedId = StatusService.getInstance()
                        .getByTypeAndStatusName(StatusType.ACCOUNT, Status.Account.LOCKED).getId();
                boolean isLockedStatus = (accountStatusId == lockedId);

                // C. Ép relogin + set require_relogin flag
                AccountService.getInstance().forceLogoutAndSecurityUpdate(conn, accId, isLockedStatus);

                conn.commit();
                return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.EMPLOYEE_ACCOUNT_UPDATE_STATUS_SUCCESS);
            } catch (Exception e) {
                conn.rollback();
                throw e;
            }
        } catch (Exception e) {
            System.err.println("Lỗi updateAccountStatus: " + e.getMessage());
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }
    }

    public BUSResult updateAccountRoleAndStatus(int employeeId, int roleId, int accountStatusId) {
        // 1. Validate & Security
        if (employeeId <= 0 || roleId <= 0 || accountStatusId <= 0) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }

        SessionManagerService session = SessionManagerService.getInstance();
        if (employeeId == 1)
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.EMPLOYEE_CANNOT_UPDATE_SYSTEM);
        if (employeeId == session.employeeLoginId())
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.EMPLOYEE_CANNOT_UPDATE_SELF);

        EmployeeDTO target = getById(employeeId);
        if (target == null)
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);

        if (!StatusService.getInstance().isValidStatusIdForType(StatusType.ACCOUNT, accountStatusId)) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.STATUS_IDForType_INVALID);
        }

        // Validate role exists
        RoleDTO role = RoleService.getInstance().getById(roleId);
        if (role == null) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.text("employee-service.role.not-found"));
        }

        // 2. Kiểm tra Account có tồn tại
        Integer accId = target.getAccountId();
        if (accId == null || accId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);

        AccountDTO currentAcc = AccountService.getInstance().getById(accId);
        if (currentAcc == null)
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);

        // Check if no changes
        if (currentAcc.getRoleId() == roleId && currentAcc.getStatusId() == accountStatusId) {
            return new BUSResult(BUSOperationResult.NO_CHANGES);
        }

        // 3. Execute Transaction - Cập nhật role + status + ép relogin
        try (Connection conn = LegacyConnectionBridge.getInstance().getConnectionFactory().newConnection()) {
            conn.setAutoCommit(false);
            try {
                // A. Cập nhật role_id và status_id vào account table
                if (!AccountService.getInstance().updateAccountRoleAndStatus(accId, roleId, accountStatusId)) {
                    throw new Exception("UPDATE_ROLE_STATUS_FAIL");
                }

                // B. Kiểm tra nếu update sang LOCKED status thì khóa luôn
                int lockedId = StatusService.getInstance()
                        .getByTypeAndStatusName(StatusType.ACCOUNT, Status.Account.LOCKED).getId();
                boolean isLockedStatus = (accountStatusId == lockedId);

                // C. Ép relogin + set require_relogin flag
                AccountService.getInstance().forceLogoutAndSecurityUpdate(conn, accId, isLockedStatus);

                conn.commit();
                return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.text("employee-service.account-role-status.update.success"));
            } catch (Exception e) {
                conn.rollback();
                throw e;
            }
        } catch (Exception e) {
            System.err.println("Lỗi updateAccountRoleAndStatus: " + e.getMessage());
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }
    }

    public BUSResult resetAccountPassword(int employeeId) {
        // 1. Validate & Security
        if (employeeId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        SessionManagerService session = SessionManagerService.getInstance();
        if (employeeId == 1)
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.EMPLOYEE_CANNOT_UPDATE_SYSTEM);
        if (employeeId == session.employeeLoginId())
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.EMPLOYEE_CANNOT_UPDATE_SELF);

        EmployeeDTO existing = getById(employeeId);
        if (existing == null)
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);

        Integer accId = existing.getAccountId();
        if (accId == null || accId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.INVALID_DATA);

        // 2. Execute Transaction - Reset password + ép relogin
        try (Connection conn = LegacyConnectionBridge.getInstance().getConnectionFactory().newConnection()) {
            conn.setAutoCommit(false);
            try {
                AccountDTO acc = AccountService.getInstance().getById(accId);
                if (acc == null)
                    throw new Exception("ACCOUNT_NOT_FOUND");

                // A. Reset password (hash + update DB)
                if (!AccountService.getInstance().resetPassword(acc.getUsername())) {
                    throw new Exception("RESET_PASSWORD_FAIL");
                }

                // B. Ép relogin + set require_relogin flag
                AccountService.getInstance().forceLogoutAndSecurityUpdate(conn, accId, false);

                conn.commit();
                return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.EMPLOYEE_ACCOUNT_RESET_PASSWORD_SUCCESS);
            } catch (Exception e) {
                conn.rollback();
                throw e;
            }
        } catch (Exception e) {
            System.err.println("Lỗi resetAccountPassword: " + e.getMessage());
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }
    }

    // ==================== 4 NEW GETTER METHODS (per tab) ====================
    public BUSResult getPersonalInfo(int employeeId) {
        if (employeeId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        EmployeePersonalInfoDTO data = EmployeeRepository.getInstance().getPersonalInfo(employeeId);

        if (data == null) {
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);
        }
        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.EMPLOYEE_PERSONAL_INFO_LOAD_SUCCESS, data);
    }

    public BUSResult getAccountInfo(int employeeId) {
        if (employeeId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        EmployeeAccountInfoDTO data = EmployeeRepository.getInstance().getAccountInfo(employeeId);

        if (data == null) {
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);
        }
        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.EMPLOYEE_ACCOUNT_INFO_LOAD_SUCCESS, data);
    }

    public BUSResult getJobInfo(int employeeId) {
        if (employeeId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        EmployeeJobInfoDTO data = EmployeeRepository.getInstance().getJobInfo(employeeId);

        if (data == null) {
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);
        }
        // Ensure positionName is included in the result
        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.EMPLOYEE_JOB_INFO_LOAD_SUCCESS, data);
    }

    // ==================== BUNDLE METHODS (Composite Data) ====================

    /**
     * Lấy toàn bộ dữ liệu cho Tab 1: Hồ sơ nhân viên
     * Bundle: PersonalInfo + JobInfo
     * Giảm số lần gọi BUS từ 3 xuống 1
     * 
     * @param employeeId ID của employee
     * @return BUSResult chứa EmployeePersonalInfoBundle hoặc error
     */
    public BUSResult getPersonalInfoComplete(int employeeId) {
        if (employeeId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);

        try {
            EmployeePersonalInfoDTO personalInfo = EmployeeRepository.getInstance().getPersonalInfo(employeeId);
            EmployeeJobInfoDTO jobInfo = EmployeeRepository.getInstance().getJobInfo(employeeId);

            if (personalInfo == null || jobInfo == null) {
                return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND);
            }

            EmployeePersonalInfoBundle bundle = EmployeePersonalInfoBundle.builder()
                    .personalInfo(personalInfo)
                    .jobInfo(jobInfo)
                    .build();

            return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.EMPLOYEE_PERSONAL_INFO_LOAD_SUCCESS, bundle);
        } catch (Exception e) {
            return new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.DB_ERROR);
        }
    }

    public int countByRoleId(int roleId) {
        return EmployeeRepository.getInstance().countByRoleId(roleId);
    }

    /**
     * Get EmployeeDetailDTO - tất cả thông tin cần thiết với 1 query
     * Thay thế cho EmployeeViewProvider
     * 
     * @param employeeId ID của employee
     * @return EmployeeDetailDTO hoặc null nếu không tìm thấy
     */
    public EmployeeDetailDTO getDetailById(int employeeId) {
        if (employeeId <= 0) {
            log.debug("Invalid employeeId: {}", employeeId);
            return null;
        }
        log.debug("Fetching employee detail for ID: {}", employeeId);
        EmployeeDetailDTO result = EmployeeRepository.getInstance().getDetailById(employeeId);
        log.debug("Employee detail result: {}", result);
        return result;
    }

    /**
     * Get all employees with ACTIVE status
     */
    public ArrayList<EmployeeDTO> getActiveEmployees() {
        StatusDTO activeStatus = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.EMPLOYEE, Status.Employee.ACTIVE);
        if (activeStatus == null) {
            return new ArrayList<>();
        }
        return EmployeeRepository.getInstance().getByStatusId(activeStatus.getId());
    }

    /**
     * Lấy danh sách nhân viên cho Export Excel
     */
    public ArrayList<EmployeeExcelDTO> getAllEmployeesForExcel() {
        return EmployeeRepository.getInstance().getAllEmployeesForExcel();
    }

    /**
     * Validate imported employee data from Excel
     * Check:
     * 1. Duplicate username trong Excel
     * 2. Duplicate email trong Excel
     * 3. Username đã tồn tại trong DB
     * 4. Email đã tồn tại trong DB
     * 
     * @param importDataList List of imported employee data from Excel
     * @return Same list with isValid flag and errorMessage set for invalid records
     */
    public List<ImportEmployeeExcelDTO> validateImportData(List<ImportEmployeeExcelDTO> importDataList) {
        if (importDataList == null || importDataList.isEmpty()) {
            return importDataList;
        }

        // Track seen usernames and emails to check for duplicates within Excel
        Map<String, Integer> usernameMap = new HashMap<>(); // username -> rowNumber of first occurrence
        Map<String, Integer> emailMap = new HashMap<>(); // email -> rowNumber of first occurrence

        Set<String> existingUsernames = existingImportUsernames(importDataList);

        // Get all existing roles to check against DB
        RoleService roleService = RoleService.getInstance();
        Set<Integer> existingRoleIds = new HashSet<>();
        if (roleService != null) {
            ArrayList<RoleDTO> existingRoles = roleService.getAll();
            if (existingRoles != null) {
                for (RoleDTO role : existingRoles) {
                    existingRoleIds.add(role.getId());
                }
            }
        }

        // Validate each record
        for (ImportEmployeeExcelDTO item : importDataList) {
            StringBuilder errorMessages = new StringBuilder();

            // Check 1: Validate username (required)
            if (item.getUsername() == null || item.getUsername().trim().isEmpty()) {
                errorMessages.append(AppMessages.text("ui.employee.account.username.in"));
            } else {
                String usernameLower = item.getUsername().trim().toLowerCase(java.util.Locale.ROOT);

                // Check if username already exists in DB
                if (existingUsernames.contains(usernameLower)) {
                    errorMessages.append(AppMessages.text("ui.employee.account")).append(item.getUsername())
                            .append(AppMessages.text("ui.employee.completed.load.in"));
                }

                // Check if username is duplicate within Excel
                if (usernameMap.containsKey(usernameLower)) {
                    int firstRow = usernameMap.get(usernameLower);
                    errorMessages.append(AppMessages.text("ui.employee.account")).append(item.getUsername())
                            .append(AppMessages.text("ui.employee.duplicate.export.row")).append(firstRow).append("). ");
                } else {
                    usernameMap.put(usernameLower, item.getRowNumber());
                }
            }

            // Check 2: Validate email (required)
            if (item.getEmail() == null || item.getEmail().trim().isEmpty()) {
                errorMessages.append(AppMessages.text("ui.employee.email.in"));
            } else {
                String emailLower = item.getEmail().toLowerCase();

                // Check if email is duplicate within Excel
                if (emailMap.containsKey(emailLower)) {
                    int firstRow = emailMap.get(emailLower);
                    errorMessages.append("Email '").append(item.getEmail())
                            .append(AppMessages.text("ui.employee.duplicate.export.row")).append(firstRow).append("). ");
                } else {
                    emailMap.put(emailLower, item.getRowNumber());
                }
            }

            // Check 3: Other required fields
            if (item.getFirstName() == null || item.getFirstName().trim().isEmpty()) {
                errorMessages.append(AppMessages.text("ui.employee.middle.name.in"));
            }
            if (item.getLastName() == null || item.getLastName().trim().isEmpty()) {
                errorMessages.append(AppMessages.text("ui.employee.name.in"));
            }
            if (item.getDepartmentId() == null || item.getDepartmentId() <= 0) {
                errorMessages.append(AppMessages.text("ui.employee.code.department.invalid"));
            }
            if (item.getPositionId() == null || item.getPositionId() <= 0) {
                errorMessages.append(AppMessages.text("ui.employee.code.invalid"));
            }

            // Check 4: Validate roleId (required)
            if (item.getRoleId() == null || item.getRoleId() <= 0) {
                errorMessages.append(AppMessages.text("ui.employee.code.role.invalid"));
            } else if (!existingRoleIds.contains(item.getRoleId())) {
                errorMessages.append(AppMessages.text("ui.employee.code.role")).append(item.getRoleId())
                        .append(AppMessages.text("ui.employee.no.load.in"));
            }

            // Set validation status
            if (errorMessages.length() > 0) {
                item.setValid(false);
                item.setErrorMessage(errorMessages.toString().trim());
            } else {
                item.setValid(true);
                item.setErrorMessage(null);
            }
        }

        return importDataList;
    }

    /**
     * Insert batch employees from Excel import
     * Tạo batch nhân viên từ dữ liệu import Excel
     * Flow: Validate tất cả → Gom lại insert 1 lượt (không insert từng cái)
     *
     * @param importDataList List of ImportEmployeeExcelDTO with valid data
     * @param importService  ExcelImportService to convert DTO
     * @return BUSResult with success/failure status and message
     */
    private Set<String> existingImportUsernames(List<ImportEmployeeExcelDTO> rows) {
        Set<String> usernames = new HashSet<>();
        for (ImportEmployeeExcelDTO row : rows) {
            if (row.getUsername() != null && !row.getUsername().isBlank()) {
                usernames.add(row.getUsername().trim().toLowerCase(java.util.Locale.ROOT));
            }
        }
        return JdbcBatch.lookupStrings("account/find-existing-usernames.sql", usernames);
    }

    public BUSResult insertFullEmployeeBatch(List<ImportEmployeeExcelDTO> importDataList,
            ExcelImportService importService) {
        // Validate parameters
        if (importDataList == null || importDataList.isEmpty()) {
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS);
        }
        int employeeActiveStatusId = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.EMPLOYEE, Status.Employee.ACTIVE).getId();
        Connection conn = null;
        BUSResult finalResult = null;
        List<AccountDTO> accountsToInsert = new ArrayList<>();
        List<EmployeeDTO> employeesToInsert = new ArrayList<>();
        StringBuilder errorMessages = new StringBuilder();

        try {
            Set<String> existingUsernames = existingImportUsernames(importDataList);
            Set<String> acceptedUsernames = new HashSet<>();
            for (ImportEmployeeExcelDTO importDTO : importDataList) {
                if (!importDTO.isValid()) {
                    errorMessages.append(AppMessages.text("ui.customerworkbook.row")).append(importDTO.getRowNumber())
                            .append(AppMessages.text("ui.employee.data.invalid"));
                    continue;
                }

                try {
                    // Convert to EmployeeDTO
                    EmployeeDTO employeeDTO = importService.mapToDTO(importDTO);

                    // Set default insurance codes if empty (avoid null/empty strings)
                    if (employeeDTO.getHealthInsCode() == null || employeeDTO.getHealthInsCode().trim().isEmpty())
                        employeeDTO.setHealthInsCode("0");
                    if (employeeDTO.getSocialInsCode() == null || employeeDTO.getSocialInsCode().trim().isEmpty())
                        employeeDTO.setSocialInsCode("0");
                    if (employeeDTO.getUnemploymentInsCode() == null
                            || employeeDTO.getUnemploymentInsCode().trim().isEmpty())
                        employeeDTO.setUnemploymentInsCode("0");
                    employeeDTO.setStatusId(employeeActiveStatusId);
                    // Validate employee data
                    if (!isValidEmployeeInputForInsert(employeeDTO)) {
                        errorMessages.append(AppMessages.text("ui.customerworkbook.row")).append(importDTO.getRowNumber())
                                .append(AppMessages.text("ui.employee.data.employee.invalid"));
                        continue;
                    }

                    // Create AccountDTO
                    int activeAccountStatusId = StatusService.getInstance()
                            .getByTypeAndStatusName(StatusType.ACCOUNT, Status.Account.ACTIVE).getId();

                    int roleId = importDTO.getRoleId();
                    if (roleId == 1 && SessionManagerService.getInstance().employeeRoleId() != 1) {
                        errorMessages.append(AppMessages.text("ui.customerworkbook.row")).append(importDTO.getRowNumber())
                                .append(": ").append(AppMessages.UNAUTHORIZED).append("\n");
                        continue;
                    }
                    AccountDTO accountDTO = new AccountDTO(
                            -1, importDTO.getUsername(), null, activeAccountStatusId, roleId);

                    // Check if account username already exists
                    String username = accountDTO.getUsername().trim().toLowerCase(java.util.Locale.ROOT);
                    if (existingUsernames.contains(username) || !acceptedUsernames.add(username)) {
                        errorMessages.append(AppMessages.text("ui.customerworkbook.row")).append(importDTO.getRowNumber())
                                .append(AppMessages.text("ui.employee.username.completed.load"));
                        continue;
                    }

                    // If all validations pass, add to batch lists
                    accountDTO.setUsername(username);
                    accountDTO.setPassword(com.legoshop.security.PasswordUtils.getInstance().hashPassword("123456"));
                    accountsToInsert.add(accountDTO);
                    employeesToInsert.add(employeeDTO);

                } catch (Exception e) {
                    errorMessages.append(AppMessages.text("ui.customerworkbook.row")).append(importDTO.getRowNumber())
                            .append(": ").append(e.getMessage()).append(" ");
                }
            }

            // ========== STEP 2: IF VALIDATION ERRORS ONLY, RETURN EARLY ==========
            if (accountsToInsert.isEmpty()) {
                return new BUSResult(BUSOperationResult.FAIL,
                        AppMessages.text("employee-service.import.no-valid-data") + errorMessages.toString());
            }

            // ========== STEP 3: INSERT ALL AT ONCE ==========
            conn = LegacyConnectionBridge.getInstance().getConnectionFactory().newConnection();
            conn.setAutoCommit(false);

            try {
                // Call DAL batch insert method - insert all accounts + employees in 1 shot
                int successCount = AccountRepository.getInstance().insertBatchAccountsAndEmployees(
                        conn, accountsToInsert, employeesToInsert);

                if (successCount > 0) {
                    conn.commit();
                    String message = AppMessages.text("employee-service.import.success") + successCount + "/" + importDataList.size() + AppMessages.text("ui.employee.employee");
                    if (errorMessages.length() > 0) {
                        message += AppMessages.text("ui.employee.error") + errorMessages.toString();
                    }
                    finalResult = new BUSResult(BUSOperationResult.SUCCESS, message);
                } else {
                    conn.rollback();
                    finalResult = new BUSResult(BUSOperationResult.FAIL,
                            AppMessages.text("employee-service.import.failed") + errorMessages.toString());
                }

            } catch (Exception e) {
                conn.rollback();
                finalResult = new BUSResult(BUSOperationResult.FAIL, AppMessages.text("employee-service.batch-insert.failed") + e.getMessage());
            }

        } catch (Exception e) {
            // Rollback on any error
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ex) {
                    log.error("Operation failed", ex);
                }
            }
            finalResult = new BUSResult(BUSOperationResult.DB_ERROR, AppMessages.text("employee-service.import.error") + e.getMessage());
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException e) {
                    log.error("Operation failed", e);
                }
            }
        }

        return finalResult;
    }
}
