package com.legoshop;

import com.legoshop.ui.component.ManagementToolbar;
import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.component.SearchableDropdown;
import com.legoshop.ui.navigation.ViewLoader;
import com.legoshop.controller.LoginController;
import com.legoshop.controller.ImportProductController;
import com.legoshop.controller.SellingProductController;
import com.legoshop.enums.PermissionKey;
import com.legoshop.repository.EmployeeRepository;
import com.legoshop.security.SessionManagerService;
import com.legoshop.ui.task.FxTaskRunner;
import com.legoshop.ui.task.TaskUtil;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "RUN_JAVAFX_TESTS", matches = "true")
class FxmlSmokeTest {
    @Test
    void loadsSharedComponentsWithTheJavaFxToolkit() throws Exception {
        ConfigurableApplicationContext context = "true".equalsIgnoreCase(System.getenv("RUN_LOGIN_FXML_TESTS"))
                ? new SpringApplicationBuilder(DesktopSpringConfiguration.class)
                        .web(WebApplicationType.NONE).headless(false).run()
                : null;
        var done = new CountDownLatch(1);
        var failure = new AtomicReference<Throwable>();
        Platform.startup(() -> {
            try {
                var pagination = new FXMLLoader(getClass().getResource("/GUI/PaginationControl.fxml"),
                        com.legoshop.util.AppMessages.bundle());
                assertNotNull(pagination.load());
                assertTrue(pagination.getController() instanceof PaginationController);
                assertNotNull(new FXMLLoader(getClass().getResource("/GUI/LoadingOverlay.fxml"),
                        com.legoshop.util.AppMessages.bundle()).load());
                assertNotNull(new ManagementToolbar().getAddButton());
                var category = new javafx.scene.control.ComboBox<String>();
                category.getItems().add("Tất cả thể loại");
                category.getSelectionModel().selectFirst();
                var dropdown = SearchableDropdown.attachPaged(category, "Tất cả thể loại", name -> name,
                        (keyword, page, size) -> new SearchableDropdown.PageSlice<>(java.util.List.of("Technic"), false));
                var root = new javafx.scene.layout.StackPane(category);
                new javafx.scene.Scene(root);
                root.applyCss();
                root.layout();
                var select = SearchableDropdown.class.getDeclaredMethod("selectItem", Object.class);
                select.setAccessible(true);
                select.invoke(dropdown, "Technic");
                assertEquals("Technic", category.getButtonCell().getText());
                select.invoke(dropdown, "Minifigure");
                assertEquals("Minifigure", category.getButtonCell().getText());
                assertEquals(java.util.List.of("Tất cả thể loại", "Minifigure"), category.getItems());
                if (context != null) {
                    var login = context.getBean(ViewLoader.class).createLoader("/GUI/LoginUI.fxml");
                    assertNotNull(login.load());
                    assertTrue(login.getController() instanceof LoginController);
                    TaskUtil.configure(context.getBean(FxTaskRunner.class));
                    var sessions = SessionManagerService.getInstance();
                    var employee = EmployeeRepository.getInstance().getEmployeeSessionByAccountId(1);
                    assertNotNull(employee);
                    employee.setPermissions(java.util.Arrays.stream(PermissionKey.values()).map(Enum::name).toList());
                    sessions.login(employee);
                    try {
                        var selling = context.getBean(ViewLoader.class).createLoader("/GUI/SellingProduct.fxml");
                        assertNotNull(selling.load());
                        assertTrue(selling.getController() instanceof SellingProductController);
                        var importing = context.getBean(ViewLoader.class).createLoader("/GUI/ImportProduct.fxml");
                        assertNotNull(importing.load());
                        assertTrue(importing.getController() instanceof ImportProductController);
                    } finally {
                        sessions.logout();
                    }
                }
            } catch (Throwable e) {
                failure.set(e);
            } finally {
                done.countDown();
            }
        });
        assertTrue(done.await(15, TimeUnit.SECONDS), "JavaFX toolkit did not finish loading FXML");
        Platform.exit();
        if (context != null) {
            context.close();
        }
        if (failure.get() != null) {
            throw new AssertionError("JavaFX FXML smoke test failed", failure.get());
        }
    }
}
