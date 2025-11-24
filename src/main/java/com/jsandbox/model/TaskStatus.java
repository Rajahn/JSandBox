package com.jsandbox.model;

/**
 * Lifecycle states of a task.
 */
public enum TaskStatus {
    QUEUED,
    RUNNING,
    SUCCESS,
    TIMEOUT,
    COMPILE_ERROR,
    RUNTIME_ERROR,
    FAILED
}
