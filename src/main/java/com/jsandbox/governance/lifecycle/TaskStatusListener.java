package com.jsandbox.governance.lifecycle;

import com.jsandbox.model.TaskStatus;

/**
 * Observer for task status transitions.
 */
public interface TaskStatusListener {
    void onStatusChange(String taskId, TaskStatus status);
}
