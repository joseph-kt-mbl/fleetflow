package com.fleetflow.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class InMemoryRateLimitStoreTest {

    @Test
    void incrementsPerWindowBucketAndIdentity() {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore();

        assertEquals(1, store.incrementAndGet("login", "1.2.3.4", 1000, 60).count());
        assertEquals(2, store.incrementAndGet("login", "1.2.3.4", 1000, 60).count());
        assertEquals(1, store.incrementAndGet("login", "5.6.7.8", 1000, 60).count());
        assertEquals(1, store.incrementAndGet("refresh", "1.2.3.4", 1000, 60).count());
        assertEquals(1, store.incrementAndGet("login", "1.2.3.4", 1060, 60).count(), "new window gets a fresh counter");
    }

    @Test
    void retryAfterIsAtLeastOneSecond() {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore();

        assertEquals(1, store.incrementAndGet("login", "ip", 1000, 0).retryAfterSeconds());
        assertEquals(60, store.incrementAndGet("login", "ip", 1000, 60).retryAfterSeconds());
    }

    @Test
    void evictsCountersFromPreviousWindows() {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore();
        store.incrementAndGet("login", "a", 1000, 60);
        store.incrementAndGet("login", "b", 1000, 60);
        assertEquals(2, store.size());

        store.incrementAndGet("login", "a", 1060, 60);

        assertEquals(1, store.size(), "previous window counters must be dropped");
    }

    @Test
    void rejectsBlankOrOverlongParts() {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore();

        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet(" ", "1.2.3.4", 1000, 60));
        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet("login", null, 1000, 60));
        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet("x".repeat(201), "1.2.3.4", 1000, 60));
        assertEquals(0, store.size());
    }

    @Test
    void refusesToGrowPastMaxEntriesButStillCountsExistingKeys() {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(2);
        store.incrementAndGet("login", "a", 1000, 60);
        store.incrementAndGet("login", "b", 1000, 60);

        assertEquals(2, store.incrementAndGet("login", "a", 1000, 60).count());
        assertThrows(RateLimitUnavailableException.class, () -> store.incrementAndGet("login", "c", 1000, 60));

        // The next window evicts the old counters and accepts new keys again.
        assertEquals(1, store.incrementAndGet("login", "c", 1060, 60).count());
    }

    @Test
    void countsConcurrentRequestsAtomically() throws Exception {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore();
        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch go = new CountDownLatch(1);
            List<Callable<Long>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                tasks.add(() -> {
                    ready.countDown();
                    go.await();
                    return store.incrementAndGet("login", "ip", 1000, 60).count();
                });
            }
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
}
