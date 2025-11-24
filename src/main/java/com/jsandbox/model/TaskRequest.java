package com.jsandbox.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Incoming task contract.
 */
public final class TaskRequest {
    private final String taskId;
    private final TaskType type;
    private final String content;
    private final String entryMethod;
    private final EntryType entryType;
    private final List<String> entryArgs;
    private final int weight;
    private final LogMode logMode;
    private final Integer timeoutMs;
    private final List<String> dependencies;

    private TaskRequest(Builder builder) {
        this.taskId = builder.taskId;
        this.type = builder.type;
        this.content = builder.content;
        this.entryMethod = builder.entryMethod;
        this.entryType = builder.entryType;
        this.entryArgs = Collections.unmodifiableList(new ArrayList<>(builder.entryArgs));
        this.weight = builder.weight;
        this.logMode = builder.logMode;
        this.timeoutMs = builder.timeoutMs;
        this.dependencies = Collections.unmodifiableList(new ArrayList<>(builder.dependencies));
    }

    public String getTaskId() {
        return taskId;
    }

    public TaskType getType() {
        return type;
    }

    public String getContent() {
        return content;
    }

    public String getEntryMethod() {
        return entryMethod;
    }

    public EntryType getEntryType() {
        return entryType;
    }

    public List<String> getEntryArgs() {
        return entryArgs;
    }

    public int getWeight() {
        return weight;
    }

    public LogMode getLogMode() {
        return logMode;
    }

    public Integer getTimeoutMs() {
        return timeoutMs;
    }

    public List<String> getDependencies() {
        return dependencies;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String taskId;
        private TaskType type;
        private String content;
        private String entryMethod = "main";
        private EntryType entryType = EntryType.MAIN_METHOD;
        private List<String> entryArgs = new ArrayList<>();
        private int weight = 1;
        private LogMode logMode = LogMode.STREAM;
        private Integer timeoutMs;
        private List<String> dependencies = new ArrayList<>();

        public Builder taskId(String taskId) {
            this.taskId = taskId;
            return this;
        }

        public Builder type(TaskType type) {
            this.type = type;
            return this;
        }

        public Builder content(String content) {
            this.content = content;
            return this;
        }

        public Builder entryMethod(String entryMethod) {
            this.entryMethod = entryMethod;
            return this;
        }

        public Builder entryType(EntryType entryType) {
            this.entryType = entryType;
            return this;
        }

        public Builder entryArgs(List<String> entryArgs) {
            this.entryArgs = entryArgs == null ? new ArrayList<>() : new ArrayList<>(entryArgs);
            return this;
        }

        public Builder weight(int weight) {
            this.weight = weight;
            return this;
        }

        public Builder logMode(LogMode logMode) {
            this.logMode = logMode;
            return this;
        }

        public Builder timeoutMs(Integer timeoutMs) {
            this.timeoutMs = timeoutMs;
            return this;
        }

        public Builder dependencies(List<String> dependencies) {
            this.dependencies = dependencies == null ? new ArrayList<>() : new ArrayList<>(dependencies);
            return this;
        }

        public TaskRequest build() {
            validate();
            return new TaskRequest(this);
        }

        private void validate() {
            if (isBlank(taskId)) {
                throw new IllegalArgumentException("taskId is required");
            }
            Objects.requireNonNull(type, "type is required");
            if (isBlank(content)) {
                throw new IllegalArgumentException("content is required");
            }
            Objects.requireNonNull(entryType, "entryType is required");
            if (entryType == EntryType.MAIN_METHOD && isBlank(entryMethod)) {
                entryMethod = "main";
            }
            if (entryType != EntryType.MAIN_METHOD && isBlank(entryMethod)) {
                throw new IllegalArgumentException("entryMethod is required for non-main modes");
            }
            if (weight <= 0) {
                throw new IllegalArgumentException("weight must be positive");
            }
            if (logMode == null) {
                logMode = LogMode.STREAM;
            }
            if (dependencies == null) {
                dependencies = new ArrayList<>();
            }
        }

        private boolean isBlank(String value) {
            return value == null || value.trim().isEmpty();
        }
    }
}
