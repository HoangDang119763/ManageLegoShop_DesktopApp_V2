package com.legoshop.controller;

import com.legoshop.service.AccountService;
import com.legoshop.service.ModuleService;
import com.legoshop.service.StatusService;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.ui.dialog.DatabaseSetupDialog;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.util.prefs.Preferences;

@Slf4j
@Component
@Scope("prototype")
public class LoginController {
    private final int sessionTtlMinutes;

    public LoginController(@Value("${app.session.ttl-minutes}") int sessionTtlMinutes) {
        if (sessionTtlMinutes <= 0) {
            throw new IllegalArgumentException("SESSION_TTL_MINUTES must be positive");
        }
        this.sessionTtlMinutes = sessionTtlMinutes;
    }
    @FXML
    private Button closeBtn;
    @FXML
    private Button dbConfigBtn;
    @FXML
    private Button loginBtn;
    @FXML
    private AnchorPane main_form;
    @FXML
    private PasswordField txtPassword;
    @FXML
    private TextField txtUsername;
    @FXML
    private CheckBox ckbRememberMe;
    @FXML
    StackPane loadingOverlay;
    private Preferences prefs;

    @FXML
    public void initialize() {
        prefs = Preferences.userNodeForPackage(LoginController.class);
        // Tải 2 dữ liệu cứng
        StatusService.getInstance().loadCache();
        ModuleService.getInstance().loadCache();

        // Kiểm tra xem rememberMe có được bật không
        boolean rememberMe = prefs.getBoolean("rememberMe", false);
        ckbRememberMe.setSelected(rememberMe);

        if (rememberMe) {
            txtUsername.setText(prefs.get("savedUsername", ""));
            txtPassword.setText(prefs.get("savedPassword", ""));
        }

        closeBtn.setOnMouseClicked(e -> close());
        if (dbConfigBtn != null) {
            dbConfigBtn.setOnAction(e -> handleDatabaseConfig());
        }
        loginBtn.setOnMouseClicked(e -> handleLogin());
        txtUsername.setOnAction(e -> handleLogin());
        txtPassword.setOnAction(e -> handleLogin());
        loginBtn.setDefaultButton(true);
    }

    public void close() {
        System.exit(0);
    }

    private void handleDatabaseConfig() {
        Stage owner = main_form != null && main_form.getScene() != null
                ? (Stage) main_form.getScene().getWindow()
                : null;
        boolean saved = DatabaseSetupDialog.showAndWait(owner);
        if (saved) {
            NotificationUtils.showInfoAlert(
                    "Đã lưu cấu hình kết nối cơ sở dữ liệu mới.\nVui lòng khởi động lại ứng dụng để áp dụng kết nối mới.",
                    AppMessages.DIALOG_TITLE);
        }
    }

    public void handleLogin() {
        if (loginBtn.isDisabled()) {
            return;
        }
        String username = txtUsername.getText();
        String password = txtPassword.getText();

        if (username.isEmpty() || password.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.LOGIN_EMPTY_CREDENTIALS, AppMessages.DIALOG_TITLE);
            return;
        }

        loginBtn.setDisable(true);
        TaskUtil.executePublic(
                loadingOverlay,
                // 1. Chỉ truyền logic BUS thuần túy
                () -> AccountService.getInstance().authenticate(username, password, sessionTtlMinutes),

                // 2. Xử lý khi thành công (Chạy trên UI Thread)
                result -> {
                    SessionManagerService.getInstance().login(result.getData());
                    handleRememberMe(username, password);
                    Stage navigateStage = UiUtils.gI().openStage1(
                            "/GUI/NavigatePermission.fxml",
                            "Danh sách chức năng");

                    if (navigateStage != null) {
                        loginBtn.getScene().getWindow().hide();
                        NotificationUtils.showToast(
                                navigateStage,
                                result.getMessage());
                    } else {
                        SessionManagerService.getInstance().logout();
                    }
                }, () -> loginBtn.setDisable(false));
    }

    public void handleRememberMe(String username, String password) {
        // Xử lý Remember Me
        prefs.putBoolean("rememberMe", ckbRememberMe.isSelected());
        if (ckbRememberMe.isSelected()) {
            prefs.put("savedUsername", username);
            prefs.put("savedPassword", password);
        } else {
            prefs.remove("savedUsername");
            prefs.remove("savedPassword");
        }
    }
}
