package com.fleetflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.fleetflow.common.RateLimitProperties;
import com.fleetflow.common.RateLimitService;
import com.fleetflow.common.RateLimitStore;

class RateLimitServiceTest {

    @Test
    void blocksAfterLimitAndAllowsSeparateBuckets() {
        RateLimitProperties props = new RateLimitProperties(
                true,
                java.time.Duration.ofMinutes(1),
                2, 30, 5, 10, 10, 10, 20, 20
        );

        RateLimitService svc = new RateLimitService(props, new InMemoryStore());

        assertEquals(0, svc.tryConsume("login", "1.2.3.4", 2));
        assertEquals(0, svc.tryConsume("login", "1.2.3.4", 2));

        long retryAfter = svc.tryConsume("login", "1.2.3.4", 2);
        assertTrue(retryAfter > 0);

        // Different IP and different bucket are independent.
        assertEquals(0, svc.tryConsume("login", "5.6.7.8", 2));
        assertEquals(0, svc.tryConsume("refresh", "1.2.3.4", 2));
    }

    @Test
    void disabledPassesThrough() {
        RateLimitProperties props = new RateLimitProperties(
                false,
                java.time.Duration.ofMinutes(1),
                1, 1, 1, 1, 1, 1, 1, 1
        );

        RateLimitService svc = new RateLimitService(props, new InMemoryStore());

        assertEquals(0, svc.tryConsume("login", "ip", 1));
        assertEquals(0, svc.tryConsume("login", "ip", 1));
    }

    private static final class InMemoryStore implements RateLimitStore {
        private final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicLong> counts =
                new java.util.concurrent.ConcurrentHashMap<>();

        @Override
        public Consumption incrementAndGet(String bucket, String identity, long windowStartEpochSec, long ttlSeconds) {
            String key = bucket + "|" + identity + "|" + windowStartEpochSec;
            long count = counts.computeIfAbsent(key, k -> new java.util.concurrent.atomic.AtomicLong()).incrementAndGet();
            return new Consumption(count, ttlSeconds);
        }
    }
}
