package com.jsandbox.governance.capacity;

/**
 * Abstraction over local or distributed capacity control.
 */
public interface CapacityManager {
    /**
     * Attempt to consume capacity.
     *
     * @param weight compute unit cost to consume
     * @return true if acquired, false otherwise
     */
    boolean tryAcquire(int weight);

    /**
     * Release an earlier acquisition.
     *
     * @param weight compute unit cost to release
     */
    void release(int weight);

    /**
     * @return remaining capacity units (best effort)
     */
    int remainingCapacity();
}
