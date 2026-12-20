package com.fleetflow.common;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-JVM fixed-window counter store used as a degraded mode when Redis is unavailable.
 *
 * <p>Counters are keyed by bucket, identity and clock-aligned window start, so they are shared between
 * requests in the same window and dropped once the window rolls over. This store is per instance and
 * loses its state on restart; it keeps abuse protection working during a Redis outage rather than
 * enforcing a global limit across replicas.
 */
public class InMemoryRateLimitStore implements RateLimitStore {

    public static final int DEFAULT_MAX_ENTRIES = 100_000;

    private final int maxEntries;
    private final ConcurrentHashMap<Key, AtomicLong> counters = new ConcurrentHashMap<>();

    record Key(String bucket, String identity, long windowStartEpochSec) {}

    public InMemoryRateLimitStore() {
        this(DEFAULT_MAX_ENTRIES);
    }

    public InMemoryRateLimitStore(int maxEntries) {
        if (maxEntries <= 0) {
            throw new IllegalArgumentException("maxEntries must be positive");
        }
        this.maxEntries = maxEntries;
    }

    @Override
    public Consumption incrementAndGet(String bucket, String identity, long windowStartEpochSec, long ttlSeconds) {
        String bucketPart = RateLimitStore.requireKeyPart("bucket", bucket);
        String identityPart = RateLimitStore.requireKeyPart("identity", identity);
        Key key = new Key(bucketPart, identityPart, windowStartEpochSec);

        AtomicLong counter = counters.get(key);
        if (counter == null) {
            evictExpired(windowStartEpochSec);
            if (counters.size() >= maxEntries) {
                throw new RateLimitUnavailableException("In-memory rate limit store is full", null);
            }
            AtomicLong fresh = new AtomicLong();
            AtomicLong raced = counters.putIfAbsent(key, fresh);
            counter = raced != null ? raced : fresh;
        }
        long count = counter.incrementAndGet();
        return new Consumption(count, Math.max(1, ttlSeconds));
    }

    /** Drops counters from windows that can no longer be requested; the window start is part of the key. */
    private void evictExpired(long currentWindowStartEpochSec) {
        counters.keySet().removeIf(k -> k.windowStartEpochSec() < currentWindowStartEpochSec);
    }

    /** Number of retained counters (diagnostics and tests). */
    public int size() {
        return counters.size();
    }
}
