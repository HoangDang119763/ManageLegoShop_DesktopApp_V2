package com.legoshop.ui.task;

import com.legoshop.dto.BUSResult;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.enums.PermissionKey;
import com.legoshop.security.SecureExecutor;
import com.legoshop.security.SessionManagerService;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.util.AppMessages;
import javafx.animation.PauseTransition;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** JavaFX-facing adapter for existing controllers. Call from the FX application thread. */
public final class TaskUtil {
    private static final Logger log = LoggerFactory.getLogger(TaskUtil.class);
    private static final Map<StackPane, Integer> activeOverlays = new IdentityHashMap<>();
    private static final long MIN_LOADING_MS = 200;
    private static FxTaskRunner runner;

    private TaskUtil() {
    }

    public static void configure(FxTaskRunner taskRunner) {
        runner = Objects.requireNonNull(taskRunner);
    }

    public static void executeSecure(StackPane overlay, PermissionKey key, Supplier<BUSResult> action,
            Consumer<BUSResult> onSuccess) {
        executeSecure(overlay, key, action, onSuccess, TaskUtil::showFailure);
    }

    public static void executeSecure(StackPane overlay, PermissionKey key, Supplier<BUSResult> action,
            Consumer<BUSResult> onSuccess, Consumer<Throwable> onError) {
        executeSecure(overlay, key, action, onSuccess, onError, () -> {});
    }

    public static void executeSecure(StackPane overlay, PermissionKey key, Supplier<BUSResult> action,
            Consumer<BUSResult> onSuccess, Consumer<Throwable> onError, Runnable onFinished) {
        var sessions = SessionManagerService.getInstance();
        var submittedSession = sessions.currentSession();
        execute(overlay, () -> SecureExecutor.executeSafeBusResult(submittedSession, key, action), result -> {
            if (sessions.currentSession() != submittedSession) {
                return;
            }
            if (result != null && result.getCode() == BUSOperationResult.REQUIRE_RELOGIN) {
                sessions.forceLogout(submittedSession, result.getMessage());
                return;
            }
            if (result == null || result.getCode() == BUSOperationResult.DB_ERROR) {
                log.warn("Secured operation returned a database failure: {}", key);
            }
            deliver(result, onSuccess, onError);
        }, error -> {
            if (sessions.currentSession() == submittedSession) {
                onError.accept(error);
            }
        }, onFinished);
    }

    public static void executePublic(StackPane overlay, Supplier<BUSResult> action, Consumer<BUSResult> onSuccess) {
        executePublic(overlay, action, onSuccess, () -> {});
    }

    public static void executePublic(StackPane overlay, Supplier<BUSResult> action,
            Consumer<BUSResult> onSuccess, Runnable onFinished) {
        var sessions = SessionManagerService.getInstance();
        var submittedSession = sessions.currentSession();
        execute(overlay, () -> SecureExecutor.executePublicBUSResult(() -> {
            if (sessions.currentSession() != submittedSession
                    || (submittedSession != null && !SecureExecutor.isActiveSession(submittedSession))) {
                return new BUSResult(BUSOperationResult.REQUIRE_RELOGIN, AppMessages.FORCE_RELOGIN);
            }
            return action.get();
        }), result -> {
            if (sessions.currentSession() != submittedSession) {
                return;
            }
            if (submittedSession != null && result != null && result.getCode() == BUSOperationResult.REQUIRE_RELOGIN) {
                sessions.forceLogout(submittedSession, result.getMessage());
                return;
            }
            deliver(result, onSuccess, TaskUtil::showFailure);
        }, TaskUtil::showFailure, onFinished);
    }

    public static <T> void executeAsync(Callable<T> work, Consumer<T> onSuccess) {
        execute(null, work, onSuccess, error -> {}, () -> {});
    }

    private static <T> void execute(StackPane overlay, Callable<T> work,
            Consumer<T> onSuccess, Consumer<Throwable> onError, Runnable onFinished) {
        FxTaskRunner taskRunner = Objects.requireNonNull(runner, "JavaFX task runner is not configured");
        long started = System.nanoTime();
        if (overlay != null) {
            activeOverlays.merge(overlay, 1, Integer::sum);
            overlay.setVisible(true);
        }
        taskRunner.submit(work,
                result -> finish(overlay, started, onFinished, () -> onSuccess.accept(result)),
                error -> {
                    log.error("Background task failed after {} ms",
                            TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started), error);
                    finish(overlay, started, onFinished, () -> onError.accept(error));
                });
    }

    private static void finish(StackPane overlay, long started, Runnable onFinished, Runnable callback) {
        Runnable complete = () -> {
            if (overlay != null && activeOverlays.computeIfPresent(overlay, (key, count) ->
                    count == 1 ? null : count - 1) == null) {
                overlay.setVisible(false);
            }
            try {
                callback.run();
            } finally {
                onFinished.run();
            }
        };
        long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        if (overlay != null && elapsed < MIN_LOADING_MS) {
            PauseTransition delay = new PauseTransition(Duration.millis(MIN_LOADING_MS - elapsed));
            delay.setOnFinished(event -> complete.run());
            delay.play();
        } else {
            complete.run();
        }
    }

    private static void deliver(BUSResult result, Consumer<BUSResult> onSuccess, Consumer<Throwable> onError) {
        if (result != null && result.isSuccess()) {
            onSuccess.accept(result);
        } else {
            onError.accept(new OperationFailure(result));
        }
    }

    public static void showFailure(Throwable failure) {
        String title = AppMessages.text("ui.taskutil.error");
        if (failure instanceof OperationFailure operation) {
            title = switch (operation.code) {
                case UNAUTHORIZED -> AppMessages.text("ui.taskutil.none");
                case DB_ERROR -> AppMessages.text("ui.taskutil.error.data");
                default -> AppMessages.text("ui.taskutil.no.success");
            };
        }
        NotificationUtils.showErrorAlert(failure.getMessage() == null ? AppMessages.UNKNOWN_ERROR
                : failure.getMessage(), title);
    }

    private static final class OperationFailure extends RuntimeException {
        private final BUSOperationResult code;

        private OperationFailure(BUSResult result) {
            super(result == null || result.getMessage() == null ? AppMessages.UNKNOWN_ERROR : result.getMessage());
            code = result == null ? BUSOperationResult.DB_ERROR : result.getCode();
        }
    }
}
