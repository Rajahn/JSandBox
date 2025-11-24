package com.jsandbox.application;

import com.jsandbox.governance.lifecycle.TaskStatusTracker;
import com.jsandbox.log.LogSlice;
import com.jsandbox.log.LogStreamer;
import com.jsandbox.model.ExecutionResult;
import com.jsandbox.model.TaskRequest;
import com.jsandbox.model.TaskStatus;
import com.jsandbox.runtime.RuntimeKernel;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight gateway facade simulating REST endpoints.
 */
public final class GatewayService {
    private final RuntimeKernel runtimeKernel;
    private final TaskStatusTracker tracker;
    private final Map<String, ExecutionResult> results = new ConcurrentHashMap<>();

    public GatewayService(RuntimeKernel runtimeKernel) {
        this.runtimeKernel = runtimeKernel;
        this.tracker = runtimeKernel.getStatusTracker();
    }

    public String submit(TaskRequest request) {
        ExecutionResult result = runtimeKernel.execute(request);
        results.put(request.getTaskId(), result);
        return request.getTaskId();
    }

    public TaskStatus getStatus(String taskId) {
        TaskStatus status = tracker.getStatus(taskId);
        return status == null ? TaskStatus.QUEUED : status;
    }

    public ExecutionResult getResult(String taskId) {
        return results.get(taskId);
    }

    public List<String> streamLogs(String taskId) {
        LogStreamer streamer = new LogStreamer(runtimeKernel.getLogStreamRegistry(), runtimeKernel.getLogRepository());
        List<String> lines = streamer.poll(taskId);
        return lines == null ? Collections.emptyList() : lines;
    }

    public LogSlice streamLogs(String taskId, long cursor) {
        LogStreamer streamer = new LogStreamer(runtimeKernel.getLogStreamRegistry(), runtimeKernel.getLogRepository());
        boolean terminal = isTerminal(taskId);
        return streamer.poll(taskId, cursor, terminal);
    }

    public boolean isTerminal(String taskId) {
        TaskStatus status = tracker.getStatus(taskId);
        if (status == null) {
            return false;
        }
        switch (status) {
            case SUCCESS:
            case TIMEOUT:
            case COMPILE_ERROR:
            case RUNTIME_ERROR:
            case FAILED:
                return true;
            default:
                return false;
        }
    }
}
