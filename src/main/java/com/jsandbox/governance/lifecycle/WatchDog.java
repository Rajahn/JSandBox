package com.jsandbox.governance.lifecycle;

import com.jsandbox.model.TaskStatus;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Schedules forced cancellation of tasks that exceed timeout.
 */
public final class WatchDog {
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "jsandbox-watchdog");
        t.setDaemon(true);
        return t;
    });
    private final TaskStatusTracker tracker;
    private final Map<String, ScheduledFuture<?>> scheduled = new ConcurrentHashMap<>();

    public WatchDog(TaskStatusTracker tracker) {
        this.tracker = tracker;
    }

    public void watch(String taskId, Future<?> future, long timeoutMs) {
        ScheduledFuture<?> handle = scheduler.schedule(() -> {
            if (!future.isDone()) {
                future.cancel(true);
                tracker.updateStatus(taskId, TaskStatus.TIMEOUT);
            }
        }, timeoutMs, TimeUnit.MILLISECONDS);
        scheduled.put(taskId, handle);
    }

    public void cancel(String taskId) {
        ScheduledFuture<?> handle = scheduled.remove(taskId);
        if (handle != null) {
            handle.cancel(false);
        }
    }

    public void shutdown() {
        scheduler.shutdownNow();
    }
}
