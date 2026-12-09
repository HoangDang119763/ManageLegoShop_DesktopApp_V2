package com.legoshop.enums;

public enum PermissionKey {
    EMPLOYEE_LIST_VIEW,
    // Tab 1: Thông tin cá nhân
    EMPLOYEE_PERSONAL_VIEW,
    EMPLOYEE_PERSONAL_UPDATE,

    // Tab 2: Đơn vị công tác
    EMPLOYEE_JOB_VIEW,
    EMPLOYEE_JOB_UPDATE,

    // Tab 3: Tài khoản hệ thống (Chuyển từ ACCOUNT qua đây)
    EMPLOYEE_ACCOUNT_VIEW,
    // Quyền quản trị mật khẩu (Dùng để hiện nút Reset mật khẩu cho nhân viên khác)
    EMPLOYEE_ACCOUNT_RESET_PASSWORD,
    // Quyền quản trị trạng thái (Khóa/Mở khóa tài khoản nhân viên)
    EMPLOYEE_ACCOUNT_UPDATE_STATUS,

    // Quyền thao tác danh sách
    EMPLOYEE_INSERT,
    EMPLOYEE_DELETE,

    // === 👥 MODULE KHÁCH HÀNG ===
    CUSTOMER_LIST_VIEW, CUSTOMER_INSERT, CUSTOMER_UPDATE, CUSTOMER_DELETE,

    // === 📦 MODULE SẢN PHẨM ===
    PRODUCT_LIST_VIEW, PRODUCT_INSERT, PRODUCT_UPDATE, PRODUCT_DELETE,

    // === 🏭 MODULE NHÀ CUNG CẤP ===
    SUPPLIER_LIST_VIEW, SUPPLIER_INSERT, SUPPLIER_UPDATE, SUPPLIER_DELETE,

    // === 💰 MODULE GIAO DỊCH ===
    INVOICE_LIST_VIEW, INVOICE_INSERT,
    IMPORT_LIST_VIEW, IMPORT_INSERT, IMPORT_APPROVE,

    // === 📑 MODULE DANH MỤC & KHUYẾN MÃI ===
    CATEGORY_LIST_VIEW, CATEGORY_INSERT, CATEGORY_UPDATE, CATEGORY_DELETE,
    DISCOUNT_LIST_VIEW, DISCOUNT_INSERT, DISCOUNT_UPDATE, DISCOUNT_DELETE,

    // === ⚙️ HỆ THỐNG (Chỉ còn lại Role và Permission) ===
    ROLE_LIST_VIEW, ROLE_INSERT, ROLE_UPDATE, ROLE_DELETE,
    PERMISSION_LIST_VIEW, PERMISSION_UPDATE,

    // === 📊 THỐNG KÊ ===
    STATISTICS_VIEW;
}
