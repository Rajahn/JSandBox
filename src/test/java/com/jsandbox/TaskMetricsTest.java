package com.jsandbox;

import com.jsandbox.governance.metrics.TaskMetrics;

public final class TaskMetricsTest {
    public static void main(String[] args) {
        TaskMetrics metrics = new TaskMetrics();
        metrics.recordWait(10);
        metrics.recordWait(5);
        metrics.recordCapacityDenied();
        metrics.recordTimeout();
        assert metrics.getWaitCount() == 2 : "wait count";
        assert metrics.getWaitTimeTotalMs() == 15 : "wait time total";
        assert metrics.getCapacityDeniedCount() == 1 : "capacity denied count";
        assert metrics.getTimeoutCount() == 1 : "timeout count";
        System.out.println("TaskMetricsTest passed");
    }
}
