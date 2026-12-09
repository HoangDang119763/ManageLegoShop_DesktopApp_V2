package com.legoshop.enums;

public class Status {
    // Enum cho Nhân viên
    public enum Employee {
        ACTIVE, INACTIVE, ON_LEAVE
    }

    // Enum cho Tài khoản
    public enum Account {
        ACTIVE, LOCKED
    }

    // Enum cho Sản phẩm
    public enum Product {
        ACTIVE, SUSPENDED, INACTIVE
    }

    // Enum cho Thể loại
    public enum Category {
        ACTIVE, INACTIVE
    }

    // Enum cho Nhà cung cấp
    public enum Supplier {
        ACTIVE, INACTIVE
    }

    // Enum cho Khách hàng
    public enum Customer {
        ACTIVE, INACTIVE
    }

    // Enum cho Hóa đơn
    public enum Invoice {
        COMPLETED, CANCELED
    }

    // Enum cho Phiếu nhập
    public enum Import {
        COMPLETED, DRAFT, INCOMPLETED
    }

    // Enum cho Loại nghỉ phép
    // Enum cho Trạng thái Đơn nghỉ phép
    // Enum cho Mức độ của báo cáo
    // Enum cho Danh mục báo cáo
    // Enum cho mức độ phạt
    // Enum cho Trạng thái Phạt

    // Enum cho Phòng ban
    public enum Department {
        ACTIVE, INACTIVE
    }

    // Enum cho Lịch công tác
}
