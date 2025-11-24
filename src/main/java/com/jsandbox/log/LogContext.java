package com.jsandbox.log;

import com.jsandbox.model.LogMode;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Encapsulates log handling per task for different modes.
 */
public final class LogContext implements AutoCloseable {
    private final LogMode mode;
    private final LogCollector collector;
    private final LogStream stream;
    private final TaskScopedOutput.Scope scope;

    private LogContext(LogMode mode,
                       LogCollector collector,
                       LogStream stream,
                       TaskScopedOutput.Scope scope) {
        this.mode = mode;
        this.collector = collector;
        this.stream = stream;
        this.scope = scope;
    }

    public static LogContext create(LogMode mode, LogStreamRegistry registry, LogRepository repository, String taskId) {
        LogMode resolved = mode == null ? LogMode.NONE : mode;
        TaskScopedOutput.install();
        switch (resolved) {
            case PULL: {
                LogCollector collector = LogCollector.attach(resolved);
                return new LogContext(resolved, collector, null, () -> {
                });
            }
            case STREAM: {
                LogStream stream = new LogStream();
                TaskScopedOutput.Scope scope = TaskScopedOutput.install().attach(stream.asPrintStream());
                if (registry != null && taskId != null) {
                    registry.register(taskId, stream);
                }
                if (repository != null && taskId != null) {
                    repository.append(taskId, List.of());
                }
                return new LogContext(resolved, null, stream, scope);
            }
            default:
                return new LogContext(resolved, null, null, () -> {
                });
        }
    }

    public List<String> logs() {
        if (mode == LogMode.PULL && collector != null) {
            return collector.logs();
        }
        return Collections.emptyList();
    }

    public LogStream stream() {
        return stream;
    }

    @Override
    public void close() {
        scope.close();
        if (collector != null) {
            collector.close();
        }
        if (stream != null) {
            stream.close();
        }
    }
}
