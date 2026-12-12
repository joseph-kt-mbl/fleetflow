package com.fleetflow.common;

import java.time.Instant;
import org.springframework.stereotype.Component;

/** Fixed-window rate limiter. Storage is delegated to {@link RateLimitStore}. */
@Component
public class RateLimitService {
    private final RateLimitProperties props;
    private final RateLimitStore store;

    public RateLimitService(RateLimitProperties props, RateLimitStore store) {
        this.props = props;
        this.store = store;
    }

    public boolean isEnabled() {
        return props.enabled();
    }

    /** @return seconds until retry is allowed, or 0 when the request is within limit. */
    public long tryConsume(String bucket, String key, int maxPerWindow) {
        if (!props.enabled() || maxPerWindow <= 0) return 0;
        long windowSeconds = Math.max(1, props.window().toSeconds());
        long now = Instant.now().getEpochSecond();
        long currentWindow = now - (now % windowSeconds);
        long retryAfterWindowReset = Math.max(1, (currentWindow + windowSeconds) - now);

        RateLimitStore.Consumption c = store.incrementAndGet(bucket, key, currentWindow, windowSeconds);
        if (c.count() > maxPerWindow) {
            long retryAfter = c.retryAfterSeconds() > 0 ? c.retryAfterSeconds() : retryAfterWindowReset;
            return Math.max(1, retryAfter);
        }
        return 0;
    }

    public RateLimitProperties props() {
        return props;
    }
}
