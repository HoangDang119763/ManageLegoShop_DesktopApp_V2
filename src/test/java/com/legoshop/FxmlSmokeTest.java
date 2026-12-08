package com.legoshop;

import com.legoshop.ui.component.ManagementToolbar;
import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.navigation.ViewLoader;
import com.legoshop.controller.LoginController;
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
                var pagination = new FXMLLoader(getClass().getResource("/GUI/PaginationControl.fxml"));
                assertNotNull(pagination.load());
                assertTrue(pagination.getController() instanceof PaginationController);
                assertNotNull(new FXMLLoader(getClass().getResource("/GUI/LoadingOverlay.fxml")).load());
                assertNotNull(new ManagementToolbar().getAddButton());
                if (context != null) {
                    var login = context.getBean(ViewLoader.class).createLoader("/GUI/LoginUI.fxml");
                    assertNotNull(login.load());
                    assertTrue(login.getController() instanceof LoginController);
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
