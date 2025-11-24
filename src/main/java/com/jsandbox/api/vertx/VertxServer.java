package com.jsandbox.api.vertx;

import com.jsandbox.api.ApiServer;
import com.jsandbox.api.http.TaskRequestParser;
import com.jsandbox.application.GatewayService;
import com.jsandbox.log.LogSlice;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServer;
import io.vertx.core.http.HttpServerResponse;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;

import java.nio.charset.StandardCharsets;

/**
 * Vert.x based server with real routing.
 */
public final class VertxServer implements ApiServer {
    private final int port;
    private final GatewayService gatewayService;
    private final TaskRequestParser parser = new TaskRequestParser();
    private Vertx vertx;
    private HttpServer server;

    public VertxServer(int port, GatewayService gatewayService) {
        this.port = port;
        this.gatewayService = gatewayService;
    }

    @Override
    public void start() {
        vertx = Vertx.vertx();
        server = vertx.createHttpServer();
        Router router = Router.router(vertx);
        router.post("/api/tasks").handler(this::handleSubmit);
        router.get("/api/tasks/:id").handler(this::handleStatus);
        router.get("/api/tasks/:id/logs").handler(this::handleLogs);
        server.requestHandler(router).listen(port);
        System.out.println("VertxServer started on port " + getPort());
    }

    @Override
    public void stop() {
        if (server != null) {
            server.close();
        }
        if (vertx != null) {
            vertx.close();
        }
    }

    @Override
    public int getPort() {
        return server == null ? port : server.actualPort();
    }

    private void handleSubmit(RoutingContext ctx) {
        ctx.request().bodyHandler(buffer -> {
            try {
                String body = buffer.toString(StandardCharsets.UTF_8);
                var req = parser.parse(body);
                String id = gatewayService.submit(req);
                ctx.response().putHeader("Content-Type", "application/json")
                        .end("{\"taskId\":\"" + id + "\"}");
            } catch (Exception e) {
                ctx.response().setStatusCode(400)
                        .putHeader("Content-Type", "application/json")
                        .end("{\"error\":\"" + escape(e.getMessage()) + "\"}");
            }
        });
    }

    private void handleStatus(RoutingContext ctx) {
        String taskId = ctx.pathParam("id");
        var result = gatewayService.getResult(taskId);
        ctx.response().putHeader("Content-Type", "application/json");
        if (result == null) {
            var status = gatewayService.getStatus(taskId);
            ctx.response().end("{\"taskId\":\"" + taskId + "\",\"status\":\"" + status + "\"}");
        } else {
            String body = "{\"taskId\":\"" + taskId + "\",\"status\":\"" + result.getStatus() + "\",\"returnValue\":\"" + escape(result.getReturnValue()) + "\"}";
            ctx.response().end(body);
        }
    }

    private void handleLogs(RoutingContext ctx) {
        String taskId = ctx.pathParam("id");
        String format = ctx.request().getParam("format");
        long cursor = parseCursor(ctx.request().getParam("cursor"));
        boolean json = "json".equalsIgnoreCase(format);
        if (json) {
            LogSlice slice = gatewayService.streamLogs(taskId, cursor);
            String body = "{\"cursor\":" + slice.getNextCursor() + ",\"terminal\":" + slice.isTerminal() + ",\"lines\":" + toJsonArray(slice) + "}";
            ctx.response().putHeader("Content-Type", "application/json").end(body);
            return;
        }
        HttpServerResponse resp = ctx.response();
        resp.putHeader("Content-Type", "text/event-stream");
        resp.putHeader("Cache-Control", "no-cache");
        resp.setChunked(true);
        streamSse(taskId, cursor, resp);
    }

    private void streamSse(String taskId, long cursorStart, HttpServerResponse resp) {
        long[] cursor = {cursorStart};
        long[] lastEmit = {System.currentTimeMillis()};
        long timerId = vertx.setPeriodic(100, id -> {
            LogSlice slice = gatewayService.streamLogs(taskId, cursor[0]);
            slice.getLines().forEach(line -> {
                resp.write("id: " + cursor[0] + "\n");
                resp.write("data: " + line + "\n\n");
                cursor[0]++;
                lastEmit[0] = System.currentTimeMillis();
            });
            long now = System.currentTimeMillis();
            if (now - lastEmit[0] > 5000) {
                resp.write("event: ping\ndata: keepalive\n\n");
                lastEmit[0] = now;
            }
            boolean terminal = slice.isTerminal() && slice.getLines().isEmpty();
            if (terminal || now - lastEmit[0] > 30000) {
                resp.write("event: end\ndata: complete\n\n");
                resp.end();
                vertx.cancelTimer(id);
            }
        });
        resp.closeHandler(v -> vertx.cancelTimer(timerId));
        resp.exceptionHandler(v -> vertx.cancelTimer(timerId));
    }

    private long parseCursor(String param) {
        if (param == null) {
            return 0L;
        }
        try {
            return Long.parseLong(param);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private String toJsonArray(LogSlice slice) {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        var lines = slice.getLines();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append("\"").append(escape(lines.get(i))).append("\"");
        }
        sb.append("]");
        return sb.toString();
    }

    private String escape(String val) {
        if (val == null) {
            return "";
        }
        return val.replace("\"", "\\\"");
    }
}
