package com.legoshop.controller;

import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.UiUtils;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;

public class HrMainController {
    private static final Logger log = LoggerFactory.getLogger(HrMainController.class);
    @FXML
    private Button closeBtn, minimizeBtn, logoutBtn, backBtn;
    @FXML
    private Pane mainContent;
    @FXML
    private Label employeeLoginFullName, employeeRoleName;
    @FXML
    private VBox groupBtn;

    private Button selectedButton = null;

    // Mapping Module ID → FXML Path for HR-related modules
    private static final Map<Integer, String> MODULE_FXML_MAP = Map.ofEntries(
            Map.entry(0, "/GUI/EmployeeInfoUI.fxml"), // Thông tin cá nhân (luôn có)
            Map.entry(1, "/GUI/EmployeeUI.fxml"));

    @FXML
    public void initialize() {
        setupEventHandlers();
        loadSessionData();
        loadAllowedModules();
    }

    public void loadSessionData() {
        // [TỐI ƯU] Lấy trực tiếp từ Session, không chọc DB
        SessionManagerService session = SessionManagerService.getInstance();
        if (session != null) {
            employeeLoginFullName.setText(session.getLoggedName());
            employeeRoleName.setText(session.getPositionName());
        }
    }

    public void setupEventHandlers() {
        logoutBtn.setOnMouseClicked(e -> {
            if (UiUtils.gI().showConfirmAlert(AppMessages.LOGOUT_CONFIRM, AppMessages.DIALOG_TITLE_CONFIRM)) {
                // Sử dụng forceLogout để dọn dẹp sạch sẽ toàn bộ App
                SessionManagerService.getInstance().normalLogout();
            }
        });

        if (backBtn != null) {
            backBtn.setOnAction(e -> handleBack());
        }
        closeBtn.setOnMouseClicked(e -> handleExitApp());
        minimizeBtn.setOnMouseClicked(e -> ((Stage) ((Node) e.getSource()).getScene().getWindow()).setIconified(true));
    }

    private void handleBack() {
        UiUtils.gI().openStage(
                "/GUI/NavigatePermission.fxml",
                AppMessages.text("ui.hrmain.list"));
        if (closeBtn.getScene() != null && closeBtn.getScene().getWindow() != null) {
            Stage stage = (Stage) closeBtn.getScene().getWindow();
            stage.close();
        }
    }

    private void handleExitApp() {
        if (UiUtils.gI().showConfirmAlert(AppMessages.text("navigation.exit.confirm"), AppMessages.DIALOG_TITLE_CONFIRM)) {
            Platform.exit();
            System.exit(0);
        }
    }

    record ModuleMetadata(int id, String name, String icon) {
    }

    private void loadAllowedModules() {
        groupBtn.getChildren().clear();
        List<Button> buttons = new ArrayList<>();
        SessionManagerService sessionService = SessionManagerService.getInstance();

        // 1. Định nghĩa các Module liên quan đến HR
        List<ModuleMetadata> hrModules = Arrays.asList(
                new ModuleMetadata(0, AppMessages.text("ui.hrmain.message"), "employee_info.png"), // ID 0: Luôn cho phép
                new ModuleMetadata(1, AppMessages.text("ui.hrmain.employee"), "employee.png"));
        // 2. Lọc và tạo Button dựa trên quyền thực tế trong Session
        for (ModuleMetadata meta : hrModules) {
            // Module 0 luôn hiện, các module khác theo quyền module
            if (meta.id() == 0 || sessionService.hasModuleAccess(meta.id())) {
                Button btn = createModuleButton(meta.name(), meta.icon(), () -> {
                    handleModuleClick(meta.id(), meta.name());
                });

                // Gắn ID vào UserData để handleModuleClick biết là module nào
                btn.setUserData(meta.id());
                buttons.add(btn);
            }
        }

        // 3. Đưa các nút đã lọc vào Menu bên trái
        groupBtn.getChildren().addAll(buttons);

        // 4. Mặc định mở module đầu tiên khi vừa vào App
        if (!buttons.isEmpty()) {
            buttons.getFirst().fire();
        }
    }

    private Button createModuleButton(String text, String iconPath, Runnable action) {
        // 1. Khởi tạo Button với khoảng trống để text không dính vào icon
        Button btn = new Button("   " + text);
        btn.setPrefSize(194, 40);
        btn.getStyleClass().add("nav-btn"); // Class trong main.css của bạn

        // 2. Tải Icon từ thư mục resources
        String imagePath = "/images/icon/" + iconPath;
        try {
            InputStream is = getClass().getResourceAsStream(imagePath);
            if (is != null) {
                Image image = new Image(is);
                ImageView iconView = new ImageView(image);
                iconView.setFitWidth(22); // Kích thước chuẩn cho Sidebar
                iconView.setFitHeight(22);
                btn.setGraphic(iconView);
            } else {
                log.warn("Không tìm thấy icon tại: {}", imagePath);
            }
        } catch (Exception e) {
            log.error("Lỗi khi nạp ảnh icon: " + iconPath, e);
        }

        // 3. Thiết lập sự kiện Click
        btn.setOnAction(event -> {
            // Chạy hiệu ứng bấm nút từ UiUtils của bạn cho "xịn"
            UiUtils.gI().applyButtonAnimation(btn);

            // Thực thi hành động (thường là load FXML)
            action.run();
        });

        return btn;
    }

    private void handleModuleClick(int moduleId, String moduleName) {
        // Cập nhật trạng thái Active cho Button
        if (selectedButton != null) {
            selectedButton.getStyleClass().remove("nav-btn-active");
        }

        // Tìm button vừa click để highlight
        for (Node node : groupBtn.getChildren()) {
            if (node instanceof Button btn && (int) btn.getUserData() == moduleId) {
                btn.getStyleClass().add("nav-btn-active");
                selectedButton = btn;
                break;
            }
        }

        String fxmlPath = MODULE_FXML_MAP.get(moduleId);
        if (fxmlPath != null) {
            loadFXML(fxmlPath);
        }
    }

    public void loadFXML(String fxmlFile) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlFile), com.legoshop.util.AppMessages.bundle());
            Pane newContent = loader.load();

            // Bind kích thước để nội dung luôn lấp đầy mainContent,
            // đảm bảo VBox.vgrow và ScrollPane bên trong hoạt động đúng
            newContent.prefWidthProperty().bind(mainContent.widthProperty());
            newContent.prefHeightProperty().bind(mainContent.heightProperty());

            mainContent.getChildren().setAll(newContent);
        } catch (IOException e) {
            log.error("Lỗi tải giao diện: " + fxmlFile, e);
        }
    }
}
