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

public class MainController {
    private static final Logger log = LoggerFactory.getLogger(MainController.class);
    @FXML
    private Button closeBtn, minimizeBtn, logoutBtn, backBtn;
    @FXML
    private Pane mainContent;
    @FXML
    private Label employeeLoginFullName, employeeRoleName;
    @FXML
    private VBox groupBtn;

    private Button selectedButton = null;

    // Mapping Module ID → FXML Path (Đã cập nhật theo logic mới)
    private static final Map<Integer, String> MODULE_FXML_MAP = Map.ofEntries(
            Map.entry(0, "/GUI/EmployeeInfoUI.fxml"), // Thông tin cá nhân (luôn có)
            Map.entry(1, "/GUI/EmployeeUI.fxml"), // Quản lý NV & TK
            Map.entry(2, "/GUI/CustomerUI.fxml"),
            Map.entry(3, "/GUI/ProductUI.fxml"),
            Map.entry(4, "/GUI/SupplierUI.fxml"),
            Map.entry(5, "/GUI/InvoiceUI.fxml"),
            Map.entry(6, "/GUI/ImportUI.fxml"),
            Map.entry(7, "/GUI/CategoryUI.fxml"),
            Map.entry(8, "/GUI/DiscountUI.fxml"),
            Map.entry(9, "/GUI/RoleUI.fxml"),
            Map.entry(10, "/GUI/StatisticUI.fxml"));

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

        // 1. Định nghĩa TẤT CẢ Module có trong hệ thống Lego của bạn
        List<ModuleMetadata> allModules = Arrays.asList(
                new ModuleMetadata(0, AppMessages.text("ui.hrmain.message"), "employee_info.png"), // ID 0: Luôn cho phép
                new ModuleMetadata(1, AppMessages.text("ui.hrmain.employee"), "employee.png"), // ID 1
                new ModuleMetadata(2, AppMessages.text("ui.main.customer"), "customer.png"), // ID 2
                new ModuleMetadata(3, AppMessages.text("ui.main.product"), "product.png"), // ID 3
                new ModuleMetadata(7, AppMessages.text("ui.main.category"), "category.png"), // ID 7
                new ModuleMetadata(4, AppMessages.text("ui.main.supplier"), "supplier.png"), // ID 4
                new ModuleMetadata(8, AppMessages.text("ui.main.promotion"), "discount.png"), // ID 8
                new ModuleMetadata(5, AppMessages.text("ui.main.sales"), "invoice.png"), // ID 5: Module quan trọng nhất
                new ModuleMetadata(6, AppMessages.text("ui.import.purchase"), "import.png"), // ID 6
                new ModuleMetadata(9, AppMessages.text("ui.main.role"), "role.png"), // ID 9
                new ModuleMetadata(10, AppMessages.text("ui.main.statistics"), "statistical.png")); // ID 10

        // 2. Lọc và tạo Button dựa trên quyền thực tế trong Session
        for (ModuleMetadata meta : allModules) {
            // Module 0 luôn hiện, các module khác phải có ID trong allowedModules của DTO
            if (meta.id() == 0 || meta.id() == -1 || sessionService.hasModuleAccess(meta.id())) {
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
        Button btn = new Button(text);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setPrefHeight(38);
        btn.getStyleClass().add("nav-btn");

        String imagePath = "/images/icon/" + iconPath;
        try {
            InputStream is = getClass().getResourceAsStream(imagePath);
            if (is != null) {
                Image image = new Image(is);
                ImageView iconView = new ImageView(image);
                iconView.setFitWidth(19);
                iconView.setFitHeight(19);
                iconView.setPreserveRatio(true);
                btn.setGraphic(iconView);
            } else {
                log.warn("Không tìm thấy icon tại: {}", imagePath);
            }
        } catch (Exception e) {
            log.error("Lỗi khi nạp ảnh icon: " + iconPath, e);
        }

        btn.setOnAction(event -> action.run());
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
            FXMLLoader loader = UiUtils.gI().createFXMLLoader(fxmlFile);
            Pane newContent = loader.load();

            // Anchor để nội dung con dãn đều theo mainContent
            AnchorPane.setTopAnchor(newContent, 0.0);
            AnchorPane.setBottomAnchor(newContent, 0.0);
            AnchorPane.setLeftAnchor(newContent, 0.0);
            AnchorPane.setRightAnchor(newContent, 0.0);

            mainContent.getChildren().setAll(newContent);
        } catch (IOException e) {
            log.error("Lỗi tải giao diện: " + fxmlFile, e);
        }
    }
}
