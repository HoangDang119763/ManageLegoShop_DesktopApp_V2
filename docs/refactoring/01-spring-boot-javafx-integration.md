# Phase 01 — Tích hợp Spring Boot với JavaFX

Phase này đưa Spring Boot vào cùng JVM với JavaFX. Ứng dụng vẫn là desktop monolith, không có REST API, Spring MVC, embedded Tomcat hay một process backend riêng.

## 1. Ý tưởng chính

**IoC (Inversion of Control)** nghĩa là quyền tạo và quản lý object được chuyển từ code ứng dụng sang container. **Dependency Injection** là cách container cung cấp dependency cho object. Constructor injection làm dependency bắt buộc trở nên rõ ràng ngay tại constructor và giúp test dễ hơn.

Một **Spring Bean** là object do `ApplicationContext` quản lý. `ApplicationContext` là container chứa bean, scope và quan hệ dependency. `@SpringBootApplication` bật auto-configuration và component scanning. Trong project này scanning được giới hạn ở `BUS`, `DAL`, `SERVICE`, `GUI` và `config`.

Ứng dụng desktop dùng `WebApplicationType.NONE`, vì vậy Spring không tạo web server. `App` tạo đúng một context trong `init()`, dùng context trong `start()`, rồi đóng context trong `stop()`.

```mermaid
flowchart LR
    A[main] --> B[JavaFX launch]
    B --> C[App.init]
    C --> D[Spring ApplicationContext\nWebApplicationType.NONE]
    D --> E[App.start trên FX thread]
    E --> F[Load LoginUI.fxml]
    F --> G[Stage hiển thị]
    G --> H[App.stop]
    H --> I[Close Spring context\nShutdown TaskUtil và Hikari]
```

Trước phase này, `App.start()` tự tạo `FXMLLoader`, còn mỗi BUS dùng static `getInstance()`. Sau phase này, `App.init()` tạo context, `ViewLoader` dùng `context::getBean` cho controller đã đăng ký, và các view chưa migrate vẫn được tạo bằng constructor không tham số.

## 2. Thay đổi thực tế

`pom.xml` thêm `spring-boot-starter` và `spring-boot-starter-test`, không thêm `spring-boot-starter-web`. `logback-classic` được đồng bộ với Spring Boot để tránh lỗi `NoSuchMethodError` khi Boot khởi tạo logging.

`config.DesktopSpringConfiguration` là lớp cấu hình có tên package. `CategoryBUS` được khai báo bằng `@Bean` singleton nhưng trả về đúng instance cũ từ `CategoryBUS.getInstance()`. Đây là compatibility bridge hẹp để các caller legacy không tạo thêm CategoryBUS thứ hai. Bridge này có thể bỏ khi các caller còn lại chuyển sang constructor injection.

`CategoryController` là pilot:

```java
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class CategoryController implements IController {
    private final CategoryBUS categoryBUS;

    public CategoryController(CategoryBUS categoryBUS) {
        this.categoryBUS = categoryBUS;
    }
}
```

Controller prototype vì `CategoryUI.fxml` có thể được load nhiều lần và giữ selection, filter, pagination cùng các control riêng. `CategoryBUS` singleton vì service không giữ state của một cửa sổ. Không inject prototype controller vào singleton. Mỗi lần FXML cần controller mới, `ViewLoader` yêu cầu bean từ context.

```mermaid
flowchart TD
    V[CategoryUI.fxml] --> L[ViewLoader]
    L -->|controller factory| C1[CategoryController instance A]
    L -->|controller factory lần nữa| C2[CategoryController instance B]
    C1 --> S[CategoryBUS singleton]
    C2 --> S
    S --> D[Existing CategoryDAL]
```

`ViewLoader` chỉ fallback sang constructor legacy khi context thật sự không có bean cho controller đó. Nếu bean có nhưng constructor hoặc dependency lỗi, lỗi được ném ra để không che giấu lỗi cấu hình. `UiUtils` giữ bridge nhỏ để các đường dẫn mở Stage cũ có thể dùng loader chung. Các controller chưa migrate vẫn hoạt động như trước.

Thứ tự lifecycle của controller Spring-backed vẫn là constructor, dependency injection, FXMLLoader inject `@FXML`, rồi `initialize()`. Vì vậy constructor của `CategoryController` chỉ nhận BUS, còn truy cập control vẫn nằm trong `initialize()`. `@PostConstruct` không được dùng để đọc field `@FXML`.

## 3. Singleton, prototype và cách tạo object

`new CategoryBUS()` tự tạo object và bỏ qua Spring. `CategoryBUS.getInstance()` lấy object từ singleton thủ công. `context.getBean(CategoryBUS.class)` lấy object do Spring quản lý. Với pilot, hai đường đầu legacy và Spring cùng trỏ tới một instance nhờ `@Bean` bridge.

`context.getBean(CategoryController.class)` tạo controller mới mỗi lần vì scope prototype. Nếu controller là singleton, lần mở FXML thứ hai có thể dùng lại selection, listener và control state của cửa sổ trước.

Prototype bean không có destruction lifecycle tự động đầy đủ như singleton. Nếu một controller sau này sở hữu executor, listener dài hạn hoặc resource khác, view owner phải có một cleanup rõ ràng khi đóng. Phase này chưa tạo lifecycle framework chung.

## 4. Kiểm thử và chạy

```powershell
mvn test
mvn javafx:run
```

`config.SpringIntegrationTest` kiểm tra context non-web, singleton identity, prototype identity và constructor injection. `DAL.PostgreSqlMigrationTest` là test migration trước đó và bị skip nếu không bật `RUN_POSTGRES_TESTS`.

Để kiểm tra thủ công pilot, đăng nhập, mở module quản lý sản phẩm rồi chọn module danh mục. `MainController` sử dụng `UiUtils` bridge và `ViewLoader`, nên `CategoryUI.fxml` nhận `CategoryController` từ Spring. Mở module danh mục lại sau khi quay về màn hình chính để kiểm tra hai controller độc lập. Các màn hình legacy khác vẫn load qua fallback constructor.

## 5. Bài tập

1. Gọi `context.getBean(CategoryBUS.class)` hai lần và so sánh bằng `assertSame`.
2. Gọi `context.getBean(CategoryController.class)` hai lần và so sánh bằng `assertNotSame`.
3. Giải thích state nào có thể bị dùng lại nếu controller chuyển sang singleton.
4. Theo dõi constructor `CategoryController(CategoryBUS)` trong log hoặc debugger.
5. Phân biệt lúc Spring gọi constructor và lúc FXMLLoader gọi `initialize()`.
6. Đóng context và quan sát callback shutdown của resource đã được đăng ký trong Spring.

## 6. Phạm vi để phase sau

Phase này chưa chuyển DAL sang Spring hoàn toàn, chưa đưa `DataSource` vào Spring, chưa dùng Flyway, JPA, Spring Security, scheduling hay web stack. Hikari pool và cấu hình PostgreSQL hiện có vẫn được sở hữu bởi `ConnectionFactoryImpl`. Việc chuyển ownership sang Spring sẽ thực hiện ở phase PostgreSQL/Flyway tiếp theo.
