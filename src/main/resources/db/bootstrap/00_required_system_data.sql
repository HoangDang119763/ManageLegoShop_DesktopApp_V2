-- Idempotent mandatory system data required for the application to operate.
-- Safe to run on every startup: inserts ONLY missing system records without touching existing user data.
BEGIN;
SET CONSTRAINTS ALL DEFERRED;

-- 1. Required statuses (StatusType + Status enums)
INSERT INTO status (id, name, description, type) VALUES
    (1,  'Active',      'Đang làm việc',                  'EMPLOYEE'),
    (2,  'Inactive',    'Đã nghỉ việc',                   'EMPLOYEE'),
    (3,  'On_Leave',    'Đang nghỉ phép',                 'EMPLOYEE'),
    (4,  'Active',      'Được phép đăng nhập',            'ACCOUNT'),
    (5,  'Locked',      'Bị khóa (do sai pass/vi phạm)',  'ACCOUNT'),
    (6,  'Active',      'Đang kinh doanh',                'PRODUCT'),
    (7,  'Suspended',   'Ngừng kinh doanh',               'PRODUCT'),
    (8,  'Inactive',    'Vô hiệu',                        'PRODUCT'),
    (9,  'Active',      'Hoạt động',                      'CATEGORY'),
    (10, 'Inactive',    'Vô hiệu',                        'CATEGORY'),
    (11, 'Active',      'Hoạt động',                      'SUPPLIER'),
    (12, 'Inactive',    'Vô hiệu',                        'SUPPLIER'),
    (13, 'Active',      'Hoạt động',                      'CUSTOMER'),
    (14, 'Inactive',    'Ngưng tương tác',                'CUSTOMER'),
    (15, 'Completed',   'Hoàn thành',                     'INVOICE'),
    (16, 'Canceled',    'Hủy bỏ',                         'INVOICE'),
    (17, 'Completed',   'Hoàn thành',                     'IMPORT'),
    (18, 'Incompleted', 'Chưa hoàn thành',                'IMPORT'),
    (19, 'Draft',       'Nháp',                           'IMPORT'),
    (29, 'Active',      'Hoạt động',                      'DEPARTMENT'),
    (30, 'Inactive',    'Vô hiệu',                        'DEPARTMENT')
ON CONFLICT (id) DO NOTHING;

-- 2. Required RBAC modules
INSERT INTO module (id, name) VALUES
    (1,  'Nhân viên và tài khoản'),
    (2,  'Quản lý khách hàng'),
    (3,  'Quản lý sản phẩm'),
    (4,  'Quản lý nhà cung cấp'),
    (5,  'Quản lý bán hàng'),
    (6,  'Quản lý nhập hàng'),
    (7,  'Quản lý thể loại'),
    (8,  'Quản lý khuyến mãi'),
    (9,  'Quản lý chức vụ'),
    (10, 'Thống kê')
ON CONFLICT (id) DO NOTHING;

-- 3. Required RBAC permissions (exact match with PermissionKey enum)
INSERT INTO permission (id, name, permission_key, module_id) VALUES
    (1,  'Xem danh sách nhân viên',        'EMPLOYEE_LIST_VIEW',             1),
    (2,  'Xem hồ sơ cá nhân',              'EMPLOYEE_PERSONAL_VIEW',         1),
    (3,  'Cập nhật hồ sơ cá nhân',         'EMPLOYEE_PERSONAL_UPDATE',       1),
    (4,  'Xem vị trí công tác & lịch sử',  'EMPLOYEE_JOB_VIEW',              1),
    (5,  'Cập nhật vị trí công tác',       'EMPLOYEE_JOB_UPDATE',            1),
    (6,  'Xem tài khoản hệ thống',         'EMPLOYEE_ACCOUNT_VIEW',          1),
    (7,  'Đặt lại mật khẩu nhân viên',     'EMPLOYEE_ACCOUNT_RESET_PASSWORD',1),
    (8,  'Cập nhật trạng thái tài khoản',  'EMPLOYEE_ACCOUNT_UPDATE_STATUS', 1),
    (9,  'Thêm mới nhân viên, tài khoản',  'EMPLOYEE_INSERT',                1),
    (10, 'Xóa nhân viên',                  'EMPLOYEE_DELETE',                1),
    (11, 'Xem danh sách khách hàng',       'CUSTOMER_LIST_VIEW',             2),
    (12, 'Thêm khách hàng',                'CUSTOMER_INSERT',                2),
    (13, 'Cập nhật khách hàng',            'CUSTOMER_UPDATE',                2),
    (14, 'Xóa khách hàng',                 'CUSTOMER_DELETE',                2),
    (15, 'Xem danh sách sản phẩm',         'PRODUCT_LIST_VIEW',              3),
    (16, 'Thêm sản phẩm',                  'PRODUCT_INSERT',                 3),
    (17, 'Cập nhật sản phẩm',              'PRODUCT_UPDATE',                 3),
    (18, 'Xóa sản phẩm',                   'PRODUCT_DELETE',                 3),
    (19, 'Xem danh sách nhà cung cấp',     'SUPPLIER_LIST_VIEW',             4),
    (20, 'Thêm nhà cung cấp',              'SUPPLIER_INSERT',                4),
    (21, 'Cập nhật nhà cung cấp',          'SUPPLIER_UPDATE',                4),
    (22, 'Xóa nhà cung cấp',               'SUPPLIER_DELETE',                4),
    (23, 'Xem danh sách đơn hàng',         'INVOICE_LIST_VIEW',              5),
    (24, 'Tạo đơn hàng mới',               'INVOICE_INSERT',                 5),
    (25, 'Xem danh sách phiếu nhập',       'IMPORT_LIST_VIEW',               6),
    (26, 'Tạo phiếu nhập hàng mới',        'IMPORT_INSERT',                  6),
    (27, 'Duyệt phiếu nhập hàng',          'IMPORT_APPROVE',                 6),
    (28, 'Xem danh mục sản phẩm',          'CATEGORY_LIST_VIEW',             7),
    (29, 'Thêm danh mục sản phẩm',         'CATEGORY_INSERT',                7),
    (30, 'Cập nhật danh mục sản phẩm',     'CATEGORY_UPDATE',                7),
    (31, 'Xóa danh mục sản phẩm',          'CATEGORY_DELETE',                7),
    (32, 'Xem chương trình khuyến mãi',    'DISCOUNT_LIST_VIEW',             8),
    (33, 'Thêm chương trình khuyến mãi',   'DISCOUNT_INSERT',                8),
    (34, 'Cập nhật chương trình khuyến mãi','DISCOUNT_UPDATE',               8),
    (35, 'Xóa chương trình khuyến mãi',    'DISCOUNT_DELETE',                8),
    (36, 'Xem danh sách chức vụ',          'ROLE_LIST_VIEW',                 9),
    (37, 'Thêm chức vụ mới',               'ROLE_INSERT',                    9),
    (38, 'Cập nhật chức vụ',               'ROLE_UPDATE',                    9),
    (39, 'Xóa chức vụ',                    'ROLE_DELETE',                    9),
    (40, 'Xem bảng phân quyền',            'PERMISSION_VIEW',                9),
    (41, 'Cập nhật cấu hình phân quyền',   'PERMISSION_UPDATE',              9),
    (42, 'Xem báo cáo thống kê',           'STATISTICS_VIEW',               10)
ON CONFLICT (id) DO NOTHING;

-- 4. System Administrator role (id = 1) + full permissions
INSERT INTO role (id, name, description, created_at, updated_at)
VALUES (1, 'Administrator', 'Toàn quyền quản trị hệ thống, cấu hình phân quyền và module', NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

INSERT INTO role_permission (role_id, permission_id)
SELECT 1, p.id FROM permission p
ON CONFLICT (role_id, permission_id) DO NOTHING;

-- 5. Default system department (id = 1) & position (id = 1) for Admin employee
INSERT INTO department (id, name, description, status_id, created_at, updated_at)
VALUES (1, 'Phòng Hội đồng quản trị', 'Ban lãnh đạo', 29, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

INSERT INTO position (id, name, wage, min_experience, max_experience, created_at, updated_at)
VALUES (1, 'Giám đốc điều hành', 45000000.00, 10, 30, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 6. Default Admin account (id = 1, username = 'admin') & Admin employee (id = 1)
INSERT INTO account (id, username, password, created_at, last_login, status_id, role_id, require_relogin)
VALUES (1, 'admin', '$2a$12$QIBl3fm0aG.SDhGTldUk5eTFgClKWp1HjNP06Er4utLo/kG1dNpCG', NOW(), NULL, 4, 1, false)
ON CONFLICT (id) DO NOTHING;

INSERT INTO employee (
    id, first_name, last_name, phone, email, date_of_birth, gender,
    department_id, status_id, account_id, avatar_url, position_id,
    health_insurance_code, social_insurance_code, unemployment_insurance_code,
    is_meal_support, is_transportation_support, is_accommodation_support,
    num_dependents, updated_at, created_at
) VALUES (
    1, 'AD', 'ADMIN', '', 'admin@company.com', NULL, 'Nam',
    1, 1, 1, NULL, 1,
    'HI-000000', 'SI-000000', 'UI-000000',
    true, true, true,
    5, NOW(), NOW()
) ON CONFLICT (id) DO NOTHING;

-- 7. System fallback Category (id = 1, 'Chưa xác định') & walk-in Customer (id = 1, 'Vãng Lai')
INSERT INTO category (id, name, created_at, updated_at, status_id)
VALUES (1, 'Chưa xác định', NOW(), NOW(), 9)
ON CONFLICT (id) DO NOTHING;

INSERT INTO customer (id, first_name, last_name, date_of_birth, phone, address, updated_at, status_id)
VALUES (1, 'Vãng', 'Lai', NULL, '0000000000', '', NOW(), 13)
ON CONFLICT (id) DO NOTHING;

-- 8. Sync identity sequences so future inserts never collide with restored IDs
SELECT setval(pg_get_serial_sequence('status',     'id'), GREATEST(COALESCE((SELECT MAX(id) FROM status),     1), 30), true);
SELECT setval(pg_get_serial_sequence('module',     'id'), GREATEST(COALESCE((SELECT MAX(id) FROM module),     1), 10), true);
SELECT setval(pg_get_serial_sequence('permission', 'id'), GREATEST(COALESCE((SELECT MAX(id) FROM permission), 1), 42), true);
SELECT setval(pg_get_serial_sequence('role',       'id'), GREATEST(COALESCE((SELECT MAX(id) FROM role),       1), 1),  true);
SELECT setval(pg_get_serial_sequence('department', 'id'), GREATEST(COALESCE((SELECT MAX(id) FROM department), 1), 1),  true);
SELECT setval(pg_get_serial_sequence('position',   'id'), GREATEST(COALESCE((SELECT MAX(id) FROM position),   1), 1),  true);
SELECT setval(pg_get_serial_sequence('account',    'id'), GREATEST(COALESCE((SELECT MAX(id) FROM account),    1), 1),  true);
SELECT setval(pg_get_serial_sequence('employee',   'id'), GREATEST(COALESCE((SELECT MAX(id) FROM employee),   1), 1),  true);
SELECT setval(pg_get_serial_sequence('category',   'id'), GREATEST(COALESCE((SELECT MAX(id) FROM category),   1), 1),  true);
SELECT setval(pg_get_serial_sequence('customer',   'id'), GREATEST(COALESCE((SELECT MAX(id) FROM customer),   1), 1),  true);

COMMIT;
