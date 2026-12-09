package com.legoshop.ui.component;

import com.legoshop.dto.BUSResult;
import com.legoshop.enums.PermissionKey;
import com.legoshop.ui.UiUtils;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.util.AppMessages;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.util.function.Function;

public final class ConfirmedAction {
    private ConfirmedAction() {
    }

    public static <T> void run(Button button, StackPane overlay, T selected, String missingSelection,
            String confirmation, PermissionKey permission, Function<T, BUSResult> action, Runnable refresh) {
        if (button.isDisabled()) {
            return;
        }
        if (selected == null) {
            NotificationUtils.showErrorAlert(missingSelection, AppMessages.DIALOG_TITLE);
            return;
        }
        button.setDisable(true);
        boolean submitted = false;
        try {
            if (!UiUtils.gI().showConfirmAlert(confirmation, AppMessages.DIALOG_TITLE_CONFIRM)) {
                return;
            }
            TaskUtil.executeSecure(overlay, permission, () -> action.apply(selected), result -> {
                if (button.getScene() != null && button.getScene().getWindow() instanceof Stage stage) {
                    NotificationUtils.showToast(stage, result.getMessage());
                    refresh.run();
                }
            }, TaskUtil::showFailure, () -> button.setDisable(false));
            submitted = true;
        } finally {
            if (!submitted) {
                button.setDisable(false);
            }
        }
    }

    /**
     * Runs a confirmed action anchored to any scene Node (e.g. TableView) for inline row-action buttons.
     */
    public static <T> void run(Node anchor, StackPane overlay, T selected, String missingSelection,
            String confirmation, PermissionKey permission, Function<T, BUSResult> action, Runnable refresh) {
        if (selected == null) {
            NotificationUtils.showErrorAlert(missingSelection, AppMessages.DIALOG_TITLE);
            return;
        }
        if (!UiUtils.gI().showConfirmAlert(confirmation, AppMessages.DIALOG_TITLE_CONFIRM)) {
            return;
        }
        TaskUtil.executeSecure(overlay, permission, () -> action.apply(selected), result -> {
            if (anchor != null && anchor.getScene() != null && anchor.getScene().getWindow() instanceof Stage stage) {
                NotificationUtils.showToast(stage, result.getMessage());
            }
            refresh.run();
        }, TaskUtil::showFailure, () -> {
        });
    }
}
