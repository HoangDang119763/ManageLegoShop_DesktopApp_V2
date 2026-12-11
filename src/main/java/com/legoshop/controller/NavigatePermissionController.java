package com.legoshop.controller;

import com.legoshop.enums.PermissionKey;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.UiUtils;
import javafx.animation.ParallelTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class NavigatePermissionController {
    @FXML
    private Pane pItemPermissionSelling, pItemPermissionHrManage, pItemPermissionAuth;
    @FXML
    private Button closeBtn, logoutBtn;
    @FXML
    private Label lblWelcomeUser;

    // Init
    @FXML
    public void initialize() {
        loadWelcomeHeader();
        hideButtonWithoutPermission();
        setupEventHandlers();
    }

    private void loadWelcomeHeader() {
        if (lblWelcomeUser == null) {
            return;
        }
        SessionManagerService session = SessionManagerService.getInstance();
        String name = session != null && session.getLoggedName() != null ? session.getLoggedName() : "";
        String role = session != null && session.getPositionName() != null ? session.getPositionName() : "";
        if (!name.isBlank() && !role.isBlank()) {
            lblWelcomeUser.setText(AppMessages.text("ui.navigatepermission.welcome") + name + " (" + role + ")");
        } else if (!name.isBlank()) {
            lblWelcomeUser.setText(AppMessages.text("ui.navigatepermission.welcome") + name);
        }
    }

    // Exit form
    private void setupEventHandlers() {
        if (logoutBtn != null) {
            logoutBtn.setOnAction(e -> {
                if (!UiUtils.gI().showConfirmAlert(AppMessages.LOGOUT_CONFIRM, AppMessages.DIALOG_TITLE_CONFIRM))
                    return;
                SessionManagerService.getInstance().logout();
                ExitForm();
            });
        }
        closeBtn.setOnMouseClicked(e -> {
            if (UiUtils.gI().showConfirmAlert(AppMessages.text("navigation.exit.confirm"), AppMessages.DIALOG_TITLE_CONFIRM)) {
                Platform.exit();
                System.exit(0);
            }
        });
        pItemPermissionSelling.setOnMouseClicked(e -> openSelling());
        pItemPermissionHrManage.setOnMouseClicked(e -> openHrManage());
        pItemPermissionAuth.setOnMouseClicked(e -> openManage());

    }

    private void ExitForm() {
        UiUtils.gI().openStage("/GUI/LoginUI.fxml", AppMessages.text("ui.app.login"));
        Platform.runLater(this::handleClose);
    }

    private void openSelling() {
        if (!canOpenSelling()) {
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
            return;
        }
        openScreen("/GUI/SellingProduct.fxml", AppMessages.text("ui.main.sales"));
    }

    @FXML
    private void openHrManage() {
        if (!canOpenHrManage()) {
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
            return;
        }
        openScreen("/GUI/HrMainUI.fxml", AppMessages.text("ui.navigatepermission.employee.and.account"));
    }

    @FXML
    private void openManage() {
        if (!canOpenManage()) {
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
            return;
        }
        openScreen("/GUI/MainUI.fxml", "Lego Store");
    }

    private void openScreen(String fxml, String title) {
        if (UiUtils.gI().openStage1(fxml, title) != null) {
            handleClose();
        } else {
            NotificationUtils.showErrorAlert(AppMessages.text("navigation.open-screen.error"), AppMessages.DIALOG_TITLE);
        }
    }

    private void handleClose() {
        if (closeBtn.getScene() != null && closeBtn.getScene().getWindow() != null) {
            Stage stage = (Stage) closeBtn.getScene().getWindow();
            stage.close();
        }
    }

    public void hideButtonWithoutPermission() {
        applyAccessState(pItemPermissionSelling, canOpenSelling());
        applyAccessState(pItemPermissionHrManage, canOpenHrManage());
        applyAccessState(pItemPermissionAuth, canOpenManage());
    }

    private void applyAccessState(Pane pane, boolean allowed) {
        pane.setDisable(!allowed);
        pane.setOpacity(allowed ? 1.0 : 0.3);
    }

    private boolean canOpenSelling() {
        return SessionManagerService.getInstance().hasPermission(PermissionKey.INVOICE_INSERT);
    }

    private boolean canOpenHrManage() {
        return hasAnyModuleAccess(1);
    }

    private boolean canOpenManage() {
        return hasAnyModuleAccess(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
    }

    private boolean hasAnyModuleAccess(int... moduleIds) {
        SessionManagerService session = SessionManagerService.getInstance();
        for (int moduleId : moduleIds) {
            if (session.hasModuleAccess(moduleId))
                return true;
        }
        return false;
    }

}
