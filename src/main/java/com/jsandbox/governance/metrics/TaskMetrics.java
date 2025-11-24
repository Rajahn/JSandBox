package com.jsandbox.governance.metrics;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Basic metrics registry for task processing.
 */
public final class TaskMetrics {
    private final AtomicLong waitCount = new AtomicLong();
    private final AtomicLong waitTimeTotalMs = new AtomicLong();
    private final AtomicLong timeoutCount = new AtomicLong();
    private final AtomicLong capacityDeniedCount = new AtomicLong();

    public void recordWait(long waitMs) {
        if (waitMs < 0) {
            return;
        }
        waitCount.incrementAndGet();
        waitTimeTotalMs.addAndGet(waitMs);
    }

    public void recordTimeout() {
        timeoutCount.incrementAndGet();
    }

    public void recordCapacityDenied() {
        capacityDeniedCount.incrementAndGet();
    }

    public long getWaitCount() {
        return waitCount.get();
    }

    public long getWaitTimeTotalMs() {
        return waitTimeTotalMs.get();
    }

    public long getTimeoutCount() {
        return timeoutCount.get();
    }

    public long getCapacityDeniedCount() {
        return capacityDeniedCount.get();
    }
}
