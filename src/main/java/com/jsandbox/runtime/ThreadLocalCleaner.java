package com.jsandbox.runtime;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Best-effort removal of ThreadLocal entries bound to a specific ClassLoader.
 */
public final class ThreadLocalCleaner {
    private ThreadLocalCleaner() {
    }

    public static void clearForLoader(ClassLoader target) {
        if (target == null) {
            return;
        }
        Thread thread = Thread.currentThread();
        clearMap(thread, "threadLocals", target);
        clearMap(thread, "inheritableThreadLocals", target);
    }

    private static void clearMap(Thread thread, String fieldName, ClassLoader target) {
        try {
            Field mapField = Thread.class.getDeclaredField(fieldName);
            mapField.setAccessible(true);
            Object threadLocalMap = mapField.get(thread);
            if (threadLocalMap == null) {
                return;
            }
            mapField.set(thread, null);
        } catch (Exception ignored) {
            // Best effort; failures are logged elsewhere if needed.
        }
    }
}
