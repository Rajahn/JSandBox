package com.jsandbox.api.http;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

public interface RateLimiter {
    boolean tryConsume();

    static RateLimiter unlimited() {
        return () -> true;
    }

    static RateLimiter tokenBucket(int permitsPerSecond) {
        if (permitsPerSecond <= 0) {
            return unlimited();
        }
        return new TokenBucket(permitsPerSecond);
    }

    final class TokenBucket implements RateLimiter {
        private final int capacity;
        private final AtomicInteger tokens;
        private volatile long lastRefillSecond;

        TokenBucket(int capacity) {
            this.capacity = capacity;
            this.tokens = new AtomicInteger(capacity);
            this.lastRefillSecond = Instant.now().getEpochSecond();
        }

        @Override
        public boolean tryConsume() {
            refillIfNeeded();
            int current;
            do {
                current = tokens.get();
                if (current == 0) {
                    return false;
                }
            } while (!tokens.compareAndSet(current, current - 1));
            return true;
        }

        private void refillIfNeeded() {
            long nowSec = Instant.now().getEpochSecond();
            if (nowSec > lastRefillSecond) {
                tokens.set(capacity);
                lastRefillSecond = nowSec;
            }
        }
    }
}
