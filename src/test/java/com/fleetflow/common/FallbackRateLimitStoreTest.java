package com.fleetflow.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class FallbackRateLimitStoreTest {

    private static final Duration COOLDOWN = Duration.ofSeconds(30);

    @Test
    void usesPrimaryWhileItIsHealthy() {
        AtomicLong primaryCalls = new AtomicLong();
        AtomicLong fallbackCalls = new AtomicLong();
        FallbackRateLimitStore store = new FallbackRateLimitStore(counted(primaryCalls), counted(fallbackCalls), 3, COOLDOWN);

        assertEquals(1, store.incrementAndGet("login", "ip", 1000, 60).count());
        assertEquals(2, store.incrementAndGet("login", "ip", 1000, 60).count());
        assertEquals(0, fallbackCalls.get(), "healthy primary must serve every request");
    }

    @Test
    void fallsBackWhenPrimaryFails() {
        FallbackRateLimitStore store = new FallbackRateLimitStore(
                failing(new AtomicLong()), new InMemoryRateLimitStore(), 3, COOLDOWN);

        assertEquals(1, store.incrementAndGet("login", "ip", 1000, 60).count());
        assertEquals(2, store.incrementAndGet("login", "ip", 1000, 60).count());
    }

    @Test
    void opensBreakerAfterThresholdAndSkipsPrimary() {
        AtomicLong now = new AtomicLong(1_000_000);
        AtomicLong primaryCalls = new AtomicLong();
        FallbackRateLimitStore store = new FallbackRateLimitStore(
                failing(primaryCalls), new InMemoryRateLimitStore(), 3, COOLDOWN, now::get);

        for (int i = 1; i <= 3; i++) {
            assertEquals(i, store.incrementAndGet("login", "ip", 1000, 60).count());
        }
        assertEquals(3, primaryCalls.get());

        // Breaker is open: no more Redis attempts, the fallback keeps counting.
        assertEquals(4, store.incrementAndGet("login", "ip", 1000, 60).count());
        assertEquals(3, primaryCalls.get());
    }

    @Test
    void probesAfterCooldownAndClosesOnSuccess() {
        AtomicLong now = new AtomicLong(1_000_000);
        AtomicBoolean healthy = new AtomicBoolean(false);
        AtomicLong primaryCalls = new AtomicLong();
        RateLimitStore flaky = (bucket, identity, windowStart, ttl) -> {
            primaryCalls.incrementAndGet();
            if (!healthy.get()) throw new RateLimitUnavailableException("redis down", null);
            return new RateLimitStore.Consumption(primaryCalls.get(), Math.max(1, ttl));
        };
        FallbackRateLimitStore store = new FallbackRateLimitStore(
                flaky, new InMemoryRateLimitStore(), 3, COOLDOWN, now::get);

        for (int i = 0; i < 3; i++) store.incrementAndGet("login", "ip", 1000, 60);
        assertEquals(3, primaryCalls.get());

        now.addAndGet(COOLDOWN.toMillis() + 1);
        healthy.set(true);

        assertEquals(4, store.incrementAndGet("login", "ip", 1000, 60).count(), "probe must use primary");
        assertEquals(4, primaryCalls.get());

        store.incrementAndGet("login", "ip", 1000, 60);
        assertEquals(5, primaryCalls.get(), "breaker closed again after a successful probe");
    }

    @Test
    void reopensWhenProbeFails() {
        AtomicLong now = new AtomicLong(1_000_000);
        AtomicLong primaryCalls = new AtomicLong();
        FallbackRateLimitStore store = new FallbackRateLimitStore(
                failing(primaryCalls), new InMemoryRateLimitStore(), 3, COOLDOWN, now::get);

        for (int i = 0; i < 3; i++) store.incrementAndGet("login", "ip", 1000, 60);
        now.addAndGet(COOLDOWN.toMillis() + 1);

        store.incrementAndGet("login", "ip", 1000, 60); // probe
        assertEquals(4, primaryCalls.get());

        store.incrementAndGet("login", "ip", 1000, 60); // breaker reopened
        assertEquals(4, primaryCalls.get());
    }

    @Test
    void invalidKeysFailClosedWithoutUsingFallback() {
        AtomicLong fallbackCalls = new AtomicLong();
        FallbackRateLimitStore store = new FallbackRateLimitStore(
                failing(new AtomicLong()), counted(fallbackCalls), 3, COOLDOWN);

        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet(" ", "ip", 1000, 60));
        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet("login", null, 1000, 60));
        assertEquals(0, fallbackCalls.get());
    }

    @Test
    void propagatesWhenBothStoresFail() {
        FallbackRateLimitStore store = new FallbackRateLimitStore(
                failing(new AtomicLong()), failing(new AtomicLong()), 3, COOLDOWN);

        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet("login", "ip", 1000, 60));
    }

    @Test
    void stillEnforcesLimitThroughFallback() {
        RateLimitProperties props = new RateLimitProperties(
                true, Duration.ofMinutes(1), 2, 30, 5, 10, 10, 10, 20, 20);
        RateLimitService service = new RateLimitService(props, new FallbackRateLimitStore(
                failing(new AtomicLong()), new InMemoryRateLimitStore(), 3, COOLDOWN));

        assertEquals(0, service.tryConsume("login", "ip", 2));
        assertEquals(0, service.tryConsume("login", "ip", 2));
        assertTrue(service.tryConsume("login", "ip", 2) > 0, "requests must still get 429 after the limit");
    }

    private static RateLimitStore counted(AtomicLong calls) {
        return (bucket, identity, windowStart, ttl) ->
                new RateLimitStore.Consumption(calls.incrementAndGet(), Math.max(1, ttl));
    }

    private static RateLimitStore failing(AtomicLong calls) {
        return (bucket, identity, windowStart, ttl) -> {
            calls.incrementAndGet();
            throw new RateLimitUnavailableException("redis down", null);
        };
    }
}
