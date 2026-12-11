package com.legoshop;

import com.legoshop.util.AppMessages;

import com.legoshop.config.DatabaseConfigStore;
import com.legoshop.ui.UiUtils;
import com.legoshop.ui.dialog.DatabaseSetupDialog;
import com.legoshop.ui.navigation.ViewLoader;
import com.legoshop.ui.task.FxTaskRunner;
import com.legoshop.ui.task.TaskUtil;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

public class App extends Application {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(App.class);
    private ConfigurableApplicationContext springContext;

    @Override
    public void init() {
        // PostgreSQL does not accept the legacy Asia/Saigon alias sent by some JVMs.
        // Both IDs describe the same local time zone.
        if ("Asia/Saigon".equals(java.util.TimeZone.getDefault().getID())) {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        }
    }

    @Override
    public void start(Stage stage) throws Exception {
        if (!DatabaseConfigStore.isConnectionReady()) {
            boolean configured = DatabaseSetupDialog.showAndWait(null);
            if (!configured) {
                Platform.exit();
                return;
            }
        }
        DatabaseConfigStore.ensureMandatorySystemData();

        springContext = new SpringApplicationBuilder(DesktopSpringConfiguration.class)
                .web(org.springframework.boot.WebApplicationType.NONE)
                .headless(false)
                .run();
        Thread.currentThread().setUncaughtExceptionHandler(
                (thread, error) -> log.error("Unhandled exception on {}", thread.getName(), error));

        TaskUtil.configure(springContext.getBean(FxTaskRunner.class));
        ViewLoader viewLoader = springContext.getBean(ViewLoader.class);
        UiUtils.gI().configureViewLoader(viewLoader);
        FXMLLoader fxmlLoader = viewLoader.createLoader("/GUI/LoginUI.fxml");
        Parent root = fxmlLoader.load();

        UiUtils.gI().makeWindowDraggable(root, stage);

        Scene scene = new Scene(root);
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.setTitle(AppMessages.text("ui.app.login"));
        stage.setScene(scene);
        stage.show();
        log.info("Desktop application started");
    }

    @Override
    public void stop() {
        if (springContext != null && springContext.isActive()) {
            log.info("Desktop application stopping");
            springContext.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
