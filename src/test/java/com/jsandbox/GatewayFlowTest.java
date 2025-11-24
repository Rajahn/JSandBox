package com.jsandbox;

import com.jsandbox.application.GatewayService;
import com.jsandbox.api.http.HttpGatewayServer;
import com.jsandbox.model.ExecutionResult;
import com.jsandbox.model.LogMode;
import com.jsandbox.model.TaskRequest;
import com.jsandbox.model.TaskStatus;
import com.jsandbox.model.TaskType;
import com.jsandbox.runtime.RuntimeKernel;

import java.util.ArrayList;
import java.util.List;

/**
 * Simulates REST/SSE facade interactions.
 */
public final class GatewayFlowTest {
    public static void main(String[] args) {
        testSubmitAndStatus();
        testStreamLogsViaGateway();
        testHttpServerEndpoints();
        System.out.println("GatewayFlowTest passed");
    }

    private static void testSubmitAndStatus() {
        RuntimeKernel kernel = new RuntimeKernel();
        GatewayService gateway = new GatewayService(kernel);
        TaskRequest request = TaskRequest.builder()
                .taskId("gw-1")
                .type(TaskType.JAVA_SOURCE)
                .content("public class Main { public static void main(String[] args) {} }")
                .build();
        gateway.submit(request);
        TaskStatus status = gateway.getStatus("gw-1");
        assert status == TaskStatus.SUCCESS : "status should be success after run";
        ExecutionResult result = gateway.getResult("gw-1");
        assert result != null && result.getStatus() == TaskStatus.SUCCESS : "result should be available";
        kernel.shutdown();
    }

    private static void testStreamLogsViaGateway() {
        RuntimeKernel kernel = new RuntimeKernel();
        GatewayService gateway = new GatewayService(kernel);
        TaskRequest request = TaskRequest.builder()
                .taskId("gw-stream")
                .type(TaskType.JAVA_SOURCE)
                .logMode(LogMode.STREAM)
                .content("public class Main { public static void main(String[] args) { System.out.println(\"gw-line\"); } }")
                .build();
        gateway.submit(request);
        List<String> lines = new ArrayList<>(gateway.streamLogs("gw-stream"));
        assert lines.size() == 1 && "gw-line".equals(lines.get(0)) : "gateway should stream logs";
        kernel.shutdown();
    }

    private static void testHttpServerEndpoints() {
        RuntimeKernel kernel = new RuntimeKernel();
        HttpGatewayServer server = new HttpGatewayServer(0, kernel);
        server.start();
        int port = server.getPort();
        try {
            String payload = "{\"taskId\":\"http-1\",\"type\":\"JAVA_SOURCE\",\"content\":\"public class Main { public static void main(String[] args){ System.out.println(\\\"hello\\\"); } }\",\"logMode\":\"STREAM\"}";
            post("http://localhost:" + port + "/api/tasks", payload);
            // poll status with small retry
            String status = null;
            for (int i = 0; i < 5; i++) {
                status = get("http://localhost:" + port + "/api/tasks/http-1");
                if (status.contains("SUCCESS")) {
                    break;
                }
                sleep(50);
            }
            assert status != null && status.contains("SUCCESS") : "status endpoint should report success";
            String logs = get("http://localhost:" + port + "/api/tasks/http-1/logs");
            assert logs.contains("hello") : "logs endpoint should stream output";
        } finally {
            server.stop();
            kernel.shutdown();
        }
    }

    private static String get(String url) {
        try {
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            conn.setRequestMethod("GET");
            try (java.io.InputStream is = conn.getInputStream()) {
                return new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void post(String url, String body) {
        try {
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.getOutputStream().write(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            conn.getResponseCode();
            conn.getInputStream().close();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
