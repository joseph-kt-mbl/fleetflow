package com.fleetflow.common;

/** No-op store used when rate limiting is disabled. */
public class DisabledRateLimitStore implements RateLimitStore {
    @Override
    public Consumption incrementAndGet(String bucket, String identity, long windowStartEpochSec, long windowSeconds) {
        return new Consumption(0, windowSeconds);
    }
}
