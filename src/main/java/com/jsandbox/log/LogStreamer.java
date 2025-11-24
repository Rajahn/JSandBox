package com.jsandbox.log;

import java.util.Collections;
import java.util.List;

/**
 * Poll-based streamer suitable for wiring to SSE/WebFlux handlers.
 */
public final class LogStreamer {
    private final LogStreamRegistry registry;
    private final LogRepository repository;

    public LogStreamer(LogStreamRegistry registry, LogRepository repository) {
        this.registry = registry;
        this.repository = repository;
    }

    /**
     * Drain available log lines for a task. Intended to be called repeatedly.
     */
    public List<String> poll(String taskId) {
        LogStream stream = registry.get(taskId);
        if (stream == null) {
            return Collections.emptyList();
        }
        List<String> lines = stream.drain();
        repository.append(taskId, lines);
        return lines;
    }

    public LogSlice poll(String taskId, long cursor, boolean terminal) {
        LogSlice slice = repository.slice(taskId, cursor, terminal);
        List<String> fresh = poll(taskId);
        if (!fresh.isEmpty()) {
            slice = repository.slice(taskId, cursor, terminal);
        }
        return slice;
    }
}
