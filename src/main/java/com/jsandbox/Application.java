package com.jsandbox;

import com.jsandbox.api.http.AuthGuard;
import com.jsandbox.api.http.HttpGatewayServer;
import com.jsandbox.api.http.RateLimiter;
import com.jsandbox.application.GatewayService;
import com.jsandbox.governance.capacity.CapacityManager;
import com.jsandbox.governance.capacity.LocalCapacityManager;
import com.jsandbox.governance.capacity.RedisCapacityManager;
import com.jsandbox.config.AppConfig;
import com.jsandbox.runtime.RuntimeKernel;
import com.jsandbox.api.ApiServer;

/**
 * Simple bootstrap entrypoint to start the HTTP gateway with the runtime kernel.
 */
public final class Application {
    private Application() {
    }

    public static void main(String[] args) {
        int port = args.length > 0 ? parsePort(args[0]) : 8080;
        CapacityManager capacityManager = buildCapacityManager();
        RuntimeKernel kernel = new RuntimeKernel(java.util.concurrent.Executors.newCachedThreadPool(), new com.jsandbox.governance.lifecycle.TaskStatusTracker(), null, capacityManager, new com.jsandbox.governance.metrics.TaskMetrics(), new com.jsandbox.governance.router.LocalRouter());
        GatewayService gatewayService = new GatewayService(kernel);
        ApiServer server = buildServer(port, kernel, gatewayService);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop();
            kernel.shutdown();
        }));
        server.start();
        System.out.println("J-Sandbox server started on port " + server.getPort());
    }

    private static int parsePort(String arg) {
        try {
            int port = Integer.parseInt(arg);
            if (port <= 0 || port > 65535) {
                return 8080;
            }
            return port;
        } catch (NumberFormatException e) {
            return 8080;
        }
    }

    private static CapacityManager buildCapacityManager() {
        String mode = System.getProperty("jsandbox.capacity.mode", "local");
        int total = Integer.getInteger("jsandbox.capacity.total", 100);
        if ("redis".equalsIgnoreCase(mode)) {
            String url = System.getProperty("jsandbox.redis.url");
            String name = System.getProperty("jsandbox.redis.semaphore", "jsandbox-capacity");
            if (url != null && !url.isEmpty()) {
                try {
                    return new RedisCapacityManager(url, name, total);
                } catch (Exception e) {
                    System.err.println("Failed to init RedisCapacityManager, fallback to local: " + e.getMessage());
                }
            }
        }
        return new LocalCapacityManager(total);
    }

    private static ApiServer buildServer(int port, RuntimeKernel kernel, GatewayService gatewayService) {
        switch (AppConfig.serverMode()) {
            case VERTX:
                return new com.jsandbox.api.vertx.VertxServer(port, gatewayService);
            case HTTP:
            default:
                AuthGuard auth = AppConfig.authEnabled() ? AuthGuard.headerToken(AppConfig.authToken()) : AuthGuard.allowAll();
                RateLimiter limiter = AppConfig.rateLimitEnabled() ? RateLimiter.tokenBucket(AppConfig.rateLimitPerSecond()) : RateLimiter.unlimited();
                return new HttpGatewayServer(port, kernel, auth, limiter);
        }
    }
}
