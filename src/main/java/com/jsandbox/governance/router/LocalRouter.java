package com.jsandbox.governance.router;

import com.jsandbox.model.TaskRequest;

/**
 * Always routes to local node.
 */
public final class LocalRouter implements TaskRouter {
    @Override
    public String selectNode(TaskRequest request) {
        return "local";
    }
}
