package com.jsandbox.spi;

import com.jsandbox.model.ExecutionResult;
import com.jsandbox.model.TaskRequest;

/**
 * SPI entry to support multiple input types.
 */
public interface ExecutionStrategy {
    void prepare(TaskRequest request);

    ExecutionResult execute(TaskRequest request);

    void cleanup(TaskRequest request);
}
