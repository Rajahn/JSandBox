package com.jsandbox.governance.lifecycle;

import com.jsandbox.model.TaskStatus;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Tracks task statuses and notifies listeners.
 */
public final class TaskStatusTracker {
    private final Map<String, TaskStatus> statuses = new ConcurrentHashMap<>();
    private final List<TaskStatusListener> listeners = new CopyOnWriteArrayList<>();

    public void updateStatus(String taskId, TaskStatus status) {
        Objects.requireNonNull(taskId, "taskId");
        Objects.requireNonNull(status, "status");
        statuses.put(taskId, status);
        for (TaskStatusListener listener : listeners) {
            listener.onStatusChange(taskId, status);
        }
    }

    public TaskStatus getStatus(String taskId) {
        return statuses.get(taskId);
    }

    public void registerListener(TaskStatusListener listener) {
        listeners.add(listener);
    }
}
