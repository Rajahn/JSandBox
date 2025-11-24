package com.jsandbox.governance.capacity;

/**
 * Local JVM capacity controller backed by WeightedSemaphore.
 */
public final class LocalCapacityManager implements CapacityManager {
    private final WeightedSemaphore semaphore;

    public LocalCapacityManager(int totalUnits) {
        if (totalUnits <= 0) {
            throw new IllegalArgumentException("totalUnits must be positive");
        }
        this.semaphore = new WeightedSemaphore(totalUnits);
    }

    @Override
    public boolean tryAcquire(int weight) {
        return semaphore.attemptAcquire(weight);
    }

    @Override
    public void release(int weight) {
        semaphore.returnPermits(weight);
    }

    @Override
    public int remainingCapacity() {
        return semaphore.remaining();
    }
}
