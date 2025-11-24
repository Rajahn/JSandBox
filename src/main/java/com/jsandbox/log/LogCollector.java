package com.jsandbox.log;

import com.jsandbox.model.LogMode;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Simple log collector that can capture stdout/err for pull mode using task-scoped streams.
 */
public final class LogCollector implements AutoCloseable {
    private final LogMode mode;
    private final ByteArrayOutputStream buffer;
    private final PrintStream captureStream;
    private final TaskScopedOutput.Scope scope;

    private LogCollector(LogMode mode) {
        this.mode = mode == null ? LogMode.NONE : mode;
        if (LogMode.PULL.equals(this.mode)) {
            this.buffer = new ByteArrayOutputStream();
            this.captureStream = new PrintStream(buffer, true, StandardCharsets.UTF_8);
            this.scope = TaskScopedOutput.install().attach(this.captureStream);
        } else {
            this.buffer = null;
            this.captureStream = null;
            this.scope = () -> {
            };
        }
    }

    public static LogCollector attach(LogMode mode) {
        return new LogCollector(mode);
    }

    public List<String> logs() {
        if (!LogMode.PULL.equals(mode) || buffer == null) {
            return Collections.emptyList();
        }
        String content = buffer.toString(StandardCharsets.UTF_8);
        String[] lines = content.split("\\r?\\n");
        List<String> result = new ArrayList<>();
        for (String line : lines) {
            if (!line.isEmpty()) {
                result.add(line);
            }
        }
        return result;
    }

    @Override
    public void close() {
        scope.close();
        if (captureStream != null) {
            captureStream.close();
        }
    }
}
