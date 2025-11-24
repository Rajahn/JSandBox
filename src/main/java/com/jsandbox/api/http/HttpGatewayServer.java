package com.jsandbox.api.http;

import com.jsandbox.application.GatewayService;
import com.jsandbox.model.ExecutionResult;
import com.jsandbox.model.TaskRequest;
import com.jsandbox.runtime.RuntimeKernel;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * Minimal HTTP server exposing REST + SSE-like endpoints without external deps.
 */
public final class HttpGatewayServer implements com.jsandbox.api.ApiServer {
    private final HttpServer server;
    private final GatewayService service;
    private final TaskRequestParser parser = new TaskRequestParser();
    private final AuthGuard authGuard;
    private final RateLimiter rateLimiter;

    public HttpGatewayServer(int port, RuntimeKernel kernel) {
        this(port, kernel, AuthGuard.allowAll(), RateLimiter.unlimited());
    }

    public HttpGatewayServer(int port, RuntimeKernel kernel, AuthGuard authGuard, RateLimiter limiter) {
        try {
            this.server = HttpServer.create(new InetSocketAddress(port), 0);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to bind HTTP server", e);
        }
        this.server.setExecutor(Executors.newCachedThreadPool());
        this.service = new GatewayService(kernel);
        this.authGuard = authGuard;
        this.rateLimiter = limiter;
        registerHandlers();
    }

    private void registerHandlers() {
        server.createContext("/api/tasks", new SubmitHandler());
        server.createContext("/api/tasks/", new TaskHandler());
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    private final class SubmitHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!authorize(exchange)) {
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                send(exchange, 405, "Method Not Allowed");
                return;
            }
            String body = readBody(exchange.getRequestBody());
            TaskRequest request;
            try {
                request = parser.parse(body);
            } catch (Exception e) {
                send(exchange, 400, "Invalid request: " + e.getMessage());
                return;
            }
            String taskId = service.submit(request);
            send(exchange, 200, "{\"taskId\":\"" + taskId + "\"}");
        }
    }

    private final class TaskHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!authorize(exchange)) {
                return;
            }
            String path = exchange.getRequestURI().getPath();
            // Expected /api/tasks/{id} or /api/tasks/{id}/logs
            String[] parts = path.split("/");
            if (parts.length < 4) {
                send(exchange, 404, "Not Found");
                return;
            }
            String taskId = parts[3];
            boolean logs = parts.length >= 5 && "logs".equals(parts[4]);
            if (logs) {
                handleLogs(exchange, taskId);
                return;
            }
            ExecutionResult result = service.getResult(taskId);
            if (result == null) {
                send(exchange, 200, "{\"taskId\":\"" + taskId + "\",\"status\":\"" + service.getStatus(taskId) + "\"}");
            } else {
                send(exchange, 200, "{\"taskId\":\"" + taskId + "\",\"status\":\"" + result.getStatus() + "\",\"returnValue\":\"" + nullToEmpty(result.getReturnValue()) + "\"}");
            }
        }

        private void handleLogs(HttpExchange exchange, String taskId) throws IOException {
            Headers headers = exchange.getResponseHeaders();
            String query = exchange.getRequestURI().getQuery();
            boolean json = query != null && query.contains("format=json");
            long cursor = parseCursor(query);
            if (json) {
                var slice = service.streamLogs(taskId, cursor);
                String body = "{\"cursor\":" + slice.getNextCursor() + ",\"terminal\":" + slice.isTerminal() + ",\"lines\":" + toJsonArray(slice.getLines()) + "}";
                byte[] payload = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, payload.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(payload);
                }
                return;
            }
            headers.add("Content-Type", "text/event-stream");
            headers.add("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, 0);
            try (OutputStream os = exchange.getResponseBody()) {
                boolean terminal = false;
                long lastEmit = System.currentTimeMillis();
                long start = lastEmit;
                long nextCursor = cursor;
                while (!terminal) {
                    var slice = service.streamLogs(taskId, nextCursor);
                    List<String> lines = slice.getLines();
                    for (String line : lines) {
                        os.write(("id: " + nextCursor + "\n").getBytes(StandardCharsets.UTF_8));
                        os.write(("data: " + line + "\n\n").getBytes(StandardCharsets.UTF_8));
                        nextCursor++;
                        lastEmit = System.currentTimeMillis();
                    }
                    os.flush();
                    long now = System.currentTimeMillis();
                    if (now - lastEmit > 5000) { // heartbeat every 5s of inactivity
                        os.write("event: ping\ndata: keepalive\n\n".getBytes(StandardCharsets.UTF_8));
                        os.flush();
                        lastEmit = now;
                    }
                    boolean idleTimedOut = (now - start) > 30000 && (lines == null || lines.isEmpty()); // 30s idle timeout
                    terminal = idleTimedOut || (slice.isTerminal() && (lines == null || lines.isEmpty()));
                    if (!terminal) {
                        sleep(100);
                    }
                }
                os.write("event: end\ndata: complete\n\n".getBytes(StandardCharsets.UTF_8));
                os.flush();
            }
        }
    }

    private String readBody(InputStream is) throws IOException {
        return new String(is.readAllBytes(), StandardCharsets.UTF_8);
    }

    private void send(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private boolean authorize(HttpExchange exchange) throws IOException {
        if (!rateLimiter.tryConsume()) {
            send(exchange, 429, "{\"error\":\"rate limit\"}");
            return false;
        }
        String token = exchange.getRequestHeaders().getFirst("X-Auth-Token");
        if (!authGuard.allow(token)) {
            send(exchange, 401, "{\"error\":\"unauthorized\"}");
            return false;
        }
        return true;
    }

    private long parseCursor(String query) {
        if (query == null) {
            return 0L;
        }
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=");
            if (kv.length == 2 && "cursor".equals(kv[0])) {
                try {
                    return Long.parseLong(kv[1]);
                } catch (NumberFormatException ignored) {
                    return 0L;
                }
            }
        }
        return 0L;
    }

    private String toJsonArray(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append("\"").append(lines.get(i).replace("\"", "\\\"")).append("\"");
        }
        sb.append("]");
        return sb.toString();
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
