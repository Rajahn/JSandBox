package com.jsandbox.log;

import java.util.Collections;
import java.util.List;

/**
 * Represents a slice of logs plus the next cursor position.
 */
public final class LogSlice {
    private final List<String> lines;
    private final long nextCursor;
    private final boolean terminal;

    public LogSlice(List<String> lines, long nextCursor, boolean terminal) {
        this.lines = lines == null ? Collections.emptyList() : Collections.unmodifiableList(lines);
        this.nextCursor = nextCursor;
        this.terminal = terminal;
    }

    public List<String> getLines() {
        return lines;
    }

    public long getNextCursor() {
        return nextCursor;
    }

    public boolean isTerminal() {
        return terminal;
    }
}
