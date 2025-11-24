package com.jsandbox.config;

/**
 * Centralized config reader using system properties.
 */
public final class AppConfig {
    public enum ServerMode {
        HTTP, VERTX
    }

    private AppConfig() {
    }

    public static ServerMode serverMode() {
        String mode = System.getProperty("jsandbox.server.mode", "http");
        if ("vertx".equalsIgnoreCase(mode)) {
            return ServerMode.VERTX;
        }
        return ServerMode.HTTP;
    }

    public static boolean authEnabled() {
        return Boolean.getBoolean("jsandbox.auth.enabled");
    }

    public static String authToken() {
        return System.getProperty("jsandbox.auth.token", "");
    }

    public static boolean rateLimitEnabled() {
        return Boolean.getBoolean("jsandbox.ratelimit.enabled");
    }

    public static int rateLimitPerSecond() {
        return Integer.getInteger("jsandbox.ratelimit.qps", 50);
    }
}
