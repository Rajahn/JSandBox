package com.jsandbox.runtime;

import com.jsandbox.model.TaskRequest;
import com.jsandbox.model.TaskType;

import java.util.Arrays;
import java.util.List;

/**
 * Very lightweight blacklist-based validator to reject obvious dangerous calls.
 */
final class SecurityChecker {
    private static final List<String> BLOCKED_SNIPPETS = Arrays.asList(
            "System.exit",
            "Runtime.getRuntime().exec",
            "java.lang.ProcessBuilder"
    );

    void validate(TaskRequest request) throws SecurityViolationException {
        if (request.getType() != TaskType.JAVA_SOURCE) {
            // For JAR we rely on external policy (e.g., pre-scanned), keep noop here.
            return;
        }
        String content = request.getContent();
        for (String token : BLOCKED_SNIPPETS) {
            if (content.contains(token)) {
                throw new SecurityViolationException("Blocked usage detected: " + token);
            }
        }
    }
}
