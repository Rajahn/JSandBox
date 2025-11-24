package com.jsandbox.runtime;

import java.util.Collections;
import java.util.Map;

/**
 * Holds compilation artifacts.
 */
final class CompilationResult {
    private final String primaryClassName;
    private final Map<String, byte[]> byteCodes;

    CompilationResult(String primaryClassName, Map<String, byte[]> byteCodes) {
        this.primaryClassName = primaryClassName;
        this.byteCodes = Collections.unmodifiableMap(byteCodes);
    }

    String getPrimaryClassName() {
        return primaryClassName;
    }

    Map<String, byte[]> getByteCodes() {
        return byteCodes;
    }
}
