package com.fleetflow.common;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Degraded-mode settings used when the Redis rate-limit store is unavailable.
 *
 * @param enabled use the in-memory store while Redis is down (best effort, per instance) instead of failing closed with 503
 * @param failureThreshold consecutive Redis failures before the circuit breaker opens
 * @param cooldown how long to skip Redis once the breaker is open
 * @param maxEntries maximum number of counters kept by the in-memory store
 */
@ConfigurationProperties(prefix = "fleetflow.rate-limit.fallback")
public record RateLimitFallbackProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("3") int failureThreshold,
        @DefaultValue("30s") Duration cooldown,
        @DefaultValue("100000") int maxEntries) {

    public RateLimitFallbackProperties {
        if (failureThreshold <= 0) failureThreshold = 3;
        if (cooldown == null || cooldown.isNegative()) cooldown = Duration.ofSeconds(30);
        if (maxEntries <= 0) maxEntries = InMemoryRateLimitStore.DEFAULT_MAX_ENTRIES;
    }
}
