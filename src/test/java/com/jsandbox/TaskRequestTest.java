package com.jsandbox;

import com.jsandbox.model.EntryType;
import com.jsandbox.model.ExecutionResult;
import com.jsandbox.model.LogMode;
import com.jsandbox.model.TaskRequest;
import com.jsandbox.model.TaskStatus;
import com.jsandbox.model.TaskType;

/**
 * Lightweight assertion-based tests for model defaults and validation.
 */
public final class TaskRequestTest {
    public static void main(String[] args) {
        testDefaults();
        testBlankTaskIdFails();
        testNonMainRequiresEntryMethod();
        testWeightMustBePositive();
        testExecutionResultRequiresTaskId();
        System.out.println("TaskRequestTest passed");
    }

    private static void testDefaults() {
        TaskRequest request = TaskRequest.builder()
                .taskId("demo")
                .type(TaskType.JAVA_SOURCE)
                .content("class A {}")
                .build();
        assert request.getWeight() == 1 : "default weight";
        assert request.getLogMode() == LogMode.STREAM : "default log mode";
        assert request.getEntryType() == EntryType.MAIN_METHOD : "default entry type";
        assert "main".equals(request.getEntryMethod()) : "default entry method";
        assert request.getDependencies().isEmpty() : "default dependencies";
    }

    private static void testBlankTaskIdFails() {
        expectThrows(IllegalArgumentException.class, () -> TaskRequest.builder()
                .taskId("  ")
                .type(TaskType.JAVA_SOURCE)
                .content("c")
                .build());
    }

    private static void testNonMainRequiresEntryMethod() {
        expectThrows(IllegalArgumentException.class, () -> TaskRequest.builder()
                .taskId("demo")
                .type(TaskType.JAR_URL)
                .content("http://example")
                .entryType(EntryType.STATIC_METHOD)
                .entryMethod(" ")
                .build());
    }

    private static void testWeightMustBePositive() {
        expectThrows(IllegalArgumentException.class, () -> TaskRequest.builder()
                .taskId("demo")
                .type(TaskType.JAR_URL)
                .content("http://example")
                .weight(0)
                .build());
    }

    private static void testExecutionResultRequiresTaskId() {
        expectThrows(IllegalArgumentException.class, () -> ExecutionResult.builder()
                .status(TaskStatus.SUCCESS)
                .build());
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
