package com.jsandbox.api.http;

import java.util.Objects;

public interface AuthGuard {
    boolean allow(String token);

    static AuthGuard allowAll() {
        return t -> true;
    }

    static AuthGuard headerToken(String expected) {
        final String trimmed = expected == null ? "" : expected.trim();
        if (trimmed.isEmpty()) {
            return allowAll();
        }
        return token -> Objects.equals(trimmed, token);
    }
}
