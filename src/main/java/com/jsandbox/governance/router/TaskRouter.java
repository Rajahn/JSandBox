package com.jsandbox.governance.router;

import com.jsandbox.model.TaskRequest;

/**
 * Stub for routing tasks to nodes; default is local.
 */
public interface TaskRouter {
    String selectNode(TaskRequest request);
}
