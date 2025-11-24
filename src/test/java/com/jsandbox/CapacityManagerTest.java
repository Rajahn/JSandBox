package com.jsandbox;

import com.jsandbox.governance.capacity.LocalCapacityManager;

/**
 * Assertion-based tests for weighted capacity manager behavior.
 */
public final class CapacityManagerTest {
    public static void main(String[] args) {
        testConstructorValidation();
        testAcquireWithinCapacity();
        testAcquireBeyondCapacity();
        testReleaseRestoresCapacity();
        testReleaseClampsToMax();
        testWeightValidation();
        System.out.println("CapacityManagerTest passed");
    }

    private static void testConstructorValidation() {
        expectThrows(IllegalArgumentException.class, () -> new LocalCapacityManager(0));
    }

    private static void testAcquireWithinCapacity() {
        LocalCapacityManager manager = new LocalCapacityManager(5);
        assert manager.remainingCapacity() == 5 : "initial capacity";
        boolean acquired = manager.tryAcquire(3);
        assert acquired : "should acquire weight 3";
        assert manager.remainingCapacity() == 2 : "capacity after acquire";
    }

    private static void testAcquireBeyondCapacity() {
        LocalCapacityManager manager = new LocalCapacityManager(4);
        boolean acquired = manager.tryAcquire(5);
        assert !acquired : "should not acquire beyond capacity";
        assert manager.remainingCapacity() == 4 : "capacity unchanged";
    }

    private static void testReleaseRestoresCapacity() {
        LocalCapacityManager manager = new LocalCapacityManager(4);
        manager.tryAcquire(3);
        manager.release(2);
        assert manager.remainingCapacity() == 3 : "weight restored after release";
    }

    private static void testReleaseClampsToMax() {
        LocalCapacityManager manager = new LocalCapacityManager(3);
        manager.tryAcquire(2);
        manager.release(5);
        assert manager.remainingCapacity() == 3 : "capacity should clamp to max";
    }

    private static void testWeightValidation() {
        LocalCapacityManager manager = new LocalCapacityManager(2);
        expectThrows(IllegalArgumentException.class, () -> manager.tryAcquire(0));
        expectThrows(IllegalArgumentException.class, () -> manager.release(0));
    }

    private static <T extends Throwable> void expectThrows(Class<T> clazz, ThrowingRunnable runnable) {
        boolean thrown = false;
        try {
            runnable.run();
        } catch (Throwable t) {
            if (clazz.isInstance(t)) {
                thrown = true;
            } else {
                throw new AssertionError("Unexpected exception type: " + t.getClass(), t);
            }
        }
        if (!thrown) {
            throw new AssertionError("Expected exception: " + clazz.getSimpleName());
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
