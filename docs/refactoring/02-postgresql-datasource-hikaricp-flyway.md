# Phase 02 — PostgreSQL, Spring DataSource, HikariCP và Flyway

## 1. Audit repository và phạm vi

| Khu vực | Trước Phase 02 | Vấn đề | Thay đổi | Ưu tiên |
|---|---|---|---|---|
| JDBC driver/SQL | PostgreSQL driver; các DAL, procedure và trigger đã chuyển phần lớn sang PostgreSQL | Chưa kiểm chứng tự động trên DB cô lập | Giữ SQL nghiệp vụ, chạy integration test | Cao |
| Pool | `ConnectionFactoryImpl` tự tạo `static HikariDataSource`, tối đa 15 kết nối | Ngoài vòng đời Spring; nhiều client có thể dùng quá nhiều connection | Spring Boot quản lý một Hikari pool, tối đa 3 | Cao |
| Legacy DAL/BUS | `ConnectApplication.getInstance().getConnectionFactory()` dùng rộng khắp | Không thể đổi toàn bộ sang constructor injection an toàn trong một phase | Adapter dùng chính `DataSource` Spring; không tạo pool thứ hai | Cao |
| Transaction | BUS lấy một `Connection`, truyền vào nhiều DAL, commit/rollback thủ công | Dễ phá nếu mỗi DAL lấy connection riêng | Giữ nguyên ranh giới và chủ sở hữu connection | Cao |
| Cấu hình | URL/user/password và pool size nằm trong Java | Phải build lại để đổi môi trường | `application.yml` + biến môi trường | Cao |
| Migration | `Data/postgresql/01..05` chạy thủ công; `04_seed_data.sql` chứa dữ liệu nghiệp vụ | Không có lịch sử schema, không được đưa seed thật vào runtime migration | Flyway V1–V4 schema/routine/trigger/reference | Cao |
| Scheduler | `run_monthly_payroll.sql`, `run_employment_sync.sql` gọi procedure thủ công | Chưa có cơ chế chạy định kỳ trung tâm | Ghi nhận yêu cầu triển khai riêng | Hoãn |
| MySQL | `Data/data.sql`, `Data/java_sql.sql` là dump cũ | Dễ nhầm với schema hiện hành | Giữ làm tài liệu nguồn; không chạy trên PostgreSQL | Thấp |

Trước khi sửa, `mvn test -q` đạt: 4 test chạy, 7 test PostgreSQL bị skip bởi `RUN_POSTGRES_TESTS` chưa đặt. Working tree đã có nhiều thay đổi PostgreSQL và Phase 01/01.5; phase này không xóa chúng. `Data/postgresql/` và `docker-compose.yml` có sẵn, được tái sử dụng.

## 2. Kiến trúc trước và sau

```mermaid
flowchart LR
    A[JavaFX/BUS/DAL] --> B[ConnectApplication singleton]
    B --> C[ConnectionFactoryImpl]
    C --> D[static HikariDataSource do Java tạo]
    D --> E[(PostgreSQL)]
```

```mermaid
flowchart LR
    A[JavaFX/BUS/DAL legacy] --> B[ConnectApplication adapter]
    B --> C[ConnectionFactoryImpl]
    C --> D[DataSource bean: HikariDataSource]
    S[Spring Boot Auto Configuration] --> D
    D --> E[(PostgreSQL)]
```

`spring-boot-starter-jdbc` cung cấp JDBC và HikariCP. Spring Boot đọc `spring.datasource.*`, tạo một `DataSource` bean kiểu Hikari và đóng nó khi `ApplicationContext` đóng. `DesktopSpringConfiguration` đưa bean này vào `ConnectionFactoryImpl(DataSource)`, rồi cấu hình `ConnectApplication` để DAL/BUS legacy dùng đúng pool ấy. `App.stop()` chỉ đóng Spring context; không đóng pool bằng lệnh tĩnh nữa. Mỗi JVM/client có context và pool riêng, không có singleton xuyên nhiều máy.

Trước: `new ConnectionFactoryImpl()` tự đọc `DB_URL` và tạo pool tĩnh. Sau:

```java
@Bean
ConnectionFactory connectionFactory(DataSource dataSource) {
    return new ConnectionFactoryImpl(dataSource);
}
```

```java
public Connection newConnection() throws SQLException {
    return dataSource.getConnection();
}
```

Adapter này chỉ là cầu nối tạm thời cho các DAL singleton. Không có static `ApplicationContext`, không thêm pool và không giả vờ các DAL đã được DI đầy đủ. Nên chuyển DAL/BUS sang constructor injection theo từng module khi có test bao phủ; lúc không còn `ConnectApplication` caller mới gỡ adapter. Không đăng ký `CategoryDAL` thành bean song song với `CategoryDAL.INSTANCE`, vì như vậy tạo hai instance với vòng đời khác nhau.

## 3. DataSource, Connection và transaction

`DataSource` là nơi lấy connection; `Connection` là một phiên JDBC cụ thể. Hikari giữ physical connection trong pool. `Connection.close()` trên connection do Hikari trả về trả connection về pool, không đóng kết nối mạng ngay. DAL tự lấy connection dùng try-with-resources. BUS xử lý một giao dịch lớn là chủ sở hữu connection: lấy một lần, `setAutoCommit(false)`, truyền cùng object vào `InvoiceDAL`, `DetailInvoiceDAL`, `ProductDAL`, rồi commit hoặc rollback và close trong `finally`/try-with-resources.

```mermaid
sequenceDiagram
    participant BUS as InvoiceBUS
    participant Pool as Hikari DataSource
    participant DAL as Các DAL
    participant PG as PostgreSQL
    BUS->>Pool: getConnection()
    Pool-->>BUS: Connection
    BUS->>BUS: setAutoCommit(false)
    BUS->>DAL: insert/update(Connection)
    DAL->>PG: SQL qua cùng Connection
    BUS->>PG: commit hoặc rollback
    BUS->>Pool: Connection.close()
```

`DataSource` injection **không** tự biến JDBC thủ công thành Spring transaction. Không dùng `@Transactional` hoặc `DataSourceUtils` trong phase này. Generated keys (`getGeneratedKeys()`), batch, auto-commit và rollback giữ nguyên. Test đã kiểm tra rollback của stock và header invoice/import trên PostgreSQL cô lập.

## 4. PostgreSQL và SQL của dự án

`Data/postgresql/01_schema.sql` dùng identity thay `AUTO_INCREMENT`, boolean thay `BIT`, `NUMERIC`/`DECIMAL`, `LIMIT/OFFSET`, `COALESCE`, `ON CONFLICT` trong payroll và PL/pgSQL cho procedure/trigger. `BaseDAL` lấy generated key bằng `prepareStatement(..., new String[]{"id"})`; các BUS transaction truyền connection cho DAL. Bản MySQL dump còn ở `Data/` để đối chiếu, không còn là nguồn schema runtime.

SQL đã chuyển trước Phase 02 được kiểm tra qua 7 integration test: authentication/hash và permission, pagination/statistics, rollback stock, generated ID invoice/import, rollback khi bán/nhập thất bại, phê duyệt nhập và tính giá vốn, payroll procedure. Test thành công trên snapshot thử; không chứng minh dữ liệu production hoặc mọi nhánh nghiệp vụ tương đương MySQL. Migration dữ liệu thật từ MySQL phải là quy trình riêng: backup, kiểm kê dữ liệu, chuyển đổi trên DB cô lập, so sánh số dòng/tổng tiền/tồn kho, đối chiếu business owner, rồi mới cutover. Không chạy `04_seed_data.sql` lên DB đã có dữ liệu.

## 5. Cấu hình và pool cho nhiều máy

`application.yml` lấy `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` từ môi trường; thiếu biến sẽ làm Spring startup lỗi thay vì kết nối nhầm DB mặc định. `spring.flyway.enabled=false` ở mọi desktop runtime. Cấu hình ban đầu: `maximum-pool-size=3`, `minimum-idle=1`, `connection-timeout=5000 ms`, `idle-timeout=300000 ms`, `max-lifetime=1800000 ms`. JDBC property `escapeSyntaxCallMode=callIfNoReturn` giữ tương thích các lệnh gọi PostgreSQL procedure hiện có. Đây là mức khởi đầu, cần đo số task đồng thời trước khi tăng.

```mermaid
flowchart LR
    C1[Máy 1: JavaFX + Spring + pool tối đa 3] --> PG[(PostgreSQL trung tâm)]
    C2[Máy 2: JavaFX + Spring + pool tối đa 3] --> PG
    Cn[Máy N: JavaFX + Spring + pool tối đa 3] --> PG
    M[Máy quản trị: Flyway] --> PG
```

Giới hạn lý thuyết là `số máy × 3` connection, cộng connection của admin, migration và dịch vụ khác. Ví dụ 20 máy có thể chiếm 60 connection. Khi pool hết chỗ, `getConnection()` chờ tối đa 5 giây rồi báo lỗi; phải kiểm tra truy vấn chậm, connection leak và cấu hình PostgreSQL trước khi tăng pool. Spring đóng pool khi desktop đóng. Không dùng PgBouncer khi chưa có số liệu chứng minh cần.

## 6. Flyway: schema mới và DB đã tồn tại

`src/main/resources/db/migration/` gồm:

| Migration | Nguồn | Nội dung |
|---|---|---|
| `V1__initial_schema.sql` | `01_schema.sql` | Table, identity, index, FK; bỏ `BEGIN/COMMIT` ngoài vì Flyway quản transaction |
| `V2__functions_and_procedures.sql` | `02_functions_procedures.sql` | Payroll và đồng bộ nhân sự |
| `V3__updated_at_triggers.sql` | `03_triggers.sql` | `updated_at` trigger |
| `V4__reference_data.sql` | phần reference của `04_seed_data.sql`, `05_sync_identity.sql` | Status, module, permission, role, role_permission, leave_type và đồng bộ sequence |

V4 không chứa account, employee, customer, supplier, product, invoice, import, payroll_history hoặc dữ liệu giao dịch. Bản seed đầy đủ chỉ dùng cho DB test cô lập; DB mới sau V4 chưa có tài khoản đăng nhập. Cần quy trình tạo tài khoản quản trị ban đầu bằng công cụ quản trị được kiểm soát hoặc import dữ liệu thật đã xác minh; không nhét mật khẩu mặc định vào migration.

```mermaid
flowchart LR
    A[Quản trị viên/deployment] --> F[Flyway Maven plugin]
    F --> PG[(PostgreSQL chung)]
    PG --> H[flyway_schema_history]
    C[Desktop runtime] -->|chỉ dùng schema đã triển khai| PG
```

Flyway chỉ chạy tập trung với migration role; runtime không tự nâng schema, không có `baseline-on-migrate`. Không sửa file versioned đã áp dụng; thêm `V5__...sql` cho thay đổi sau này. Không chạy `flyway:clean` trên DB chung. Trên DB PostgreSQL đã có schema từ script cũ: backup, so sánh schema/index/routine/reference/sequence với V1–V4, đối chiếu dữ liệu, thử trên bản sao; chỉ khi khớp mới baseline **thủ công** tại version 4. Nếu lệch, viết migration điều chỉnh riêng, không baseline mù. Một DB đã chạy Flyway không được chạy lại script `01..05` thủ công.

### Lệnh local và migration (PowerShell)

Docker Compose hiện có PostgreSQL 17 và volume `lego_postgres`; chỉ dùng nó cho môi trường local đã xác nhận là an toàn. Ví dụ tạo database local mới qua `docker compose up -d postgres` sau khi đặt `POSTGRES_ADMIN_PASSWORD` theo cách bảo mật. Không dùng `docker compose down -v` với volume có dữ liệu.

```powershell
$env:POSTGRES_ADMIN_PASSWORD = Read-Host 'Postgres admin password'
docker compose up -d postgres
```

Tạo role migration và runtime bằng tài khoản quản trị trong database mới (lệnh SQL mẫu; chọn mật khẩu riêng bằng `\password` trong psql):

```sql
CREATE ROLE lego_migrator LOGIN;
CREATE ROLE lego_app LOGIN;
GRANT CONNECT ON DATABASE lego_shop TO lego_migrator, lego_app;
GRANT USAGE, CREATE ON SCHEMA public TO lego_migrator;
GRANT USAGE ON SCHEMA public TO lego_app;
```

Sau khi migration hoàn tất, tài khoản quản trị cấp quyền runtime trên các object thực tế:

```sql
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO lego_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO lego_app;
GRANT EXECUTE ON ALL ROUTINES IN SCHEMA public TO lego_app;
REVOKE CREATE ON SCHEMA public FROM lego_app;
```

Vai trò runtime không là superuser hay schema owner. Kiểm tra quyền của từng table/procedure, đặc biệt nếu thêm migration mới. Không cấp quyền migration cho client. Nếu cần quyền `UPDATE` sequence cho `setval` từ runtime thì phải xem lại code gọi; runtime thông thường chỉ cần `USAGE`/`SELECT` để nhận generated ID.

Đặt biến môi trường trong phiên shell admin rồi chạy Flyway; password không đưa vào tham số dòng lệnh:

```powershell
$env:FLYWAY_URL = 'jdbc:postgresql://localhost:5432/lego_shop'
$env:FLYWAY_USER = 'lego_migrator'
$env:FLYWAY_PASSWORD = Read-Host 'Migration password'
$env:MAVEN_OPTS = '-Duser.timezone=Asia/Ho_Chi_Minh'
mvn flyway:migrate
mvn flyway:info
```

Để desktop chạy, đặt `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` cho runtime role rồi `mvn javafx:run`. Không đưa secret thật vào `.env.example` hay Git. Với JDK trên một số máy Windows báo timezone `Asia/Saigon`, `App.init()` đổi alias sang `Asia/Ho_Chi_Minh` trước khi tạo connection, vì PostgreSQL không nhận alias cũ này.

Test database phải là DB cô lập. Sau khi tạo DB và chạy V1–V4, script nhỏ dưới đây lọc các INSERT reference đã có trong V4 khỏi snapshot cũ, ghi kết quả vào `target/` (được Git ignore), rồi đồng bộ sequence. Chạy `psql` với tài khoản có quyền trên **database test trống**. Sau đó:

```powershell
python scripts/prepare_postgresql_test_seed.py
$env:PGPASSWORD = Read-Host 'Test DB password'
psql -w -v ON_ERROR_STOP=1 -h localhost -U test_user -d lego_test -f target/phase02-test-seed.sql
psql -w -v ON_ERROR_STOP=1 -h localhost -U test_user -d lego_test -f Data/postgresql/05_sync_identity.sql
$env:RUN_POSTGRES_TESTS = 'true'
$env:DB_URL = 'jdbc:postgresql://localhost:5432/lego_test'
$env:DB_USERNAME = 'test_user'
$env:DB_PASSWORD = Read-Host 'Test DB password'
$env:JAVA_TOOL_OPTIONS = '-Duser.timezone=Asia/Ho_Chi_Minh'
mvn '-Dtest=PostgreSqlMigrationTest' test
```

Test này tạo dữ liệu và gọi payroll; tuyệt đối không trỏ vào DB production. Để chạy app với server PostgreSQL khác, thay `DB_URL` bằng địa chỉ LAN và cấu hình role/network ở server; không cần build lại.

## 7. An toàn triển khai, version và tác vụ định kỳ

Đây là kiến trúc hai tầng, mỗi desktop giữ credential runtime. Người kiểm soát máy có thể trích xuất credential và kết nối PostgreSQL trực tiếp; đăng nhập ở app không thay thế database privilege. Giới hạn `listen_addresses` vào IP nội bộ, chỉ thêm subnet/máy hợp lệ trong `pg_hba.conf`, firewall mở cổng cho các client được phép, dùng SCRAM password và cân nhắc TLS khi lưu lượng đi qua mạng không tin cậy. Sao lưu và thử restore định kỳ trước khi đổi schema. Không dùng `0.0.0.0/0` trong `pg_hba.conf`.

Client hiện tại yêu cầu schema tương thích V4. Trước migration phá vỡ tương thích, triển khai theo cửa sổ bảo trì: backup, dừng client cũ, migrate tập trung, chạy smoke test, cập nhật mọi workstation rồi mở lại. Không có cơ chế tự nâng cấp client; nếu thêm compatibility check đọc `flyway_schema_history`, cần thiết kế thông báo lỗi rõ ràng trước khi mở UI.

`Data/postgresql/run_monthly_payroll.sql` gọi `sp_RunAllPayroll()`; `run_employment_sync.sql` gọi `sp_SyncEmploymentChanges()`. Procedure có sẵn nhưng **chưa có scheduler trung tâm**. Không chạy Spring Scheduler trên từng máy vì sẽ gọi trùng. Chọn một tác vụ định kỳ trên DB server/OS scheduler hoặc pg_cron sau khi xác nhận tần suất và idempotency. Khi không có desktop nào mở, công việc bắt buộc vẫn phải chạy. `payroll_history(employee_id,salary_period)` có unique index và procedure dùng `ON CONFLICT`, giúp chống bản ghi trùng nhưng có thể ghi lại lương khi chạy lại; cần quyết định nghiệp vụ trước khi tự động hóa.

## 8. Đồng thời giữa nhiều workstation

`InvoiceBUS` và `ImportBUS` dùng một connection/transaction; `ProductDAL.batchUpdateStock` dùng `stock_quantity = stock_quantity + ?`, là cập nhật nguyên tử tại DB. Tuy nhiên `InvoiceBUS` đọc tồn kho qua `getStockAndPriceByProductIds` rồi kiểm tra ở Java, không thấy `FOR UPDATE` trong truy vấn này; hai client có thể cùng thấy đủ hàng trước khi trừ. Unique constraint bảo vệ username, permission key và payroll employee/period, nhưng lock Java/singleton không bảo vệ giữa các JVM. Cần test đồng thời trên PostgreSQL và thiết kế lock/conditional update ở phase Transaction, Locking và Concurrency. Không khẳng định 7 test tuần tự chứng minh an toàn cạnh tranh.

## 9. Pattern và bài tập

| Cách làm | Vấn đề thực | Quyết định / đánh đổi |
|---|---|---|
| Dependency Injection / Inversion | Pool tự tạo trong factory, DAL phụ thuộc triển khai cụ thể | `ConnectionFactoryImpl(DataSource)` nhận interface chuẩn; Spring Boot tạo pool. Legacy DAL chưa DI trực tiếp nên adapter còn tồn tại. |
| Factory | `ConnectionFactoryImpl` từng vừa cấu hình pool vừa cấp connection | Giữ API cấp connection cho caller cũ; Spring Boot đảm nhiệm tạo DataSource. Sau khi chuyển hết DAL có thể bỏ factory. |
| Singleton | Một pool cho một client | Spring bean singleton trong mỗi context/JVM; không chia sẻ giữa máy. |
| Object Pool | Tái sử dụng kết nối TCP tốn chi phí tạo | HikariCP cung cấp; không viết pool riêng. |
| Adapter | Hàng chục caller tĩnh chưa thể đổi cùng lúc | `ConnectApplication` chuyển tiếp tới factory Spring, có nợ kỹ thuật nhỏ; không chứa context. |
| JPA/JdbcTemplate/@Transactional | Ngoài phạm vi hạ tầng | Hoãn để không thay đổi SQL và transaction đồng thời. |

Bài tập: (1) lần theo `spring.datasource.*` đến bean `DataSource`; (2) giải thích vì sao `DataSource` khác `Connection`; (3) giải thích `close()` của Hikari proxy; (4) tìm chủ sở hữu connection trong `InvoiceBUS`; (5) tính 35 client × 3 connection; (6) giải thích vì sao `synchronized` ở Java không bảo vệ hai máy; (7) tạo `V5__practice.sql` trên DB học tập riêng và chạy `flyway:info`; (8) giải thích vì sao runtime role không được sở hữu schema.

## 10. Kết quả kiểm chứng và nợ kỹ thuật

Đã chạy migration V1–V4 trên container PostgreSQL 17 tạm thời ở cổng 55432, không gắn volume. `flyway:migrate` lần hai không thêm migration; `flyway_schema_history` có đúng 4 bản thành công. DB trống sau migration có 0 account, 61 permission và 29 status. Sau khi nạp snapshot thử nghiệm đã lọc và đồng bộ sequence, 7/7 `PostgreSqlMigrationTest` đạt. `mvn test -q` thông thường chạy unit/Spring test và skip 7 DB test khi `RUN_POSTGRES_TESTS` vắng mặt. Cần xác nhận lại giao diện JavaFX và các workflow trên môi trường LAN thật.

Giới hạn còn lại: adapter legacy, chưa có first-admin provisioning cho DB trống, chưa có scheduler tập trung, chưa có kiểm thử đồng thời nhiều client, chưa có kiểm chứng dữ liệu MySQL production, chưa chạy baseline trên DB đã tồn tại, chưa có startup schema compatibility check. Các việc này cần quyết định triển khai trước khi coi DB production sẵn sàng.

Tham khảo cơ chế Spring Boot DataSource/Flyway: [Spring Boot database initialization](https://docs.spring.io/spring-boot/3.5/how-to/data-initialization.html), [Spring Boot managed dependencies](https://docs.spring.io/spring-boot/3.5/appendix/dependency-versions/coordinates.html), [Flyway PostgreSQL support](https://github.com/flyway/flyway/blob/main/documentation/Reference/Database%20Driver%20Reference/PostgreSQL%20Database.md).

### Kiểm chứng bổ sung sau khi viết tài liệu

`mvn package -q` với `RUN_POSTGRES_TESTS=true` đã chạy đủ 14 test: 14 đạt, 0 lỗi, 0 skip. Khi không bật biến này, 7 test đạt và 7 test PostgreSQL bị skip theo điều kiện chủ ý. `flyway:validate` đạt. Trên một database cô lập thứ hai, role migration chỉ có `CONNECT` và `USAGE, CREATE` trên schema đã chạy V1–V4 thành công. Role runtime được cấp quyền trên table, sequence và routine; kiểm tra đọc 29 status thành công, `CREATE` trên schema là `false`, `EXECUTE` procedure là `true`. Đây là phép thử quyền trên DB mới, chưa thay thế rà soát quyền production.
