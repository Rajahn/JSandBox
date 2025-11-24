package com.jsandbox;

import com.jsandbox.log.LogStream;
import com.jsandbox.log.LogStreamRegistry;

/**
 * Sanity tests for stream registry placeholder.
 */
public final class LogStreamRegistryTest {
    public static void main(String[] args) {
        LogStreamRegistry registry = new LogStreamRegistry();
        LogStream stream = new LogStream();
        registry.register("task-1", stream);
        assert registry.get("task-1") == stream : "stream should be retrievable";
        registry.unregister("task-1");
        assert registry.get("task-1") == null : "stream should be removed";
        System.out.println("LogStreamRegistryTest passed");
    }
}
