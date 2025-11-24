package com.jsandbox;

import com.jsandbox.model.EntryType;
import com.jsandbox.model.ExecutionResult;
import com.jsandbox.model.TaskRequest;
import com.jsandbox.model.TaskStatus;
import com.jsandbox.model.TaskType;
import com.jsandbox.model.LogMode;
import com.jsandbox.runtime.RuntimeKernel;

/**
 * Integration-like tests for compilation and execution path.
 */
public final class RuntimeKernelTest {
    public static void main(String[] args) {
        RuntimeKernelTest test = new RuntimeKernelTest();
        test.testMainMethodExecutes();
        test.testStaticMethodReturnValue();
        test.testCompileFailure();
        test.testTimeout();
        test.testPullLogsCaptured();
        test.testNoneLogsEmpty();
        test.testSecurityViolationFails();
        test.testJarTaskExecutes();
        test.testStreamLogsCaptured();
        test.testLogStreamerPollsStream();
        test.testWatchDogTimeout();
        test.testStatusTrackerTransitions();
        test.testDependencyResolution();
        System.out.println("RuntimeKernelTest passed");
    }

    private void testMainMethodExecutes() {
        RuntimeKernel kernel = new RuntimeKernel();
        TaskRequest request = TaskRequest.builder()
                .taskId("main-ok")
                .type(TaskType.JAVA_SOURCE)
                .content("public class Main { public static void main(String[] args) { /* no-op */ } }")
                .build();
        ExecutionResult result = kernel.execute(request);
        kernel.shutdown();
        assert result.getStatus() == TaskStatus.SUCCESS : "main should succeed";
    }

    private void testStaticMethodReturnValue() {
        RuntimeKernel kernel = new RuntimeKernel();
        TaskRequest request = TaskRequest.builder()
                .taskId("static-ok")
                .type(TaskType.JAVA_SOURCE)
                .entryType(EntryType.STATIC_METHOD)
                .entryMethod("hello")
                .content("public class Main { public static String hello() { return \"hi\"; } }")
                .build();
        ExecutionResult result = kernel.execute(request);
        kernel.shutdown();
        assert result.getStatus() == TaskStatus.SUCCESS : "static should succeed";
        assert "hi".equals(result.getReturnValue()) : "return value should match";
    }

    private void testCompileFailure() {
        RuntimeKernel kernel = new RuntimeKernel();
        TaskRequest request = TaskRequest.builder()
                .taskId("compile-fail")
                .type(TaskType.JAVA_SOURCE)
                .content("public class Main { BROKEN")
                .build();
        ExecutionResult result = kernel.execute(request);
        kernel.shutdown();
        assert result.getStatus() == TaskStatus.COMPILE_ERROR : "compile should fail";
    }

    private void testTimeout() {
        RuntimeKernel kernel = new RuntimeKernel();
        TaskRequest request = TaskRequest.builder()
                .taskId("timeout")
                .type(TaskType.JAVA_SOURCE)
                .content("public class Main { public static void main(String[] args) throws Exception { Thread.sleep(500); } }")
                .timeoutMs(50)
                .build();
        ExecutionResult result = kernel.execute(request);
        kernel.shutdown();
        assert result.getStatus() == TaskStatus.TIMEOUT : "should time out";
    }

    private void testPullLogsCaptured() {
        RuntimeKernel kernel = new RuntimeKernel();
        TaskRequest request = TaskRequest.builder()
                .taskId("pull-logs")
                .type(TaskType.JAVA_SOURCE)
                .logMode(LogMode.PULL)
                .content("public class Main { public static void main(String[] args) { System.out.println(\"logline\"); } }")
                .build();
        ExecutionResult result = kernel.execute(request);
        kernel.shutdown();
        assert result.getStatus() == TaskStatus.SUCCESS : "log run should succeed";
        assert result.getLogs().size() == 1 : "should capture one log line";
        assert "logline".equals(result.getLogs().get(0)) : "log content should match";
    }

    private void testNoneLogsEmpty() {
        RuntimeKernel kernel = new RuntimeKernel();
        TaskRequest request = TaskRequest.builder()
                .taskId("no-logs")
                .type(TaskType.JAVA_SOURCE)
                .logMode(LogMode.NONE)
                .content("public class Main { public static void main(String[] args) { System.out.println(\"hidden\"); } }")
                .build();
        ExecutionResult result = kernel.execute(request);
        kernel.shutdown();
        assert result.getStatus() == TaskStatus.SUCCESS : "run should succeed";
        assert result.getLogs().isEmpty() : "logs should be empty when disabled";
    }

    private void testSecurityViolationFails() {
        RuntimeKernel kernel = new RuntimeKernel();
        TaskRequest request = TaskRequest.builder()
                .taskId("sec-block")
                .type(TaskType.JAVA_SOURCE)
                .content("public class Main { public static void main(String[] args) { System.exit(1); } }")
                .build();
        ExecutionResult result = kernel.execute(request);
        kernel.shutdown();
        assert result.getStatus() == TaskStatus.FAILED : "security violation should fail";
    }

    private void testJarTaskExecutes() {
        RuntimeKernel kernel = new RuntimeKernel();
        String jarPath = JarTestHelper.buildJarWithMain("DemoJar", "public class DemoJar { public static void main(String[] args) { System.out.println(\"jar-log\"); } }");
        TaskRequest request = TaskRequest.builder()
                .taskId("jar-task")
                .type(TaskType.JAR_URL)
                .content(jarPath)
                .build();
        ExecutionResult result = kernel.execute(request);
        kernel.shutdown();
        assert result.getStatus() == TaskStatus.SUCCESS : "jar should execute";
    }

    private void testStreamLogsCaptured() {
        RuntimeKernel kernel = new RuntimeKernel();
        TaskRequest request = TaskRequest.builder()
                .taskId("stream-task")
                .type(TaskType.JAVA_SOURCE)
                .logMode(LogMode.STREAM)
                .content("public class Main { public static void main(String[] args) { System.out.println(\"stream-line\"); } }")
                .build();
        ExecutionResult result = kernel.execute(request);
        assert result.getStatus() == TaskStatus.SUCCESS : "stream run should succeed";
        assert result.getLogs().isEmpty() : "stream mode should not inline logs";
        var stream = kernel.getLogStreamRegistry().get("stream-task");
        assert stream != null : "stream should be registered";
        var lines = stream.drain();
        kernel.shutdown();
        assert lines.size() == 1 && "stream-line".equals(lines.get(0)) : "stream logs should be captured";
    }

    private void testLogStreamerPollsStream() {
        RuntimeKernel kernel = new RuntimeKernel();
        TaskRequest request = TaskRequest.builder()
                .taskId("stream-task-2")
                .type(TaskType.JAVA_SOURCE)
                .logMode(LogMode.STREAM)
                .content("public class Main { public static void main(String[] args) { System.out.println(\"stream-line-2\"); } }")
                .build();
        kernel.execute(request);
        var streamer = new com.jsandbox.log.LogStreamer(kernel.getLogStreamRegistry(), kernel.getLogRepository());
        var lines = streamer.poll("stream-task-2");
        kernel.shutdown();
        assert lines.size() == 1 && "stream-line-2".equals(lines.get(0)) : "poll should drain stream lines";
    }

    private void testStatusTrackerTransitions() {
        RuntimeKernel kernel = new RuntimeKernel();
        var tracker = kernel.getStatusTracker();
        TaskRequest request = TaskRequest.builder()
                .taskId("status-task")
                .type(TaskType.JAVA_SOURCE)
                .content("public class Main { public static void main(String[] args) {} }")
                .build();
        kernel.execute(request);
        kernel.shutdown();
        assert tracker.getStatus("status-task") == TaskStatus.SUCCESS : "final status should be success";
    }

    private void testWatchDogTimeout() {
        RuntimeKernel kernel = new RuntimeKernel();
        TaskRequest request = TaskRequest.builder()
                .taskId("wd-timeout")
                .type(TaskType.JAVA_SOURCE)
                .timeoutMs(50)
                .content("public class Main { public static void main(String[] args) throws Exception { while (!Thread.currentThread().isInterrupted()) { Thread.sleep(10); } } }")
                .build();
        ExecutionResult result = kernel.execute(request);
        kernel.shutdown();
        assert result.getStatus() == TaskStatus.TIMEOUT : "watchdog should enforce timeout";
    }

    private void testDependencyResolution() {
        try {
            DependencyIntegrationTest.main(new String[0]);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }
}
