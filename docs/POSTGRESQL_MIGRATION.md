# Cấu hình PostgreSQL

## Database mới

Điền thông tin kết nối trong `.env`. Docker chạy lần lượt `01_schema.sql`, `03_triggers.sql`, `04_seed_data.sql` và `05_sync_identity.sql` ở lần khởi tạo volume trống. Maven và desktop app không chạy Flyway.

Với PostgreSQL có sẵn, chạy các file tương ứng trên database trống bằng psql:

```powershell
psql -X -v ON_ERROR_STOP=1 -d lego_shop -f Data/postgresql/01_schema.sql -f Data/postgresql/03_triggers.sql -f Data/postgresql/04_seed_data.sql -f Data/postgresql/05_sync_identity.sql
```

`04_seed_data.sql` nạp dữ liệu mẫu. Các file `06_verification.sql` và `07_statistics_verification.sql` dùng để kiểm tra dữ liệu sau khi tạo.

Sản phẩm dùng `product.id` kiểu `integer` tự tăng. Chi tiết nhập và chi tiết bán tham chiếu trực tiếp ID số này. Mẫu nhập Excel dùng ID số. Các đường dẫn ảnh cũ vẫn có thể chứa tiền tố tên file `SP`.

## Database đang dùng schema V7

Dừng các máy trạm và sao lưu database trước khi nâng cấp. Kiểm tra trên bản sao trước vì script xóa các bảng lương, phụ cấp, phạt, điều chuyển, chấm công, nghỉ phép và ngày lễ. Dữ liệu sản phẩm, phiếu nhập và hóa đơn được giữ, với ID chuyển từ `SP00014` thành `14`. Script báo lỗi và rollback nếu gặp ID không tương thích hoặc nếu các khóa ngoại không khớp.

```powershell
psql -X -v ON_ERROR_STOP=1 -d lego_shop -f Data/postgresql/upgrade/01_numeric_product_ids.sql
```

Không dùng `docker compose down -v` để nâng cấp database có dữ liệu. Docker chỉ chạy các script khởi tạo trên volume trống. Sau khi nâng cấp, dùng bản ứng dụng mới trên các máy trạm.

## Kiểm thử

Dùng PostgreSQL cô lập với dữ liệu mẫu. Đặt `RUN_POSTGRES_TESTS=true` và các biến kết nối cho tiến trình Maven để kiểm tra truy vấn và giao dịch. Các script dump MySQL cũ trong `Data/` là dữ liệu lịch sử.
