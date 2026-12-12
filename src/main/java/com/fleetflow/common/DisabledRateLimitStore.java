package com.fleetflow.common;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** No-op store used when rate limiting is disabled. */
@Component
@ConditionalOnProperty(prefix = "fleetflow.rate-limit", name = "enabled", havingValue = "false")
public class DisabledRateLimitStore implements RateLimitStore {
    @Override
    public Consumption incrementAndGet(String bucket, String identity, long windowStartEpochSec, long windowSeconds) {
        return new Consumption(0, windowSeconds);
    }
}
