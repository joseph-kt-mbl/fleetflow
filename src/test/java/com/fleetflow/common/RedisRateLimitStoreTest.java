package com.fleetflow.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@Testcontainers(disabledWithoutDocker = true)
class RedisRateLimitStoreTest {

    @Container
    static final GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    @Test
    void incrementsAndIsIsolatedByBucketAndIdentity() {
        RedisRateLimitStore store = newStore();

        RateLimitStore.Consumption a1 = store.incrementAndGet("login", "1.2.3.4", 1000, 60);
        RateLimitStore.Consumption a2 = store.incrementAndGet("login", "1.2.3.4", 1000, 60);
        RateLimitStore.Consumption otherIp = store.incrementAndGet("login", "5.6.7.8", 1000, 60);
        RateLimitStore.Consumption otherBucket = store.incrementAndGet("refresh", "1.2.3.4", 1000, 60);

        assertEquals(1, a1.count());
        assertEquals(2, a2.count());
        assertEquals(1, otherIp.count());
        assertEquals(1, otherBucket.count());
        assertTrue(a2.retryAfterSeconds() > 0);
        assertTrue(a2.retryAfterSeconds() <= 60);
    }

    @Test
    void fixedWindowResetUsesWindowStartInKey() {
        RedisRateLimitStore store = newStore();

        RateLimitStore.Consumption firstWindow = store.incrementAndGet("login", "10.0.0.1", 2000, 60);
        RateLimitStore.Consumption sameWindow = store.incrementAndGet("login", "10.0.0.1", 2000, 60);
        RateLimitStore.Consumption nextWindow = store.incrementAndGet("login", "10.0.0.1", 2060, 60);

        assertEquals(1, firstWindow.count());
        assertEquals(2, sameWindow.count());
        assertEquals(1, nextWindow.count(), "new fixed window must get a fresh counter");
    }

    @Test
    void windowKeyExpires() throws Exception {
        RedisRateLimitStore store = newStore();

        store.incrementAndGet("login", "expire-me", 3000, 1);
        String key = "rate-limit:5:login:9:expire-me:3000";

        // wait for Redis TTL expiry
        Thread.sleep(1500);
        Boolean exists = storeStringRedisTemplate().hasKey(key);

        assertEquals(Boolean.FALSE, exists);
    }

    @Test
    void concurrentRequestsAreCountedAtomically() throws Exception {
        RedisRateLimitStore store = newStore();
        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Callable<Long>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            tasks.add(() -> {
                ready.countDown();
                go.await();
                return store.incrementAndGet("login", "concurrent-ip", 4000, 60).count();
            });
        }
        try {
            List<Future<Long>> futures = new ArrayList<>();
            for (Callable<Long> task : tasks) futures.add(pool.submit(task));
            ready.await(10, TimeUnit.SECONDS);
            go.countDown();
            List<Long> counts = new ArrayList<>();
            for (Future<Long> f : futures) counts.add(f.get(10, TimeUnit.SECONDS));
            assertEquals(threads, counts.stream().distinct().count(), "each concurrent increment must get a unique count");
            assertTrue(counts.contains((long) threads));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void rejectsBlankOrNullPartsWithoutWritingAKey() {
        RedisRateLimitStore store = newStore();

        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet("  ", "1.2.3.4", 5000, 60));
        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet(null, "1.2.3.4", 5000, 60));
        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet("login", "  ", 6000, 60));
        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet("login", null, 6000, 60));

        // No placeholder ("unknown") counters were created.
        assertEquals(Set.of(), storeStringRedisTemplate().keys("rate-limit:*1.2.3.4:5000"));
        assertEquals(Set.of(), storeStringRedisTemplate().keys("rate-limit:*:6000"));
    }

    @Test
    void rejectsOverlongPartsWithoutTruncating() {
        RedisRateLimitStore store = newStore();
        String tooLong = "x".repeat(201);

        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet(tooLong, "1.2.3.4", 7000, 60));
        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet("login", tooLong, 7000, 60));

        assertEquals(Set.of(), storeStringRedisTemplate().keys("rate-limit:*:7000"));
    }

    @Test
    void lengthPrefixKeepsKeysUnambiguousWhenPartsContainTheDelimiter() {
        RedisRateLimitStore store = newStore();

        // Naive "bucket:identity" concatenation would make these collide into one counter.
        RateLimitStore.Consumption first = store.incrementAndGet("login", "a:b", 8000, 60);
        RateLimitStore.Consumption second = store.incrementAndGet("login:a", "b", 8000, 60);

        assertEquals(1, first.count());
        assertEquals(1, second.count(), "different bucket/identity tuples must never share a counter");
    }

    @Test
    void handlesIpv6Identities() {
        RedisRateLimitStore store = newStore();

        assertEquals(1, store.incrementAndGet("login", "2001:db8::1", 9000, 60).count());
        assertEquals(2, store.incrementAndGet("login", "2001:db8::1", 9000, 60).count());
        assertEquals(1, store.incrementAndGet("login", "2001:db8::2", 9000, 60).count());
    }

    private static RedisRateLimitStore newStore() {
        return new RedisRateLimitStore(storeStringRedisTemplate());
    }

    private static StringRedisTemplate storeStringRedisTemplate() {
        LettuceConnectionFactory factory = new LettuceConnectionFactory(redis.getHost(), redis.getMappedPort(6379));
        factory.afterPropertiesSet();
        StringRedisTemplate template = new StringRedisTemplate(factory);
        template.afterPropertiesSet();
        return template;
    }
}
