package com.legoshop.util;

/**
 * Lớp AppMessages quản lý tập trung tất cả các thông báo (message) của ứng
 * dụng.
 * Mục đích: Tránh hardcode string ở nhiều nơi, dễ bảo trì và sửa chữa.
 * Tất cả messages được tổ chức theo từng module/chức năng để dễ quản lý.
 */
public final class AppMessages {
    private static final java.util.ResourceBundle BUNDLE =
            java.util.ResourceBundle.getBundle("i18n.messages", java.util.Locale.ROOT);

    private AppMessages() {
    }

    public static String text(String key) {
        return BUNDLE.getString(key);
    }

    public static java.util.ResourceBundle bundle() {
        return BUNDLE;
    }

    // ==================== MODULE THÔNG TIN CÁ NHÂN NHÂN VIÊN (EMPLOYEE INFO)
    // ====================
    public static final String EMPLOYEE_NOT_FOUND = text("employee.not.found");
    public static final String EMPLOYEE_DETAIL_LOAD_ERROR = text("employee.detail.load.error");
    public static final String EMPLOYEE_PERSONAL_UPDATE_SUCCESS = text("employee.personal.update.success");
    public static final String EMPLOYEE_PERSONAL_UPDATE_ERROR = text("employee.personal.update.error");
    public static final String EMPLOYEE_JOB_UPDATE_SUCCESS = text("employee.job.update.success");
    public static final String EMPLOYEE_ACCOUNT_UPDATE_STATUS_SUCCESS = text("employee.account.update.status.success");
    public static final String EMPLOYEE_ACCOUNT_RESET_PASSWORD_SUCCESS = text("employee.account.reset.password.success");
    public static final String EMPLOYEE_PERSONAL_INFO_LOAD_SUCCESS = text("employee.personal.info.load.success");
    public static final String EMPLOYEE_ACCOUNT_INFO_LOAD_SUCCESS = text("employee.account.info.load.success");
    public static final String EMPLOYEE_JOB_INFO_LOAD_SUCCESS = text("employee.job.info.load.success");
    // ==================== MODULE BÁN HÀNG - CHI TIẾT HÓA ĐƠN ====================
    /**
     * Các thông báo liên quan đến quá trình bán hàng và quản lý hóa đơn
     */
    public static final String INVOICE_DETAIL_QUANTITY_EMPTY = text("invoice.detail.quantity.empty");
    public static final String INVOICE_DETAIL_QUANTITY_MIN = text("invoice.detail.quantity.min");
    public static final String INVOICE_DETAIL_QUANTITY_EXCEED = text("invoice.detail.quantity.exceed");
    public static final String INVOICE_DETAIL_QUANTITY_INVALID = text("invoice.detail.quantity.invalid");
    public static final String INVOICE_DETAIL_LOAD_SUCCESS = text("invoice.detail.load.success");
    // ==================== MODULE NHẬP HÀNG ====================
    /**
     * Các thông báo liên quan đến quá trình nhập hàng và quản lý hóa đơn nhập
     */
    public static final String IMPORT_SUPPLIER_REQUIRED = text("import.supplier.required");
    public static final String IMPORT_SUPPLIER_ADD_SUCCESS = text("import.supplier.add.success");
    public static final String IMPORT_DETAIL_LOAD_SUCCESS = text("import.detail.load.success");
    // ==================== MODULE NHÂN VIÊN (EMPLOYEE) ====================
    /**
     * Các thông báo liên quan đến quản lý thông tin nhân viên
     */
    public static final String EMPLOYEE_REFRESH_SUCCESS = text("employee.refresh.success");
    public static final String EMPLOYEE_ADD_SUCCESS = text("employee.add.success");
    public static final String EMPLOYEE_DELETE_SUCCESS = text("employee.delete.success");
    public static final String EMPLOYEE_NO_SELECTION = text("employee.no.selection");
    public static final String EMPLOYEE_UPDATE_SUCCESS = text("employee.update.success");
    public static final String EMPLOYEE_CANNOT_DELETE_SYSTEM = text("employee.cannot.delete.system");
    public static final String EMPLOYEE_CANNOT_DELETE_SELF = text("employee.cannot.delete.self");
    public static final String EMPLOYEE_CANNOT_UPDATE_SYSTEM = text("employee.cannot.update.system");
    public static final String EMPLOYEE_CANNOT_UPDATE_SELF = text("employee.cannot.update.self");
    public static final String EMPLOYEE_ADD_DEPARTMENT_INVALID = text("employee.add.department.invalid");
    public static final String EMPLOYEE_ERROR_DELETE_SAME_AUTHORITY = text("employee.error.delete.same.authority");
    public static final String EMPLOYEE_ERROR_UPDATE_SAME_AUTHORITY = text("employee.error.update.same.authority");
    public static final String EMPLOYEE_DELETE_CONFIRM = text("employee.delete.confirm");
    // ==================== MODULE KHÁCH HÀNG (CUSTOMER) ====================
    /**
     * Các thông báo liên quan đến quản lý thông tin khách hàng
     */
    public static final String CUSTOMER_ADD_SUCCESS = text("customer.add.success");
    public static final String CUSTOMER_ADD_DUPLICATE = text("customer.add.duplicate");
    public static final String CUSTOMER_DELETE_SUCCESS = text("customer.delete.success");
    public static final String CUSTOMER_CANNOT_DELETE_SYSTEM = text("customer.cannot.delete.system");
    public static final String CUSTOMER_DELETE_CONFIRM = text("customer.delete.confirm");
    public static final String CUSTOMER_NO_SELECTION = text("customer.no.selection");
    public static final String CUSTOMER_UPDATE_DUPLICATE = text("customer.update.duplicate");
    public static final String CUSTOMER_UPDATE_SUCCESS = text("customer.update.success");

    // ==================== MODULE SẢN PHẨM (PRODUCT) ====================
    /**
     * Các thông báo liên quan đến quản lý sản phẩm và kho hàng
     */
    public static final String PRODUCT_ADD_CATEGORY_INVALID = text("product.add.category.invalid");
    public static final String PRODUCT_ADD_SUCCESS = text("product.add.success");
    public static final String PRODUCT_ADD_DUPLICATE = text("product.add.duplicate");
    public static final String PRODUCT_NO_SELECTION = text("product.no.selection");
    public static final String PRODUCT_DELETE_WITH_STOCK = text("product.delete.with.stock");
    public static final String PRODUCT_DELETE_CONFIRM = text("product.delete.confirm");
    public static final String PRODUCT_DELETE_SUCCESS = text("product.delete.success");
    public static final String PRODUCT_UPDATE_SUCCESS = text("product.update.success");
    public static final String PRODUCT_UPDATE_DUPLICATE = text("product.update.duplicate");
    public static final String PRODUCT_IMAGE_RESET_SUCCESS = text("product.image.reset.success");
    public static final String PRODUCT_IMAGE_RESET_CONFIRM = text("product.image.reset.confirm");

    // ==================== MODULE NHÀ CUNG CẤP (SUPPLIER) ====================
    /**
     * Các thông báo liên quan đến quản lý nhà cung cấp
     */
    public static final String SUPPLIER_NO_SELECTION = text("supplier.no.selection");
    public static final String SUPPLIER_DELETE_CONFIRM = text("supplier.delete.confirm");
    public static final String SUPPLIER_ADD_SUCCESS = text("supplier.add.success");
    public static final String SUPPLIER_ADD_DUPLICATE = text("supplier.add.duplicate");
    public static final String SUPPLIER_UPDATE_DUPLICATE = text("supplier.update.duplicate");
    public static final String SUPPLIER_UPDATE_SUCCESS = text("supplier.update.success");
    // ==================== MODULE LOẠI SẢN PHẨM (CATEGORY) ====================
    /**
     * Các thông báo liên quan đến quản lý danh mục/loại sản phẩm
     */
    public static final String CATEGORY_ADD_DUPLICATE = text("category.add.duplicate");
    public static final String CATEGORY_ADD_SUCCESS = text("category.add.success");
    public static final String CATEGORY_CANNOT_DELETE_SYSTEM = text("category.cannot.delete.system");
    public static final String CATEGORY_DELETE_SUCCESS = text("category.delete.success");
    public static final String CATEGORY_UPDATE_SUCCESS = text("category.update.success");
    public static final String CATEGORY_CANNOT_UPDATE_SYSTEM = text("category.cannot.update.system");
    public static final String CATEGORY_UPDATE_DUPLICATE = text("category.update.duplicate");
    public static final String CATEGORY_DELETE_CONFIRM = text("category.delete.confirm");
    public static final String CATEGORY_NO_SELECTION = text("category.no.selection");
    public static final String CATEGORY_DELETED_WARNING = text("category.deleted.warning");

    // ==================== MODULE PHÒNG BAN (DEPARTMENT) ====================
    /**
     * Các thông báo liên quan đến quản lý phòng ban
     */
    public static final String DEPARTMENT_DELETED_WARNING = text("department.deleted.warning");

    // ==================== MODULE CHIẾT KHẤU (DISCOUNT) ====================
    /**
     * Các thông báo liên quan đến quản lý chiết khấu và khuyến mãi
     */
    // Placeholder cho các messages về discount
    public static final String DISCOUNT_ADD_DUPLICATE = text("discount.add.duplicate");
    public static final String DISCOUNT_DETAIL_LOAD_SUCCESS = text("discount.detail.load.success");
    public static final String DISCOUNT_ADD_SUCCESS = text("discount.add.success");
    public static final String DISCOUNT_UPDATE_SUCCESS = text("discount.update.success");
    public static final String DISCOUNT_DELETE_SUCCESS = text("discount.delete.success");
    public static final String DISCOUNT_IN_USED = text("discount.in.used");
    public static final String DISCOUNT_LOCK_START_DATE = text("discount.lock.start.date");
    public static final String DISCOUNT_ADD_DETAIL_SUCCESS = text("discount.add.detail.success");
    public static final String DISCOUNT_UPDATE_DETAIL_SUCCESS = text("discount.update.detail.success");
    public static final String DISCOUNT_DELETE_DETAIL_SUCCESS = text("discount.delete.detail.success");
    public static final String DISCOUNT_LOCK_OUTDATE = text("discount.lock.outdate");
    public static final String DISCOUNT_NO_SELECTION = text("discount.no.selection");
    public static final String DISCOUNT_DETAIL_NO_SELECTION = text("discount.detail.no.selection");
    public static final String DISCOUNT_DELETE_CONFIRM = text("discount.delete.confirm");
    // ==================== MODULE PHÂN QUYỀN (ROLE & PERMISSION)
    // ====================
    /**
     * Các thông báo liên quan đến quản lý vai trò và quyền hạn
     */
    // Placeholder cho các messages về role và permission

    // ==================== MODULE TÀI KHOẢN (ACCOUNT) ====================
    /**
     * Các thông báo liên quan đến quản lý tài khoản người dùng
     */
    public static final String ACCOUNT_PASSWORD_CHANGE_SUCCESS = text("account.password.change.success");
    public static final String ACCOUNT_DELETE_SUCCESS = text("account.delete.success");
    public static final String ACCOUNT_UPDATE_SUCCESS = text("account.update.success");
    public static final String ACCOUNT_RESET_PASSWORD_SUCCESS = text("account.reset.password.success");
    public static final String ACCOUNT_OLD_PASSWORD_WRONG = text("account.old.password.wrong");
    public static final String ACCOUNT_CANNOT_DELETE_SYSTEM = text("account.cannot.delete.system");
    public static final String ACCOUNT_CANNOT_DELETE_SELF = text("account.cannot.delete.self");
    public static final String ACCOUNT_USERNAME_DUPLICATE = text("account.username.duplicate");
    public static final String ACCOUNT_ADD_SUCCESS = text("account.add.success");
    public static final String ACCOUNT_NOT_FOUND = text("account.not.found");
    public static final String LOGIN_SUCCESS = text("login.success");
    public static final String LOGIN_EMPTY_CREDENTIALS = text("login.empty.credentials");
    public static final String LOGIN_INVALID_CREDENTIALS = text("login.invalid.credentials");
    public static final String LOGIN_ACCOUNT_LOCKED = text("login.account.locked");
    public static final String LOGOUT_CONFIRM = text("logout.confirm");
    public static final String LOGOUT_SUCCESS = text("logout.success");
    // Placeholder cho các messages về account

    // ==================== MODULE THỐNG KÊ (STATISTIC) ====================
    /**
     * Các thông báo liên quan đến báo cáo và thống kê
     */
    // Placeholder cho các messages về thống kê

    // ==================== MODULE TRẠNG THÁI (STATUS) ====================
    public static final String STATUS_IDForType_INVALID = text("status.idfortype.invalid");

    // ==================== CÁC THÔNG BÁO CHUNG (GENERAL) ====================
    /**
     * Các thông báo chung dùng cho nhiều module
     */
    public static final String DIALOG_TITLE = text("dialog.title");
    public static final String DIALOG_TITLE_CONFIRM = text("dialog.title.confirm");
    public static final String GENERAL_REFRESH_SUCCESS = text("general.refresh.success");
    public static final String DB_ERROR = text("db.error");
    public static final String UNKNOWN_ERROR = text("unknown.error");
    public static final String OPERATION_SUCCESS = text("operation.success");
    public static final String INVALID_DATA = text("invalid.data");
    public static final String INVALID_PARAMS = text("invalid.params");
    public static final String NOT_FOUND = text("not.found");
    public static final String UNAUTHORIZED = text("unauthorized");
    public static final String DATA_ALREADY_DELETED = text("data.already.deleted");
    public static final String FORCE_RELOGIN = text("force.relogin");
    public static final String REQUEST_RELOGIN = text("request.relogin");
}
