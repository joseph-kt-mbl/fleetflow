package com.fleetflow.common;

/** Storage abstraction for rate-limit counters. */
public interface RateLimitStore {

    record Consumption(long count, long retryAfterSeconds) {}

    /**
     * Atomically increments the fixed-window counter for the given bucket, identity, and clock-aligned window.
     *
     * <p>Implementations must reject blank or unbounded values instead of substituting placeholders:
     * a shared "unknown" key would merge unrelated clients and corrupt the counters.
     *
     * @param bucket endpoint bucket (must be non-blank)
     * @param identity client identity such as the resolved IP (must be non-blank)
     * @param windowStartEpochSec epoch second marking the start of the fixed window (clock-aligned)
     * @param ttlSeconds seconds until the fixed window resets (also used as Redis key TTL)
     * @return current count within the window and seconds until the window resets
     */
    Consumption incrementAndGet(String bucket, String identity, long windowStartEpochSec, long ttlSeconds);
}
