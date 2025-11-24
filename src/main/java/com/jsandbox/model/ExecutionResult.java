package com.jsandbox.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Task outcome structure.
 */
public final class ExecutionResult {
    private final String taskId;
    private final TaskStatus status;
    private final String returnValue;
    private final long durationMs;
    private final List<String> logs;
    private final String errorMessage;

    private ExecutionResult(Builder builder) {
        this.taskId = builder.taskId;
        this.status = builder.status;
        this.returnValue = builder.returnValue;
        this.durationMs = builder.durationMs;
        this.logs = Collections.unmodifiableList(new ArrayList<>(builder.logs));
        this.errorMessage = builder.errorMessage;
    }

    public String getTaskId() {
        return taskId;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public String getReturnValue() {
        return returnValue;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public List<String> getLogs() {
        return logs;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String taskId;
        private TaskStatus status = TaskStatus.QUEUED;
        private String returnValue;
        private long durationMs;
        private List<String> logs = new ArrayList<>();
        private String errorMessage;

        public Builder taskId(String taskId) {
            this.taskId = taskId;
            return this;
        }

        public Builder status(TaskStatus status) {
            this.status = status;
            return this;
        }

        public Builder returnValue(String returnValue) {
            this.returnValue = returnValue;
            return this;
        }

        public Builder durationMs(long durationMs) {
            this.durationMs = durationMs;
            return this;
        }

        public Builder logs(List<String> logs) {
            this.logs = logs == null ? new ArrayList<>() : new ArrayList<>(logs);
            return this;
        }

        public Builder errorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
            return this;
        }

        public ExecutionResult build() {
            if (taskId == null || taskId.trim().isEmpty()) {
                throw new IllegalArgumentException("taskId is required");
            }
            if (status == null) {
                status = TaskStatus.FAILED;
            }
            if (logs == null) {
                logs = new ArrayList<>();
            }
            return new ExecutionResult(this);
        }
    }
}
