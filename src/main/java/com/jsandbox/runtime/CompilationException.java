package com.jsandbox.runtime;

/**
 * Signals compilation failure for dynamic tasks.
 */
public final class CompilationException extends Exception {
    public CompilationException(String message) {
        super(message);
    }
}
