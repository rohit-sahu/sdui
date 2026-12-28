package com.sdui.platform.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/** S3: the token bucket, with a fake clock so the test is deterministic. */
class RateLimiterTest {

    private static final long SECOND = 1_000_000_000L;

    @Test
    void allowsUpToTheCapacityThenRejects() {
        AtomicLong clock = new AtomicLong(0);
        RateLimiter limiter = new RateLimiter(3, clock::get);
        assertEquals(0, limiter.tryAcquire("a"));
        assertEquals(0, limiter.tryAcquire("a"));
        assertEquals(0, limiter.tryAcquire("a"));
        long wait = limiter.tryAcquire("a");
        assertTrue(wait >= 20 && wait <= 21, "wait was " + wait);
    }

    @Test
    void refillsOverTime() {
        AtomicLong clock = new AtomicLong(0);
        RateLimiter limiter = new RateLimiter(3, clock::get);
        for (int i = 0; i < 3; i++) {
            limiter.tryAcquire("a");
        }
        clock.addAndGet(10 * SECOND);
        assertTrue(limiter.tryAcquire("a") > 0, "half a token is not enough");
        clock.addAndGet(11 * SECOND);
        assertEquals(0, limiter.tryAcquire("a"));
    }

    @Test
    void keysAreIndependent() {
        AtomicLong clock = new AtomicLong(0);
        RateLimiter limiter = new RateLimiter(1, clock::get);
        assertEquals(0, limiter.tryAcquire("a"));
        assertTrue(limiter.tryAcquire("a") > 0);
        assertEquals(0, limiter.tryAcquire("b"));
    }
}
