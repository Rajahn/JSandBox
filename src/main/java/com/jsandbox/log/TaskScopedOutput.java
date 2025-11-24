package com.jsandbox.log;

import java.io.PrintStream;

/**
 * Installs task-scoped stdout/stderr to allow per-task redirection.
 */
public final class TaskScopedOutput {
    private static volatile TaskScopedOutput instance;

    private final TaskScopedPrintStream scopedOut;
    private final TaskScopedPrintStream scopedErr;

    private TaskScopedOutput(PrintStream originalOut, PrintStream originalErr) {
        this.scopedOut = new TaskScopedPrintStream(originalOut);
        this.scopedErr = new TaskScopedPrintStream(originalErr);
        System.setOut(scopedOut);
        System.setErr(scopedErr);
    }

    public static TaskScopedOutput install() {
        if (instance == null) {
            synchronized (TaskScopedOutput.class) {
                if (instance == null) {
                    instance = new TaskScopedOutput(System.out, System.err);
                }
            }
        }
        return instance;
    }

    public Scope attach(PrintStream stream) {
        TaskScopedPrintStream.Handle outHandle = scopedOut.attach(stream);
        TaskScopedPrintStream.Handle errHandle = scopedErr.attach(stream);
        return () -> {
            errHandle.close();
            outHandle.close();
        };
    }

    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }
}
