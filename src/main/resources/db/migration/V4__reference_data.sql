-- Required reference/configuration data only. No accounts, employees, customers, products or transactions.

INSERT INTO status (id, name, description, type) VALUES (1,'Active','Đang làm việc','EMPLOYEE'),(2,'Inactive','Đã nghỉ việc','EMPLOYEE'),(3,'On_Leave','Đang nghỉ phép','EMPLOYEE'),(4,'Active','Được phép đăng nhập','ACCOUNT'),(5,'Locked','Bị khóa (do sai pass/vi phạm)','ACCOUNT'),(6,'Active','Đang kinh doanh','PRODUCT'),(7,'Suspended','Ngừng kinh doanh','PRODUCT'),(8,'Inactive','Vô hiệu','PRODUCT'),(9,'Active','Hoạt động','CATEGORY'),(10,'Inactive','Vô hiệu','CATEGORY'),(11,'Active','Hoạt động','SUPPLIER'),(12,'Inactive','Vô hiệu','SUPPLIER'),(13,'Active','Hoạt động','CUSTOMER'),(14,'Inactive','Ngưng tương tác','CUSTOMER'),(15,'Completed','Hoàn thành','INVOICE'),(16,'Canceled','Hủy bỏ','INVOICE'),(17,'Completed','Hoàn thành','IMPORT'),(18,'Incompleted','Chưa hoàn thành','IMPORT'),(19,'Draft','Nháp','IMPORT'),(20,'Pending','Đơn đang chờ quản lý phê duyệt','LEAVE_REQUEST'),(21,'Approved','Đơn đã được chấp thuận','LEAVE_REQUEST'),(22,'Rejected','Đơn bị từ chối','LEAVE_REQUEST'),(23,'Canceled','Đơn đã bị hủy bởi nhân viên','LEAVE_REQUEST'),(24,'Pending','Quyết định đang chờ phê duyệt','EMPLOYMENT_HISTORY'),(25,'Approved','Quyết định đã được duyệt, chờ ngày có hiệu lực','EMPLOYMENT_HISTORY'),(26,'Effective','Quyết định đã chính thức đi vào hiệu lực','EMPLOYMENT_HISTORY'),(28,'Cancelled','Quyết định đã bị hủy bỏ hoặc từ chối','EMPLOYMENT_HISTORY'),(29,'Active','Hoạt động','DEPARTMENT'),(30,'Inactive','Vô hiệu','DEPARTMENT');

INSERT INTO module (id, name) VALUES (1,'Quản lý nhân sự & Tài khoản'),(2,'Quản lý khách hàng'),(3,'Quản lý sản phẩm'),(4,'Quản lý nhà cung cấp'),(5,'Quản lý bán hàng'),(6,'Quản lý nhập hàng'),(7,'Quản lý thể loại'),(8,'Quản lý khuyến mãi'),(9,'Quản lý chức vụ'),(10,'Thống kê'),(11,'Quản lý chấm công'),(12,'Quản lý điều chuyển'),(13,'Quản lý đơn'),(14,'Quản lý phúc lợi'),(15,'Quản lý thưởng & phạt'),(16,'Quản lý lương'),(17,'Quản lý phòng ban & vị trí'),(18,'Thống kê nhân sự');

INSERT INTO module (id, name) VALUES (19, 'Ngày lễ');

INSERT INTO permission (id, name, permission_key, module_id) VALUES (1,'Xem danh sách nhân viên','EMPLOYEE_LIST_VIEW',1),(2,'Xem hồ sơ cá nhân','EMPLOYEE_PERSONAL_VIEW',1),(3,'Cập nhật hồ sơ cá nhân','EMPLOYEE_PERSONAL_UPDATE',1),(4,'Xem vị trí công tác & lịch sử','EMPLOYEE_JOB_VIEW',1),(5,'Cập nhật vị trí công tác','EMPLOYEE_JOB_UPDATE',1),(6,'Xem tài khoản hệ thống','EMPLOYEE_ACCOUNT_VIEW',1),(7,'Đặt lại mật khẩu nhân viên','EMPLOYEE_ACCOUNT_RESET_PASSWORD',1),(8,'Cập nhật trạng thái tài khoản','EMPLOYEE_ACCOUNT_UPDATE_STATUS',1),(9,'Thêm mới nhân viên, tài khoản','EMPLOYEE_INSERT',1),(10,'Xóa nhân viên','EMPLOYEE_DELETE',1),(11,'Xem danh sách khách hàng','CUSTOMER_LIST_VIEW',2),(12,'Thêm khách hàng','CUSTOMER_INSERT',2),(13,'Cập nhật khách hàng','CUSTOMER_UPDATE',2),(14,'Xóa khách hàng','CUSTOMER_DELETE',2),(15,'Xem danh sách sản phẩm','PRODUCT_LIST_VIEW',3),(16,'Thêm sản phẩm','PRODUCT_INSERT',3),(17,'Cập nhật sản phẩm','PRODUCT_UPDATE',3),(18,'Xóa sản phẩm','PRODUCT_DELETE',3),(19,'Xem danh sách nhà cung cấp','SUPPLIER_LIST_VIEW',4),(20,'Thêm nhà cung cấp','SUPPLIER_INSERT',4),(21,'Cập nhật nhà cung cấp','SUPPLIER_UPDATE',4),(22,'Xóa nhà cung cấp','SUPPLIER_DELETE',4),(23,'Xem danh sách đơn hàng','INVOICE_LIST_VIEW',5),(24,'Tạo đơn hàng mới','INVOICE_INSERT',5),(25,'Xem danh sách phiếu nhập','IMPORT_LIST_VIEW',6),(26,'Tạo phiếu nhập hàng mới','IMPORT_INSERT',6),(27,'Duyệt phiếu nhập hàng','IMPORT_APPROVE',6),(28,'Xem danh mục sản phẩm','CATEGORY_LIST_VIEW',7),(29,'Thêm danh mục sản phẩm','CATEGORY_INSERT',7),(30,'Cập nhật danh mục sản phẩm','CATEGORY_UPDATE',7),(31,'Xóa danh mục sản phẩm','CATEGORY_DELETE',7),(32,'Xem chương trình khuyến mãi','DISCOUNT_LIST_VIEW',8),(33,'Thêm chương trình khuyến mãi','DISCOUNT_INSERT',8),(34,'Cập nhật chương trình khuyến mãi','DISCOUNT_UPDATE',8),(35,'Xóa chương trình khuyến mãi','DISCOUNT_DELETE',8),(36,'Xem danh sách chức vụ','ROLE_LIST_VIEW',9),(37,'Thêm chức vụ mới','ROLE_INSERT',9),(38,'Cập nhật chức vụ','ROLE_UPDATE',9),(39,'Xóa chức vụ','ROLE_DELETE',9),(40,'Xem bảng phân quyền','PERMISSION_VIEW',9),(41,'Cập nhật cấu hình phân quyền','PERMISSION_UPDATE',9),(42,'Xem báo cáo thống kê','STATISTICS_VIEW',10),(43,'Xem chấm công','EMPLOYEE_ATTENDANCE_VIEW',11),(44,'Quản lý chấm công','EMPLOYEE_ATTENDANCE_MANAGE',11),(45,'Xem danh sách điều chuyển','EMPLOYMENT_HISTORY_LIST_VIEW',12),(46,'Tạo lệnh điều chuyển mới','EMPLOYMENT_HISTORY_INSERT',12),(47,'Phê duyệt điều chuyển','EMPLOYMENT_HISTORY_APPROVE',12),(48,'Xóa/Hủy lệnh điều chuyển','EMPLOYMENT_HISTORY_DELETE',12),(49,'Xem đơn nghỉ phép','EMPLOYEE_LEAVE_REQUEST_VIEW',13),(50,'Tạo đơn nghỉ phép','EMPLOYEE_LEAVE_REQUEST_CREATE',13),(51,'Quản lý duyệt đơn nghỉ','EMPLOYEE_LEAVE_REQUEST_MANAGE',13),(52,'Xem kỷ luật & khen thưởng','EMPLOYEE_FINE_REWARD_VIEW',15),(53,'Quản lý kỷ luật & khen thưởng','EMPLOYEE_FINE_REWARD_MANAGE',15),(54,'Xem lịch sử lương','EMPLOYEE_PAYROLL_VIEW',16),(55,'Quản lý lương','EMPLOYEE_PAYROLL_MANAGE',16),(56,'Cập nhật phòng ban & chức vụ nhân viên','EMPLOYEE_ROLE_POSITION_UPDATE',17),(57,'Xem thống kê nhân sự','HR_STATISTIC_VIEW',18),(58,'Xem danh sách ngày lễ','HOLIDAY_LIST_VIEW',19),(59,'Thêm ngày lễ mới','HOLIDAY_INSERT',19),(60,'Cập nhật ngày lễ','HOLIDAY_UPDATE',19),(61,'Xóa ngày lễ','HOLIDAY_DELETE',19);

INSERT INTO role (id, name, description, created_at, updated_at) VALUES (1, 'Administrator',      'Toàn quyền quản trị hệ thống, cấu hình phân quyền và module',          '2026-05-02 15:08:32', '2026-05-02 15:08:32'),
(2, 'Quản lý kinh doanh', 'Quản lý kinh doanh, xem báo cáo thống kê',                             '2026-05-02 15:08:32', '2026-05-02 15:08:32'),
(3, 'Bán hàng',           'Sử dụng các module bán hàng, tìm kiếm, thêm khách hàng',               '2026-05-02 15:08:32', '2026-05-02 15:08:32'),
(4, 'Quản lý kho',        'Sử dụng các module nhập hàng, kiểm kho và nhà cung cấp',               '2026-05-02 15:08:32', '2026-05-02 15:08:32'),
(5, 'Quản lý nhân sự',    'Chuyên trách module quản lý nhân sự, chấm công và điều chuyển',        '2026-05-02 15:08:32', '2026-05-02 15:08:32');

INSERT INTO role_permission (role_id, permission_id) VALUES -- role 1
(1,1),  (1,2),  (1,3),  (1,4),  (1,5),  (1,6),  (1,7),  (1,8),  (1,9),  (1,10),
(1,11), (1,12), (1,13), (1,14), (1,15), (1,16), (1,17), (1,18), (1,19), (1,20),
(1,21), (1,22), (1,23), (1,24), (1,25), (1,26), (1,27), (1,28), (1,29), (1,30),
(1,31), (1,32), (1,33), (1,34), (1,35), (1,36), (1,37), (1,38), (1,39), (1,40),
(1,41), (1,42), (1,43), (1,44), (1,45), (1,46), (1,47), (1,48), (1,49), (1,50),
(1,51), (1,52), (1,53), (1,54), (1,55), (1,56), (1,57), (1,58), (1,59), (1,60),
(1,61),
-- role 2
(2,11), (2,12), (2,13), (2,14), (2,15), (2,23), (2,24), (2,32), (2,33), (2,34),
(2,35), (2,42), (2,57),
-- role 3
(3,11), (3,12), (3,23), (3,24), (3,49), (3,50),
-- role 4
(4,15), (4,16), (4,17), (4,18), (4,19), (4,20), (4,21), (4,22), (4,25), (4,26),
(4,27), (4,28), (4,29), (4,30), (4,31),
-- role 5
(5,1),  (5,2),  (5,3),  (5,4),  (5,5),  (5,6),  (5,7),  (5,8),  (5,9),  (5,10),
(5,43), (5,44), (5,45), (5,46), (5,47), (5,48), (5,49), (5,50), (5,51), (5,52),
(5,53), (5,54), (5,55), (5,56), (5,57);

INSERT INTO leave_type (id, name, fine_amount) VALUES (1,'Nghỉ có phép', 00.00);

INSERT INTO leave_type (id, name, fine_amount) VALUES (2, 'Nghỉ phép năm', 00.00),
(3, 'Nghỉ bệnh', 00.00),
(4, 'Nghỉ không lương', 500000.00),
(5, 'Nghỉ thai sản', 00.00);

-- Align identity sequences after inserting explicit reference IDs.
-- Run as the schema owner after loading explicit IDs, before opening app connections.
DO $$
DECLARE
    identity_column record;
    sequence_name regclass;
    maximum_id bigint;
    next_id bigint;
    minimum_next_id bigint;
BEGIN
    FOR identity_column IN
        SELECT table_schema, table_name, column_name, identity_start::bigint AS start_value
        FROM information_schema.columns
        WHERE table_schema = current_schema() AND is_identity = 'YES'
    LOOP
        sequence_name := pg_get_serial_sequence(
            format('%I.%I', identity_column.table_schema, identity_column.table_name),
            identity_column.column_name
        );
        EXECUTE format('SELECT max(%I) FROM %I.%I', identity_column.column_name,
            identity_column.table_schema, identity_column.table_name) INTO maximum_id;
        EXECUTE format('SELECT last_value + CASE WHEN is_called THEN 1 ELSE 0 END FROM %s',
            sequence_name) INTO next_id;
        minimum_next_id := greatest(identity_column.start_value, coalesce(maximum_id + 1, 1), next_id);
        PERFORM setval(sequence_name, minimum_next_id, false);
    END LOOP;
END;
$$;
