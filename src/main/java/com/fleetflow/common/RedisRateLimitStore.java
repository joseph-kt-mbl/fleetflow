package com.fleetflow.common;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

/** Redis-backed fixed-window counter store. */
@Component
@ConditionalOnProperty(prefix = "fleetflow.rate-limit", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RedisRateLimitStore implements RateLimitStore {
    private static final Logger log = LoggerFactory.getLogger(RedisRateLimitStore.class);

    private static final String KEY_PREFIX = "rate-limit:";

    // Atomically increments the counter for the current fixed window.
    // KEYS[1] = counter key (includes clock-aligned window start)
    // ARGV[1] = TTL seconds (seconds until window reset)
    // Returns: [count, ttlSeconds]
    private static final DefaultRedisScript<List> SCRIPT = new DefaultRedisScript<>(
            "local current = redis.call('INCR', KEYS[1]) " +
            "local ttl = redis.call('TTL', KEYS[1]) " +
            "if current == 1 or ttl < 0 then " +
            "  redis.call('EXPIRE', KEYS[1], ARGV[1]) " +
            "  ttl = tonumber(ARGV[1]) " +
            "end " +
            "return {current, ttl}",
            List.class);

    private final StringRedisTemplate redis;

    public RedisRateLimitStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public Consumption incrementAndGet(String bucket, String identity, long windowStartEpochSec, long ttlSeconds) {
        String key = KEY_PREFIX + sanitize(bucket) + ":" + sanitize(identity) + ":" + windowStartEpochSec;
        try {
            List<?> result = redis.execute(SCRIPT, List.of(key), String.valueOf(Math.max(1, ttlSeconds)));
            if (result == null || result.size() < 2) {
                throw new RateLimitUnavailableException("Rate limit store returned an invalid response", null);
            }
            long count = toLong(result.get(0));
            long ttl = toLong(result.get(1));
            if (ttl < 0) {
                ttl = Math.max(1, ttlSeconds);
            }
            return new Consumption(count, ttl);
        } catch (RateLimitUnavailableException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Rate limit store unavailable: {}", e.getClass().getSimpleName());
            throw new RateLimitUnavailableException("Rate limit store unavailable", e);
        }
    }

    private static long toLong(Object value) {
        if (value instanceof Number n) return n.longValue();
        return Long.parseLong(String.valueOf(value));
    }

    private static String sanitize(String value) {
        if (value == null || value.isBlank()) return "unknown";
        // keep keys readable and bounded; bucket/identity are controlled/internal values
        String v = value.trim();
        if (v.length() > 200) v = v.substring(0, 200);
        return v;
    }
}
