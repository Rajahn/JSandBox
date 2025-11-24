package com.jsandbox.gateway;

import com.jsandbox.model.TaskRequest;

/**
 * Placeholder for REST/SSE contracts so tests can reference entry types without pulling frameworks.
 */
public final class GatewayContracts {
    private GatewayContracts() {
    }

    public static final String TASK_SUBMIT_PATH = "/api/tasks";
    public static final String TASK_STATUS_PATH = "/api/tasks/{taskId}";

    public static boolean isStream(TaskRequest request) {
        return request.getLogMode() != null && request.getLogMode().name().equals("STREAM");
    }
}
