package com.jsandbox.governance.capacity;

import java.lang.reflect.Method;
import java.util.Objects;

/**
 * Redis-backed capacity manager using Redisson via reflection to avoid hard dependency when unused.
 * Note: requires Redisson classes on classpath at runtime.
 */
public final class RedisCapacityManager implements CapacityManager {
    private final Object redissonClient;
    private final Object semaphore;
    private final int totalUnits;

    public RedisCapacityManager(String redisUrl, String semaphoreName, int totalUnits) {
        this.totalUnits = totalUnits;
        try {
            Class<?> configClass = Class.forName("org.redisson.config.Config");
            Object config = configClass.getDeclaredConstructor().newInstance();
            Method useSingle = configClass.getMethod("useSingleServer");
            Object single = useSingle.invoke(config);
            Method setAddress = single.getClass().getMethod("setAddress", String.class);
            setAddress.invoke(single, redisUrl);

            Class<?> redissonClass = Class.forName("org.redisson.Redisson");
            Method create = redissonClass.getMethod("create", configClass);
            this.redissonClient = create.invoke(null, config);

            Method getSemaphore = redissonClient.getClass().getMethod("getSemaphore", String.class);
            this.semaphore = getSemaphore.invoke(redissonClient, Objects.requireNonNull(semaphoreName, "semaphoreName"));
            Method trySetPermits = semaphore.getClass().getMethod("trySetPermits", int.class);
            trySetPermits.invoke(semaphore, totalUnits);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to initialize Redisson semaphore; ensure Redisson is on classpath", e);
        }
    }

    @Override
    public boolean tryAcquire(int weight) {
        if (weight <= 0) {
            throw new IllegalArgumentException("weight must be positive");
        }
        try {
            Method tryAcquire = semaphore.getClass().getMethod("tryAcquire", int.class);
            Object result = tryAcquire.invoke(semaphore, weight);
            return Boolean.TRUE.equals(result);
        } catch (Exception e) {
            throw new RuntimeException("Redis capacity tryAcquire failed", e);
        }
    }

    @Override
    public void release(int weight) {
        try {
            Method release = semaphore.getClass().getMethod("release", int.class);
            release.invoke(semaphore, weight);
        } catch (Exception e) {
            throw new RuntimeException("Redis capacity release failed", e);
        }
    }

    @Override
    public int remainingCapacity() {
        try {
            Method available = semaphore.getClass().getMethod("availablePermits");
            Object res = available.invoke(semaphore);
            return ((Number) res).intValue();
        } catch (Exception e) {
            return -1;
        }
    }
}
