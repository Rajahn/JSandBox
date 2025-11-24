package com.jsandbox.governance.capacity;

import java.util.concurrent.locks.AbstractQueuedSynchronizer;

/**
 * A weighted semaphore implemented via AQS allowing variable-cost acquisitions.
 */
final class WeightedSemaphore extends AbstractQueuedSynchronizer {
    private final int max;

    WeightedSemaphore(int max) {
        if (max <= 0) {
            throw new IllegalArgumentException("max must be positive");
        }
        setState(max);
        this.max = max;
    }

    boolean attemptAcquire(int weight) {
        if (weight <= 0) {
            throw new IllegalArgumentException("weight must be positive");
        }
        return tryAcquireShared(weight) >= 0;
    }

    @Override
    protected int tryAcquireShared(int acquires) {
        for (; ; ) {
            int current = getState();
            int next = current - acquires;
            if (next < 0) {
                return -1;
            }
            if (compareAndSetState(current, next)) {
                return next;
            }
        }
    }

    void returnPermits(int weight) {
        if (weight <= 0) {
            throw new IllegalArgumentException("weight must be positive");
        }
        releaseShared(weight);
    }

    @Override
    protected boolean tryReleaseShared(int releases) {
        for (; ; ) {
            int current = getState();
            int next = current + releases;
            if (next > max) {
                next = max;
            }
            if (compareAndSetState(current, next)) {
                return true;
            }
        }
    }

    int remaining() {
        return getState();
    }
}
