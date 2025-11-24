package com.jsandbox.log;

import java.io.OutputStream;
import java.io.PrintStream;

/**
 * A PrintStream that delegates writes to a thread-local target when set, otherwise to a fallback.
 * Enables task-scoped stdout/stderr without global contention.
 */
final class TaskScopedPrintStream extends PrintStream {
    private final InheritableThreadLocal<PrintStream> delegate = new InheritableThreadLocal<>();
    private final PrintStream fallback;

    TaskScopedPrintStream(PrintStream fallback) {
        super(fallback);
        this.fallback = fallback;
    }

    TaskScopedPrintStream(OutputStream out) {
        super(out);
        this.fallback = null;
    }

    @Override
    public void write(int b) {
        current().write(b);
    }

    @Override
    public void write(byte[] buf, int off, int len) {
        current().write(buf, off, len);
    }

    @Override
    public void flush() {
        current().flush();
    }

    Handle attach(PrintStream stream) {
        PrintStream previous = delegate.get();
        delegate.set(stream);
        return () -> {
            if (previous == null) {
                delegate.remove();
            } else {
                delegate.set(previous);
            }
            stream.flush();
        };
    }

    private PrintStream current() {
        PrintStream ps = delegate.get();
        return ps != null ? ps : fallback;
    }

    interface Handle extends AutoCloseable {
        @Override
        void close();
    }
}
