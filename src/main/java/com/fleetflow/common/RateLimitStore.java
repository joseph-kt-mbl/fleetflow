package com.fleetflow.common;

/** Storage abstraction for rate-limit counters. */
public interface RateLimitStore {

    record Consumption(long count, long retryAfterSeconds) {}

    /**
     * Atomically increments the fixed-window counter for the given bucket, identity, and clock-aligned window.
     *
     * @param windowStartEpochSec epoch second marking the start of the fixed window (clock-aligned)
     * @param ttlSeconds seconds until the fixed window resets (also used as Redis key TTL)
     * @return current count within the window and seconds until the window resets
     */
    Consumption incrementAndGet(String bucket, String identity, long windowStartEpochSec, long ttlSeconds);
}
