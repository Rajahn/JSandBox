package com.jsandbox.runtime;

/**
 * Indicates user code violates sandbox security rules.
 */
public final class SecurityViolationException extends Exception {
    public SecurityViolationException(String message) {
        super(message);
    }
}
