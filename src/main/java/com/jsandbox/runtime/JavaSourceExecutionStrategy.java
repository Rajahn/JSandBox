package com.jsandbox.runtime;

import com.jsandbox.model.ExecutionResult;
import com.jsandbox.model.TaskRequest;
import com.jsandbox.spi.ExecutionStrategy;

/**
 * Adapter to reuse RuntimeKernel's compile/execute logic in a strategy form.
 */
final class JavaSourceExecutionStrategy implements ExecutionStrategy {
    private final RuntimeKernel kernel;

    JavaSourceExecutionStrategy(RuntimeKernel kernel) {
        this.kernel = kernel;
    }

    @Override
    public void prepare(TaskRequest request) {
        // Nothing extra for now.
    }

    @Override
    public ExecutionResult execute(TaskRequest request) {
        return kernel.execute(request);
    }

    @Override
    public void cleanup(TaskRequest request) {
        // No-op placeholder.
    }
}
