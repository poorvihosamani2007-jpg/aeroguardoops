package com.aeroguard.util;

import javafx.application.Platform;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Concurrency utility executing JDBC queries, report exports, and initialization tasks on
 * a dedicated background ExecutorService thread pool so the JavaFX UI never freezes.
 */
public final class AsyncTaskRunner {

    private final ExecutorService pool;

    public AsyncTaskRunner() {
        AtomicInteger counter = new AtomicInteger(1);
        this.pool = Executors.newFixedThreadPool(4, runnable -> {
            Thread t = new Thread(runnable, "AeroGuard-Worker-" + counter.getAndIncrement());
            t.setDaemon(true);
            return t;
        });
    }

    public <T> void runAsync(Callable<T> backgroundTask,
                             Consumer<T> onSuccessUi,
                             Consumer<Throwable> onErrorUi) {
        pool.submit(() -> {
            try {
                T result = backgroundTask.call();
                if (onSuccessUi != null) {
                    Platform.runLater(() -> onSuccessUi.accept(result));
                }
            } catch (Throwable ex) {
                if (onErrorUi != null) {
                    Platform.runLater(() -> onErrorUi.accept(ex));
                }
            }
        });
    }

    public void runAsync(Runnable backgroundTask,
                         Runnable onSuccessUi,
                         Consumer<Throwable> onErrorUi) {
        pool.submit(() -> {
            try {
                backgroundTask.run();
                if (onSuccessUi != null) {
                    Platform.runLater(onSuccessUi);
                }
            } catch (Throwable ex) {
                if (onErrorUi != null) {
                    Platform.runLater(() -> onErrorUi.accept(ex));
                }
            }
        });
    }

    public void shutdown() {
        pool.shutdownNow();
    }
}
