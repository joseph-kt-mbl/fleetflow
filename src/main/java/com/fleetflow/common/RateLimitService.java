package com.fleetflow.common;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/** Small in-memory fixed-window rate limiter (per app instance). Keyed by bucket + client IP. */
@Component
public class RateLimitService {
    private static final class Window {
        volatile long windowStartEpochSec;
        final AtomicInteger count = new AtomicInteger();

        Window(long windowStartEpochSec) {
            this.windowStartEpochSec = windowStartEpochSec;
        }
    }

    private final RateLimitProperties props;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitService(RateLimitProperties props) {
        this.props = props;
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
        String mapKey = bucket + "|" + key;
        Window w = windows.computeIfAbsent(mapKey, k -> new Window(currentWindow));
        synchronized (w) {
            if (w.windowStartEpochSec != currentWindow) {
                w.windowStartEpochSec = currentWindow;
                w.count.set(0);
            }
            int next = w.count.incrementAndGet();
            if (next > maxPerWindow) {
                long retryAfter = (w.windowStartEpochSec + windowSeconds) - now;
                // opportunistic cleanup of stale entries when map grows
                if (windows.size() > 10_000) cleanup(now, windowSeconds);
                return Math.max(1, retryAfter);
            }
            if (windows.size() > 10_000) cleanup(now, windowSeconds);
            return 0;
        }
    }

    private void cleanup(long nowEpochSec, long windowSeconds) {
        long cutoff = nowEpochSec - (windowSeconds * 2);
        windows.entrySet().removeIf(e -> e.getValue().windowStartEpochSec < cutoff);
    }

    public RateLimitProperties props() {
        return props;
    }
}
