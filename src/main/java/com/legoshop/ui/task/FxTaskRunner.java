package com.legoshop.ui.task;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

import jakarta.annotation.PreDestroy;
import javafx.concurrent.Task;
import org.springframework.stereotype.Component;

@Component
public final class FxTaskRunner {
    private final ExecutorService executor = Executors.newFixedThreadPool(10, work -> {
        Thread thread = new Thread(work, "desktop-task");
        thread.setDaemon(true);
        return thread;
    });

    public <T> void submit(Callable<T> work, Consumer<T> success, Consumer<Throwable> failure) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(event -> success.accept(task.getValue()));
        task.setOnFailed(event -> failure.accept(task.getException()));
        try {
            executor.execute(task);
        } catch (RejectedExecutionException error) {
            failure.accept(error);
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
