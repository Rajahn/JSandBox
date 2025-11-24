package com.jsandbox.log;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry for active STREAM log channels keyed by taskId.
 */
public final class LogStreamRegistry {
    private final Map<String, LogStream> active = new ConcurrentHashMap<>();

    public void register(String taskId, LogStream stream) {
        if (taskId != null && stream != null) {
            active.put(taskId, stream);
        }
    }

    public LogStream get(String taskId) {
        return taskId == null ? null : active.get(taskId);
    }

    public void unregister(String taskId) {
        if (taskId != null) {
            active.remove(taskId);
        }
    }
}
