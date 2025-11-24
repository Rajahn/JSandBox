package com.jsandbox.log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory log storage to support cursors, batching, and replay.
 */
public final class LogRepository {
    private static final int MAX_LINES_PER_TASK = 10_000;

    private final Map<String, List<String>> store = new ConcurrentHashMap<>();

    public void append(String taskId, List<String> lines) {
        if (taskId == null || lines == null || lines.isEmpty()) {
            return;
        }
        store.compute(taskId, (k, existing) -> {
            List<String> target = existing == null ? new ArrayList<>() : new ArrayList<>(existing);
            target.addAll(lines);
            if (target.size() > MAX_LINES_PER_TASK) {
                int excess = target.size() - MAX_LINES_PER_TASK;
                target = new ArrayList<>(target.subList(excess, target.size()));
            }
            return target;
        });
    }

    public LogSlice slice(String taskId, long fromCursor, boolean terminal) {
        List<String> existing = store.get(taskId);
        if (existing == null) {
            return new LogSlice(Collections.emptyList(), fromCursor, terminal);
        }
        int start = (int) Math.max(0, Math.min(fromCursor, existing.size()));
        List<String> slice = existing.subList(start, existing.size());
        return new LogSlice(new ArrayList<>(slice), existing.size(), terminal);
    }
}
