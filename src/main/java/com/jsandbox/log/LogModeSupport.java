package com.jsandbox.log;

import com.jsandbox.model.LogMode;

/**
 * Guardrails for log handling modes.
 */
public final class LogModeSupport {
    private LogModeSupport() {
    }

    public static boolean isStreaming(LogMode mode) {
        return LogMode.STREAM.equals(mode);
    }

    public static boolean isPull(LogMode mode) {
        return LogMode.PULL.equals(mode);
    }
}
