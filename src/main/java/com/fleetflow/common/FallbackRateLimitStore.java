package com.fleetflow.common;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Decorator that keeps rate limiting available while the primary (Redis) store is down.
 *
 * <p>Requests normally go to the primary store. When it fails, the wrapper records the failure and
 * serves the request from the fallback (in-memory) store instead of rejecting it with 503. After
 * {@code failureThreshold} consecutive failures a simple circuit breaker opens for {@code cooldown}, so
 * requests stop waiting on a dead Redis; a single probe is allowed once the cooldown elapses and closes
 * the breaker again on success.
 *
 * <p>Both stores are {@link RateLimitStore} implementations (strategy pattern); this class is the
 * failover decorator. It never fails open: if the fallback also fails, the exception propagates and the
 * request is rejected.
 */
public class FallbackRateLimitStore implements RateLimitStore {
    private static final Logger log = LoggerFactory.getLogger(FallbackRateLimitStore.class);

    private final RateLimitStore primary;
    private final RateLimitStore fallback;
    private final int failureThreshold;
    private final long cooldownMillis;
    private final LongSupplier clock;

    private final AtomicInteger consecutiveFailures = new AtomicInteger();
    private volatile long openUntilMillis;

    public FallbackRateLimitStore(RateLimitStore primary, RateLimitStore fallback, int failureThreshold, Duration cooldown) {
        this(primary, fallback, failureThreshold, cooldown, System::currentTimeMillis);
    }

    FallbackRateLimitStore(
            RateLimitStore primary,
            RateLimitStore fallback,
            int failureThreshold,
            Duration cooldown,
            LongSupplier clock) {
        this.primary = primary;
        this.fallback = fallback;
        this.failureThreshold = Math.max(1, failureThreshold);
        this.cooldownMillis = Math.max(0, cooldown == null ? 0 : cooldown.toMillis());
        this.clock = clock;
    }

    @Override
    public Consumption incrementAndGet(String bucket, String identity, long windowStartEpochSec, long ttlSeconds) {
        // Invalid keys fail closed: the fallback would reject the same input, so never mask them as an outage.
        RateLimitStore.requireKeyPart("bucket", bucket);
        RateLimitStore.requireKeyPart("identity", identity);

        long now = clock.getAsLong();
        if (now < openUntilMillis) {
            return fallback.incrementAndGet(bucket, identity, windowStartEpochSec, ttlSeconds);
        }
        try {
            Consumption consumption = primary.incrementAndGet(bucket, identity, windowStartEpochSec, ttlSeconds);
            recordSuccess();
            return consumption;
        } catch (RateLimitUnavailableException e) {
            recordFailure(now, e);
            return fallback.incrementAndGet(bucket, identity, windowStartEpochSec, ttlSeconds);
        }
    }

    private void recordSuccess() {
        if (openUntilMillis != 0 || consecutiveFailures.get() > 0) {
            openUntilMillis = 0;
            consecutiveFailures.set(0);
            log.info("Rate limit primary store recovered");
        }
    }

    private void recordFailure(long now, RateLimitUnavailableException e) {
        int failures = consecutiveFailures.incrementAndGet();
        if (failures >= failureThreshold) {
            openUntilMillis = Math.max(openUntilMillis, now + cooldownMillis);
            log.warn("Rate limit primary store unavailable ({}); falling back to in-memory for {} ms",
                    e.getMessage(), cooldownMillis);
        } else {
            log.warn("Rate limit primary store unavailable ({}); falling back to in-memory", e.getMessage());
        }
    }
}
