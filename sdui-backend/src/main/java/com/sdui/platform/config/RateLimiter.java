package com.sdui.platform.config;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * S3: a token bucket per key (for example a client address). Capacity = permits per minute, refilled continuously.
 * In memory and per instance: with N instances the real limit is N times higher. Keep a gateway limit as well.
 * Memory is bounded only softly: idle keys are evicted once more than MAX_KEYS exist.
 */
public final class RateLimiter {

    private static final int MAX_KEYS = 10_000;
    private static final long IDLE_EVICT_NANOS = 600_000_000_000L;

    private static final class Bucket {
        double tokens;
        volatile long last;

        Bucket(double tokens, long last) {
            this.tokens = tokens;
            this.last = last;
        }
    }

    private final double capacity;
    private final double refillPerNano;
    private final LongSupplier nanos;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimiter(int perMinute, LongSupplier nanos) {
        if (perMinute <= 0) {
            throw new IllegalArgumentException("perMinute must be positive");
        }
        this.capacity = perMinute;
        this.refillPerNano = perMinute / 60_000_000_000.0;
        this.nanos = nanos;
    }

    /** Returns 0 when the request is allowed, otherwise the number of seconds to wait (at least 1). */
    public long tryAcquire(String key) {
        long now = nanos.getAsLong();
        if (buckets.size() > MAX_KEYS) {
            buckets.entrySet().removeIf(e -> now - e.getValue().last > IDLE_EVICT_NANOS);
        }
        Bucket b = buckets.computeIfAbsent(key, k -> new Bucket(capacity, now));
        synchronized (b) {
            b.tokens = Math.min(capacity, b.tokens + (now - b.last) * refillPerNano);
            b.last = now;
            if (b.tokens >= 1) {
                b.tokens -= 1;
                return 0;
            }
            double missing = 1 - b.tokens;
            return Math.max(1, (long) Math.ceil(missing / refillPerNano / 1_000_000_000.0));
        }
    }
}
