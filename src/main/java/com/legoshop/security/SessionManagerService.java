package com.legoshop.security;

import java.util.ArrayList;
import java.util.List;

import com.legoshop.dto.EmployeeSessionDTO;
import com.legoshop.enums.PermissionKey;
import com.legoshop.repository.AccountSessionRepository;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.UiUtils;
import javafx.application.Platform;
import javafx.stage.Stage;
import javafx.stage.Window;

public class SessionManagerService {
    private static final SessionManagerService INSTANCE = new SessionManagerService();
    private volatile EmployeeSessionDTO currentSession;

    private SessionManagerService() {
    }

    public static SessionManagerService getInstance() {
        return INSTANCE;
    }

    public EmployeeSessionDTO currentSession() {
        return currentSession;
    }

    // Khi Login thành công, gọi hàm này để nạp "thẻ" vào máy
    public void login(EmployeeSessionDTO session) {
        this.currentSession = session;
    }

    public void logout() {
        var previous = currentSession;
        currentSession = null;
        if (previous != null && previous.getSessionId() != null) {
            TaskUtil.executeAsync(() -> {
                AccountSessionRepository.release(previous.getAccountId(), previous.getSessionId());
                return null;
            }, ignored -> {});
        }
    }

    // --- CÁC HÀM CHECK QUYỀN BÂY GIỜ CỰC GỌN ---

    public boolean hasPermission(PermissionKey permissionKey) {
        var session = currentSession;
        if (session == null || permissionKey == null)
            return false;
        // Check thẳng trong List Permission của DTO
        return session.getPermissions().contains(permissionKey.name());
    }

    public boolean hasModuleAccess(int moduleId) {
        if (currentSession == null)
            return false;
        // Check trong List ModuleId của DTO
        return currentSession.getAllowedModuleIds().contains(moduleId);
    }

    public int employeeLoginId() {
        var session = currentSession;
        return session != null ? session.getEmployeeId() : -1;
    }

    public String getLoggedName() {
        var session = currentSession;
        return session != null ? session.getFullName() : "Guest";
    }

    public String getRoleName() {
        var session = currentSession;
        return session != null ? session.getRoleName() : "No Role";
    }

    public int employeeRoleId() {
        var session = currentSession;
        return session != null ? session.getRoleId() : -1;
    }

    public int employeePositionId() {
        var session = currentSession;
        return session != null ? session.getPositionId() : -1;
    }

    public String getPositionName() {
        var session = currentSession;
        return session != null ? session.getPositionName() : "No Position";
    }

    public void forceLogout(String customMessage) {
        forceLogout(currentSession, customMessage);
    }

    public void forceLogout(EmployeeSessionDTO expectedSession, String message) {
        Platform.runLater(() -> {
            if (expectedSession == null || currentSession != expectedSession) {
                return;
            }
            logout();
            returnToLogin(message == null ? AppMessages.REQUEST_RELOGIN : message);
        });
    }

    public void normalLogout() {
        EmployeeSessionDTO expectedSession = currentSession;
        Platform.runLater(() -> {
            if (expectedSession == null || currentSession != expectedSession) {
                return;
            }
            logout();
            returnToLogin(AppMessages.LOGOUT_SUCCESS);
        });
    }

    private void returnToLogin(String message) {
        List<Window> previousWindows = new ArrayList<>(Window.getWindows());
        Stage login = UiUtils.gI().openStage1("/GUI/LoginUI.fxml", AppMessages.text("ui.sessionmanager.login"));
        for (Window window : previousWindows) {
            if (window instanceof Stage stage) {
                stage.close();
            }
        }
        if (login != null) {
            NotificationUtils.showToast(login, message);
        }
    }

    // Overload để dùng cho các trường hợp logout ép buộc thông thường (không có tin
    // nhắn riêng)
    public void forceLogout() {
        forceLogout(null);
    }

    // Giữ nguyên logic canManage nhưng dùng dữ liệu từ DTO
    public boolean canManage() {
        var session = currentSession;
        if (session == null)
            return false;
        for (Integer mid : session.getAllowedModuleIds()) {
            if (mid != 5 && mid != 6)
                return true;
        }
        return false;
    }
}
