package com.islandride.core.security;

import com.islandride.core.exception.RateLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimitServiceTest {

    private FakeRedisTemplate fakeRedisTemplate;
    private ObjectProvider<StringRedisTemplate> redisProvider;

    static class FakeRedisTemplate extends StringRedisTemplate {
        List<?> returnResult;
        RuntimeException throwException;
        final List<Object> capturedSuffixes = new ArrayList<>();
        final List<String> deletedKeys = new ArrayList<>();
        int executeCallCount = 0;

        @Override
        public Boolean delete(String key) {
            deletedKeys.add(key);
            return true;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T execute(RedisScript<T> script, List<String> keys, Object... args) {
            executeCallCount++;
            if (throwException != null) {
                throw throwException;
            }
            if (args != null && args.length >= 3) {
                capturedSuffixes.add(args[2]);
            }
            return (T) returnResult;
        }
    }

    private static <T> ObjectProvider<T> providerOf(T instance) {
        return new ObjectProvider<>() {
            @Override
            public T getObject(Object... args) { return instance; }
            @Override
            public T getIfAvailable() { return instance; }
            @Override
            public T getIfUnique() { return instance; }
            @Override
            public T getObject() { return instance; }
        };
    }

    @BeforeEach
    void setUp() {
        fakeRedisTemplate = new FakeRedisTemplate();
        redisProvider = providerOf(fakeRedisTemplate);
    }

    @Test
    @DisplayName("Redis sliding window allows requests below limit using Redis TIME")
    void redisSlidingWindowAllowsRequestsBelowLimit() {
        long mockServerTime = 1700000000000L;
        fakeRedisTemplate.returnResult = List.of(1L, 4L, 0L, mockServerTime);

        RateLimitService service = new RateLimitService(redisProvider, true);
        RateLimitService.RateLimitResult result = service.tryAcquire("test-bucket", 5, Duration.ofMinutes(1));

        assertThat(result.allowed()).isTrue();
        assertThat(result.remainingRequests()).isEqualTo(4L);
        assertThat(result.retryAfterSeconds()).isEqualTo(0L);
        assertThat(result.fallbackActive()).isFalse();
        assertThat(result.serverTimeMs()).isEqualTo(mockServerTime);
    }

    @Test
    @DisplayName("Redis sliding window rejects request exceeding limit and calculates Retry-After from Redis TIME")
    void redisSlidingWindowRejectsWhenLimitExceeded() {
        long mockServerTime = 1700000000000L;
        fakeRedisTemplate.returnResult = List.of(0L, 0L, 45L, mockServerTime);

        RateLimitService service = new RateLimitService(redisProvider, true);
        RateLimitService.RateLimitResult result = service.tryAcquire("test-bucket", 5, Duration.ofMinutes(1));

        assertThat(result.allowed()).isFalse();
        assertThat(result.remainingRequests()).isEqualTo(0L);
        assertThat(result.retryAfterSeconds()).isEqualTo(45L);
        assertThat(result.fallbackActive()).isFalse();
        assertThat(result.serverTimeMs()).isEqualTo(mockServerTime);

        // checkLimit must throw RateLimitExceededException with matching retryAfter
        assertThatThrownBy(() -> service.checkLimit("test-bucket", 5, Duration.ofMinutes(1)))
                .isInstanceOf(RateLimitExceededException.class)
                .satisfies(ex -> assertThat(((RateLimitExceededException) ex).getRetryAfterSeconds()).isEqualTo(45L));
    }

    @Test
    @DisplayName("Every request receives a unique UUID member suffix to prevent millisecond collisions")
    void uniqueZsetMemberGeneratedPerRequest() {
        long mockServerTime = 1700000000000L;
        fakeRedisTemplate.returnResult = List.of(1L, 9L, 0L, mockServerTime);

        RateLimitService service = new RateLimitService(redisProvider, true);

        service.tryAcquire("bucket", 10, Duration.ofMinutes(1));
        service.tryAcquire("bucket", 10, Duration.ofMinutes(1));

        assertThat(fakeRedisTemplate.executeCallCount).isEqualTo(2);
        List<Object> capturedSuffixes = fakeRedisTemplate.capturedSuffixes;
        assertThat(capturedSuffixes).hasSize(2);
        assertThat(capturedSuffixes.get(0)).isNotEqualTo(capturedSuffixes.get(1));
    }

    @Test
    @DisplayName("Redis unavailable gracefully falls back to local in-memory sliding window and logs alert")
    void redisUnavailableTriggersInMemoryFallback() {
        fakeRedisTemplate.throwException = new RedisConnectionFailureException("Redis server disconnected");

        RateLimitService service = new RateLimitService(redisProvider, true);

        // Requests below limit succeed via fallback
        for (int i = 0; i < 3; i++) {
            RateLimitService.RateLimitResult result = service.tryAcquire("fallback-bucket", 3, Duration.ofSeconds(10));
            assertThat(result.allowed()).isTrue();
            assertThat(result.fallbackActive()).isTrue();
        }

        // 4th request exceeds in-memory limit and is blocked with retry-after
        RateLimitService.RateLimitResult exceeded = service.tryAcquire("fallback-bucket", 3, Duration.ofSeconds(10));
        assertThat(exceeded.allowed()).isFalse();
        assertThat(exceeded.fallbackActive()).isTrue();
        assertThat(exceeded.retryAfterSeconds()).isGreaterThan(0L);

        assertThatThrownBy(() -> service.checkLimit("fallback-bucket", 3, Duration.ofSeconds(10)))
                .isInstanceOf(RateLimitExceededException.class)
                .satisfies(ex -> assertThat(((RateLimitExceededException) ex).getRetryAfterSeconds()).isGreaterThan(0L));
    }

    @Test
    @DisplayName("In-memory fallback enforces sliding-window expiration")
    void inMemoryFallbackSlidingWindowExpiration() throws InterruptedException {
        RateLimitService service = new RateLimitService(providerOf(null), true);

        Duration window = Duration.ofMillis(200);

        // Consume all 2 slots
        assertThat(service.tryAcquire("expiring-bucket", 2, window).allowed()).isTrue();
        assertThat(service.tryAcquire("expiring-bucket", 2, window).allowed()).isTrue();

        // 3rd request is blocked
        assertThat(service.tryAcquire("expiring-bucket", 2, window).allowed()).isFalse();

        // Wait for sliding window to elapse
        Thread.sleep(250);

        // Quota is restored
        RateLimitService.RateLimitResult restored = service.tryAcquire("expiring-bucket", 2, window);
        assertThat(restored.allowed()).isTrue();
        assertThat(restored.remainingRequests()).isEqualTo(1L);
    }

    @Test
    @DisplayName("In-memory fallback handles high-concurrency requests safely without race conditions")
    void inMemoryFallbackHandlesConcurrentRequests() throws Exception {
        RateLimitService service = new RateLimitService(providerOf(null), true);

        int maxRequests = 10;
        int totalThreads = 30;
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalThreads);

        AtomicInteger allowedCount = new AtomicInteger(0);
        AtomicInteger deniedCount = new AtomicInteger(0);
        ConcurrentLinkedQueue<Throwable> workerErrors = new ConcurrentLinkedQueue<>();

        for (int i = 0; i < totalThreads; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    RateLimitService.RateLimitResult result = service.tryAcquire("concurrent-bucket", maxRequests, Duration.ofMinutes(1));
                    if (result.allowed()) {
                        allowedCount.incrementAndGet();
                    } else {
                        deniedCount.incrementAndGet();
                    }
                } catch (Throwable e) {
                    workerErrors.add(e);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertThat(doneLatch.await(5, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(workerErrors).isEmpty();

        // Exactly maxRequests must be allowed, the rest denied
        assertThat(allowedCount.get()).isEqualTo(maxRequests);
        assertThat(deniedCount.get()).isEqualTo(totalThreads - maxRequests);
    }

    @Test
    @DisplayName("Fallback counters expire and are safely pruned using monotonic clock; strictly bounded memory")
    void fallbackCountersExpireAndPrune() {
        AtomicLong monotonicClock = new AtomicLong(100_000_000_000L); // 100 seconds
        RateLimitService service = new RateLimitService(providerOf(null), true, monotonicClock::get);

        // Insert 600 distinct buckets
        for (int i = 0; i < 600; i++) {
            service.tryAcquire("key-" + i, 10, Duration.ofMinutes(1));
        }

        assertThat(service.getFallbackWindowCount()).isEqualTo(600);

        // Pruning with current monotonic time does not prune active items
        service.pruneFallbackEntriesIfNecessary();
        assertThat(service.getFallbackWindowCount()).isEqualTo(600);

        // Advance monotonic time by 10 minutes (beyond the 1 min expiration cutoff)
        monotonicClock.addAndGet(Duration.ofMinutes(10).toNanos());
        service.pruneFallbackEntriesIfNecessary();

        // Inactive entries are pruned
        assertThat(service.getFallbackWindowCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("Disabled rate limiting allows all requests unconditionally")
    void disabledRateLimitingAllowsAllRequests() {
        RateLimitService disabledService = new RateLimitService(redisProvider, false);
        RateLimitService.RateLimitResult result = disabledService.tryAcquire("any-bucket", 5, Duration.ofMinutes(1));

        assertThat(result.allowed()).isTrue();
        assertThat(result.remainingRequests()).isEqualTo(5L);
        assertThat(fakeRedisTemplate.executeCallCount).isEqualTo(0);
    }

    @Test
    @DisplayName("Capacity exhaustion preserves active buckets; flood attack cannot reset client quotas")
    void capacityExhaustionPreservesActiveBuckets() {
        RateLimitService service = new RateLimitService(providerOf(null), true);
        service.setMaxFallbackEntriesForTesting(10);

        try {
            // Target client consumes their 3 allowed requests
            String targetKey = "client:target-account";
            Duration window = Duration.ofMinutes(1);
            assertThat(service.tryAcquire(targetKey, 3, window).allowed()).isTrue();
            assertThat(service.tryAcquire(targetKey, 3, window).allowed()).isTrue();
            assertThat(service.tryAcquire(targetKey, 3, window).allowed()).isTrue();

            // 4th request is denied
            RateLimitService.RateLimitResult blocked = service.tryAcquire(targetKey, 3, window);
            assertThat(blocked.allowed()).isFalse();

            // Attacker floods with 50 distinct fake keys to exhaust capacity
            for (int i = 0; i < 50; i++) {
                service.tryAcquire("attacker:flood-" + i, 3, window);
            }

            // In-memory bucket count is strictly capped at maxFallbackEntries (10)
            assertThat(service.getFallbackWindowCount()).isEqualTo(10);

            // Crucial: The target client's bucket was NOT evicted!
            // When target client attempts a request, their bucket is still in memory and still BLOCKED!
            RateLimitService.RateLimitResult targetCheck = service.tryAcquire(targetKey, 3, window);
            assertThat(targetCheck.allowed()).isFalse();
            assertThat(targetCheck.retryAfterSeconds()).isGreaterThan(0L);

            // Verify checkLimit also throws RateLimitExceededException for target client
            assertThatThrownBy(() -> service.checkLimit(targetKey, 3, window))
                    .isInstanceOf(RateLimitExceededException.class);
        } finally {
            service.resetMaxFallbackEntries();
        }
    }

    @Test
    @DisplayName("Capacity exhaustion routes new unmapped keys to shared conservative overflow bucket")
    void capacityExhaustionRoutesToSharedOverflowBucket() {
        RateLimitService service = new RateLimitService(providerOf(null), true);
        service.setMaxFallbackEntriesForTesting(5);

        try {
            Duration window = Duration.ofMinutes(1);
            int maxPerKey = 2;

            // Fill all 5 slots with active buckets
            for (int i = 1; i <= 5; i++) {
                service.tryAcquire("active-slot-" + i, maxPerKey, window);
            }
            assertThat(service.getFallbackWindowCount()).isEqualTo(5);

            // Now capacity is exhausted. New unmapped keys hit the shared overflow bucket.
            // Shared overflow bucket enforces conservative rate limiting across all overflow traffic:
            RateLimitService.RateLimitResult overflow1 = service.tryAcquire("overflow-key-A", maxPerKey, window);
            assertThat(overflow1.allowed()).isTrue();
            assertThat(overflow1.fallbackActive()).isTrue();

            RateLimitService.RateLimitResult overflow2 = service.tryAcquire("overflow-key-B", maxPerKey, window);
            assertThat(overflow2.allowed()).isTrue();

            // 3rd overflow request exceeds the shared overflow limit of 2 and is blocked!
            RateLimitService.RateLimitResult overflow3 = service.tryAcquire("overflow-key-C", maxPerKey, window);
            assertThat(overflow3.allowed()).isFalse();
            assertThat(overflow3.fallbackActive()).isTrue();
            assertThat(overflow3.retryAfterSeconds()).isGreaterThan(0L);

            // Verify map size never exceeded 5
            assertThat(service.getFallbackWindowCount()).isEqualTo(5);
        } finally {
            service.resetMaxFallbackEntries();
        }
    }

    @Test
    @DisplayName("Capacity exhaustion purges expired buckets first before resorting to overflow")
    void capacityExhaustionPurgesExpiredBucketsFirst() throws InterruptedException {
        RateLimitService service = new RateLimitService(providerOf(null), true);
        service.setMaxFallbackEntriesForTesting(3);

        try {
            Duration shortWindow = Duration.ofMillis(50);

            // Fill 3 slots with short-window buckets
            service.tryAcquire("short-1", 1, shortWindow);
            service.tryAcquire("short-2", 1, shortWindow);
            service.tryAcquire("short-3", 1, shortWindow);
            assertThat(service.getFallbackWindowCount()).isEqualTo(3);

            // Wait for short window to elapse
            Thread.sleep(70);

            // New key arrives when size == 3. Expired buckets are purged first!
            RateLimitService.RateLimitResult result = service.tryAcquire("new-fresh-key", 5, Duration.ofMinutes(1));
            assertThat(result.allowed()).isTrue();

            // Expired slots were cleared, new key got allocated its own bucket
            assertThat(service.getFallbackWindowCount()).isLessThanOrEqualTo(3);
            assertThat(service.getFallbackWindowCount()).isGreaterThanOrEqualTo(1);
        } finally {
            service.resetMaxFallbackEntries();
        }
    }

    @Test
    @DisplayName("High-concurrency flood attack maintains quota integrity and strictly bounds memory")
    void concurrentFloodMaintainsQuotaIntegrity() throws Exception {
        RateLimitService service = new RateLimitService(providerOf(null), true);
        int maxCapacity = 20;
        service.setMaxFallbackEntriesForTesting(maxCapacity);

        try {
            Duration window = Duration.ofMinutes(1);
            String protectedKey = "protected-victim";

            // Target client consumes quota
            assertThat(service.tryAcquire(protectedKey, 2, window).allowed()).isTrue();
            assertThat(service.tryAcquire(protectedKey, 2, window).allowed()).isTrue();
            assertThat(service.tryAcquire(protectedKey, 2, window).allowed()).isFalse();

            // 20 concurrent threads flood unique keys while checking victim
            int totalThreads = 20;
            ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(totalThreads);
            AtomicInteger victimEverAllowed = new AtomicInteger(0);
            ConcurrentLinkedQueue<Throwable> workerErrors = new ConcurrentLinkedQueue<>();

            for (int t = 0; t < totalThreads; t++) {
                final int threadId = t;
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        for (int i = 0; i < 50; i++) {
                            service.tryAcquire("flood-" + threadId + "-" + i, 2, window);
                            // Interleaved check on protected client: must NEVER be allowed!
                            if (service.tryAcquire(protectedKey, 2, window).allowed()) {
                                victimEverAllowed.incrementAndGet();
                            }
                        }
                    } catch (Throwable e) {
                        workerErrors.add(e);
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
            executor.shutdown();

            assertThat(workerErrors).isEmpty();

            // Protected client was NEVER allowed during the entire concurrent flood
            assertThat(victimEverAllowed.get()).isEqualTo(0);

            // Fallback bucket count is strictly bounded to maxCapacity with zero race overshoot
            assertThat(service.getFallbackWindowCount()).isEqualTo(maxCapacity);
        } finally {
            service.resetMaxFallbackEntries();
        }
    }

    @Test
    @DisplayName("Expiry/removal race safety: concurrent refresh and pruning cannot evict refreshed active bucket")
    void concurrentBucketRefreshAndPruningRaceSafety() throws Exception {
        RateLimitService service = new RateLimitService(providerOf(null), true);

        String raceKey = "race-test-bucket";
        Duration shortWindow = Duration.ofMillis(30);

        // Initial request to populate bucket
        assertThat(service.tryAcquire(raceKey, 5, shortWindow).allowed()).isTrue();

        // Let it reach expiration threshold
        Thread.sleep(40);

        int iterations = 100;
        ExecutorService executor = Executors.newFixedThreadPool(4);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(4);
        AtomicInteger successfulRequests = new AtomicInteger(0);
        ConcurrentLinkedQueue<Throwable> workerErrors = new ConcurrentLinkedQueue<>();

        // Thread 1 & 2: Pruning threads attempting to purge expired buckets
        for (int p = 0; p < 2; p++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int i = 0; i < iterations; i++) {
                        service.pruneExpiredBuckets(System.nanoTime());
                        Thread.yield();
                    }
                } catch (Throwable e) {
                    workerErrors.add(e);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        // Thread 3 & 4: Traffic threads actively refreshing and using the bucket
        for (int r = 0; r < 2; r++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int i = 0; i < iterations; i++) {
                        RateLimitService.RateLimitResult res = service.tryAcquire(raceKey, 5, shortWindow);
                        if (res.allowed()) {
                            successfulRequests.incrementAndGet();
                        }
                        Thread.yield();
                    }
                } catch (Throwable e) {
                    workerErrors.add(e);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(workerErrors).isEmpty();

        // System remained completely consistent, no exceptions thrown
        assertThat(successfulRequests.get()).isGreaterThan(0);

        // Immediate check while active must find bucket in fallbackWindows
        RateLimitService.RateLimitResult check = service.tryAcquire(raceKey, 50, Duration.ofMinutes(1));
        assertThat(check.allowed()).isTrue();
        assertThat(service.getFallbackWindowCount()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Shared overflow handles differing limits and window durations conservatively without weakening")
    void sharedOverflowHandlesDifferentLimitsAndDurationsWithoutWeakening() {
        RateLimitService service = new RateLimitService(providerOf(null), true);
        service.setMaxFallbackEntriesForTesting(1);

        try {
            // Fill the only 1 dedicated slot
            service.tryAcquire("slot-1", 5, Duration.ofMinutes(1));
            assertThat(service.getFallbackWindowCount()).isEqualTo(1);

            // Now all other keys go to sharedOverflowWindow
            Duration longWindow = Duration.ofSeconds(60);   // e.g. Password Reset (limit 1, 60s)
            Duration shortWindow = Duration.ofSeconds(2);   // e.g. Catalog (limit 5, 2s)
            Duration mediumWindow = Duration.ofSeconds(10); // e.g. Login (limit 2, 10s)

            // 1. Long window request (limit 1)
            RateLimitService.RateLimitResult longRes1 = service.tryAcquire("overflow-long-1", 1, longWindow);
            assertThat(longRes1.allowed()).isTrue();

            // 2. Second long window request immediately arrives: must be DENIED
            RateLimitService.RateLimitResult longRes2 = service.tryAcquire("overflow-long-2", 1, longWindow);
            assertThat(longRes2.allowed()).isFalse();
            assertThat(longRes2.retryAfterSeconds()).isGreaterThan(0L);

            // 3. Short window request arrives: limit 5 in 2s
            // Total requests in trailing 2s is 1 (longRes1 was just added). 1 < 5 -> ALLOWED!
            RateLimitService.RateLimitResult shortRes1 = service.tryAcquire("overflow-short-1", 5, shortWindow);
            assertThat(shortRes1.allowed()).isTrue();

            // 4. CRITICAL WEAKENING CHECK:
            // The short-window evaluation must NOT have pruned or reset the long-window timestamp!
            // A third long-window request must STILL BE DENIED!
            RateLimitService.RateLimitResult longRes3 = service.tryAcquire("overflow-long-3", 1, longWindow);
            assertThat(longRes3.allowed()).isFalse();
            assertThat(longRes3.retryAfterSeconds()).isGreaterThan(0L);

            // 5. Medium window (limit 2, 10s):
            // In trailing 10s, we have longRes1 and shortRes1 (total 2 allowed requests).
            // Request with limit 2 in 10s: 2 >= 2 -> DENIED!
            RateLimitService.RateLimitResult medRes = service.tryAcquire("overflow-med-1", 2, mediumWindow);
            assertThat(medRes.allowed()).isFalse();
            assertThat(medRes.retryAfterSeconds()).isGreaterThan(0L);

            // 6. Request with limit 10 in 10s: 2 < 10 -> ALLOWED!
            RateLimitService.RateLimitResult highLimitRes = service.tryAcquire("overflow-high-1", 10, mediumWindow);
            assertThat(highLimitRes.allowed()).isTrue();

            // Map size is strictly preserved at 1 throughout
            assertThat(service.getFallbackWindowCount()).isEqualTo(1);
        } finally {
            service.resetMaxFallbackEntries();
        }
    }

    @Test
    @DisplayName("Full-scale 10,000 capacity boundary enforces overflow without evicting active keys")
    void fullScale10000CapacityBoundary() {
        RateLimitService service = new RateLimitService(providerOf(null), true);

        Duration window = Duration.ofMinutes(5);

        // Pre-populate 10,000 distinct active entries
        for (int i = 0; i < 10_000; i++) {
            service.tryAcquire("key-" + i, 5, window);
        }

        assertThat(service.getFallbackWindowCount()).isEqualTo(10_000);

        // Request 10,001 exceeds capacity: routed to shared overflow without evicting key-0
        RateLimitService.RateLimitResult overflowResult = service.tryAcquire("key-10001", 5, window);
        assertThat(overflowResult.allowed()).isTrue();
        assertThat(overflowResult.fallbackActive()).isTrue();

        // Active key-0 is preserved
        RateLimitService.RateLimitResult key0Check = service.tryAcquire("key-0", 5, window);
        assertThat(key0Check.allowed()).isTrue();
        // Since key-0 had 1 request before, it now has 2 requests (remaining 3)
        assertThat(key0Check.remainingRequests()).isEqualTo(3L);

        // Size did not grow beyond 10,000
        assertThat(service.getFallbackWindowCount()).isEqualTo(10_000);
    }

    @Test
    @DisplayName("Policy isolation: 60-minute policy history is preserved when interleaved with 1-minute policy evaluations")
    void sameLogicalBucketDifferentPoliciesDoNotBleedOrDestroyHistory() {
        RateLimitService service = new RateLimitService(providerOf(null), true);
        String logicalBucket = "auth:user:test@example.com";
        Duration longWindow = Duration.ofMinutes(60);
        Duration shortWindow = Duration.ofMinutes(1);

        // 1. Consume 1 request under 60-minute policy (limit 2)
        RateLimitService.RateLimitResult longRes1 = service.tryAcquire(logicalBucket, 2, longWindow);
        assertThat(longRes1.allowed()).isTrue();
        assertThat(longRes1.remainingRequests()).isEqualTo(1L);

        // 2. Consume 1 request under 1-minute policy (limit 1)
        RateLimitService.RateLimitResult shortRes1 = service.tryAcquire(logicalBucket, 1, shortWindow);
        assertThat(shortRes1.allowed()).isTrue();
        assertThat(shortRes1.remainingRequests()).isEqualTo(0L);

        // 3. Second request under 1-minute policy is denied
        RateLimitService.RateLimitResult shortRes2 = service.tryAcquire(logicalBucket, 1, shortWindow);
        assertThat(shortRes2.allowed()).isFalse();

        // 4. Evaluate 60-minute policy again: previous history must be intact!
        // Slot 2 of 2 is consumed
        RateLimitService.RateLimitResult longRes2 = service.tryAcquire(logicalBucket, 2, longWindow);
        assertThat(longRes2.allowed()).isTrue();
        assertThat(longRes2.remainingRequests()).isEqualTo(0L);

        // 5. Third request under 60-minute policy must be DENIED!
        RateLimitService.RateLimitResult longRes3 = service.tryAcquire(logicalBucket, 2, longWindow);
        assertThat(longRes3.allowed()).isFalse();
        assertThat(longRes3.retryAfterSeconds()).isGreaterThan(0L);
    }

    @Test
    @DisplayName("Policy isolation: different request limits for same logical bucket and duration are isolated")
    void differentLimitsForSameLogicalBucketAndDurationAreIsolated() {
        RateLimitService service = new RateLimitService(providerOf(null), true);
        String logicalBucket = "account:user-99";
        Duration window = Duration.ofMinutes(1);

        // Policy A: limit 2
        assertThat(service.tryAcquire(logicalBucket, 2, window).allowed()).isTrue();
        assertThat(service.tryAcquire(logicalBucket, 2, window).allowed()).isTrue();
        assertThat(service.tryAcquire(logicalBucket, 2, window).allowed()).isFalse();

        // Policy B: limit 5 on the same logical bucket
        RateLimitService.RateLimitResult b1 = service.tryAcquire(logicalBucket, 5, window);
        assertThat(b1.allowed()).isTrue();
        assertThat(b1.remainingRequests()).isEqualTo(4L);

        // Policy A remains blocked
        assertThat(service.tryAcquire(logicalBucket, 2, window).allowed()).isFalse();
    }

    @Test
    @DisplayName("Shared overflow enforces conservative aggregate protection across mixed window durations without premature pruning")
    void sharedOverflowAggregateProtectionAcrossMixedDurations() {
        RateLimitService service = new RateLimitService(providerOf(null), true);
        service.setMaxFallbackEntriesForTesting(1);

        try {
            // Fill dedicated slot
            service.tryAcquire("slot-1", 10, Duration.ofMinutes(1));
            assertThat(service.getFallbackWindowCount()).isEqualTo(1);

            Duration longWindow = Duration.ofMinutes(60);
            Duration shortWindow = Duration.ofSeconds(2);

            // Overflow: acquire 60m policy (limit 1)
            RateLimitService.RateLimitResult long1 = service.tryAcquire("overflow-account", 1, longWindow);
            assertThat(long1.allowed()).isTrue();

            // Overflow: short window request evaluated in the same aggregate queue
            RateLimitService.RateLimitResult short1 = service.tryAcquire("overflow-short", 5, shortWindow);
            assertThat(short1.allowed()).isTrue();

            // Overflow: aggregate protection preserves longWindow cutoff; all requests in last 60m are counted
            // Total aggregate requests in 60m is 2 (long1 + short1) >= limit 1 -> DENIED
            RateLimitService.RateLimitResult long2 = service.tryAcquire("overflow-account", 1, longWindow);
            assertThat(long2.allowed()).isFalse();
            assertThat(long2.retryAfterSeconds()).isGreaterThan(0L);
        } finally {
            service.resetMaxFallbackEntries();
        }
    }

    @Test
    @DisplayName("Concurrent multi-policy evaluation and pruning maintains quota integrity and stability")
    void concurrentMultiPolicyEvaluationAndPruning() throws Exception {
        RateLimitService service = new RateLimitService(providerOf(null), true);
        int totalThreads = 16;
        int iterations = 100;
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalThreads);
        ConcurrentLinkedQueue<Throwable> workerErrors = new ConcurrentLinkedQueue<>();

        String bucket = "concurrent-policy-bucket";
        Duration p1 = Duration.ofMillis(50);
        Duration p2 = Duration.ofMinutes(1);

        for (int t = 0; t < totalThreads; t++) {
            final int threadId = t;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int i = 0; i < iterations; i++) {
                        if (threadId % 3 == 0) {
                            service.pruneExpiredBuckets(System.nanoTime());
                        } else if (threadId % 2 == 0) {
                            service.tryAcquire(bucket, 10, p1);
                        } else {
                            service.tryAcquire(bucket, 5, p2);
                        }
                        Thread.yield();
                    }
                } catch (Throwable e) {
                    workerErrors.add(e);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(workerErrors).isEmpty();
    }

    @Test
    @DisplayName("Key safety: canonical length-prefixing prevents delimiter collision attacks")
    void delimiterCollisionAttacksArePrevented() {
        // Attempt to craft collisions using colon delimiters
        String key1 = "tenant:1:60000";
        String key2 = "tenant:1";

        // Without length prefixing, key1 with 1000ms could collide with key2 with 600001000ms
        String effective1 = RateLimitService.buildEffectiveKey(key1, 1000L, 5);
        String effective2 = RateLimitService.buildEffectiveKey(key2, 600001000L, 5);

        assertThat(effective1).isNotEqualTo(effective2);

        String redisKey1 = RateLimitService.buildRedisKey(key1, 1000L, 5);
        String redisKey2 = RateLimitService.buildRedisKey(key2, 600001000L, 5);

        assertThat(redisKey1).isNotEqualTo(redisKey2);
        assertThat(redisKey1).startsWith("ratelimit:");
        assertThat(redisKey2).startsWith("ratelimit:");
    }

    @Test
    @DisplayName("Key safety: sensitive identifiers and emails are never exposed in Redis keys")
    void sensitiveIdentifiersAreNotExposedInRedisKeys() {
        String sensitiveEmail = "tourist.john.doe+island@example.com";
        String sensitiveAccountId = "acc_bank_secret_99887766";
        String sensitiveKey = "login:user:" + sensitiveEmail + ":" + sensitiveAccountId;

        String redisKey = RateLimitService.buildRedisKey(sensitiveKey, 60_000L, 5);

        assertThat(redisKey).startsWith("ratelimit:");
        // Sensitive data must NEVER appear in the Redis key string
        assertThat(redisKey).doesNotContain(sensitiveEmail);
        assertThat(redisKey).doesNotContain("john");
        assertThat(redisKey).doesNotContain("example.com");
        assertThat(redisKey).doesNotContain(sensitiveAccountId);

        // Redis key must be deterministic and match expected SHA-256 length (ratelimit: + 64 hex chars = 74)
        assertThat(redisKey).hasSize("ratelimit:".length() + 64);
        assertThat(redisKey).isEqualTo(RateLimitService.buildRedisKey(sensitiveKey, 60_000L, 5));
    }

    @Test
    @DisplayName("Redis returns null result: logs security alert and falls back to in-memory limiting safely")
    void redisReturnsNullResultEntersFallbackSafely() {
        fakeRedisTemplate.returnResult = null; // null from Redis

        RateLimitService service = new RateLimitService(redisProvider, true);
        RateLimitService.RateLimitResult res1 = service.tryAcquire("test-null", 2, Duration.ofMinutes(1));

        assertThat(res1.allowed()).isTrue();
        assertThat(res1.fallbackActive()).isTrue();

        RateLimitService.RateLimitResult res2 = service.tryAcquire("test-null", 2, Duration.ofMinutes(1));
        assertThat(res2.allowed()).isTrue();
        assertThat(res2.fallbackActive()).isTrue();

        // 3rd request is blocked by fallback
        RateLimitService.RateLimitResult res3 = service.tryAcquire("test-null", 2, Duration.ofMinutes(1));
        assertThat(res3.allowed()).isFalse();
        assertThat(res3.fallbackActive()).isTrue();
    }

    @Test
    @DisplayName("Redis returns malformed or incomplete list: enters fallback without misinterpreting as allowed")
    void redisReturnsIncompleteResultEntersFallbackSafely() {
        fakeRedisTemplate.returnResult = List.of(1L, 0L); // only 2 elements instead of 4

        RateLimitService service = new RateLimitService(redisProvider, true);
        RateLimitService.RateLimitResult res = service.tryAcquire("test-incomplete", 1, Duration.ofMinutes(1));

        assertThat(res.allowed()).isTrue();
        assertThat(res.fallbackActive()).isTrue();

        // 2nd request exceeded
        RateLimitService.RateLimitResult res2 = service.tryAcquire("test-incomplete", 1, Duration.ofMinutes(1));
        assertThat(res2.allowed()).isFalse();
        assertThat(res2.fallbackActive()).isTrue();
    }

    @Test
    @DisplayName("Redis returns non-numeric elements: enters fallback safely without class cast crashes")
    void redisReturnsNonNumericElementsEntersFallbackSafely() {
        fakeRedisTemplate.returnResult = List.of("ERR", "Corrupted", "Invalid", "Data");

        RateLimitService service = new RateLimitService(redisProvider, true);
        RateLimitService.RateLimitResult res = service.tryAcquire("test-bad-types", 1, Duration.ofMinutes(1));

        assertThat(res.allowed()).isTrue();
        assertThat(res.fallbackActive()).isTrue();

        RateLimitService.RateLimitResult res2 = service.tryAcquire("test-bad-types", 1, Duration.ofMinutes(1));
        assertThat(res2.allowed()).isFalse();
        assertThat(res2.fallbackActive()).isTrue();
    }

    @Test
    @DisplayName("Monotonic clock safety: system wall-clock jumps do not reset or distort rate limits")
    void wallClockJumpsDoNotDistortRateLimits() {
        AtomicLong monotonicNanos = new AtomicLong(10_000_000_000L); // 10s
        RateLimitService service = new RateLimitService(providerOf(null), true, monotonicNanos::get);

        Duration window = Duration.ofSeconds(10);
        String bucket = "clock-jump-test";

        // Consume 2 of 2 slots
        assertThat(service.tryAcquire(bucket, 2, window).allowed()).isTrue();
        assertThat(service.tryAcquire(bucket, 2, window).allowed()).isTrue();
        assertThat(service.tryAcquire(bucket, 2, window).allowed()).isFalse();

        // Advance monotonic clock by 5s (halfway through window)
        monotonicNanos.addAndGet(Duration.ofSeconds(5).toNanos());

        // Request is STILL BLOCKED because monotonic window has not elapsed
        RateLimitService.RateLimitResult stillBlocked = service.tryAcquire(bucket, 2, window);
        assertThat(stillBlocked.allowed()).isFalse();
        assertThat(stillBlocked.retryAfterSeconds()).isLessThanOrEqualTo(5L);

        // Advance monotonic clock by remaining 6s (total 11s elapsed)
        monotonicNanos.addAndGet(Duration.ofSeconds(6).toNanos());

        // Quota is restored strictly based on monotonic elapsed duration
        RateLimitService.RateLimitResult restored = service.tryAcquire(bucket, 2, window);
        assertThat(restored.allowed()).isTrue();
    }

    @Test
    @DisplayName("Shared overflow caps maximum request limits to prevent bypass attacks")
    void sharedOverflowCapsMaxRequestsCeiling() {
        RateLimitService service = new RateLimitService(providerOf(null), true);
        service.setMaxFallbackEntriesForTesting(1);

        try {
            // Occupy the only dedicated bucket
            service.tryAcquire("slot-1", 5, Duration.ofMinutes(1));
            assertThat(service.getFallbackWindowCount()).isEqualTo(1);

            // Attacker passes an enormous limit (e.g. 50,000) to bypass overflow limiting
            Duration window = Duration.ofMinutes(1);
            int hugeLimit = 50_000;

            // First request is allowed, but remaining requests are capped at MAX_OVERFLOW_BURST_CAP - 1
            RateLimitService.RateLimitResult res1 = service.tryAcquire("attacker-bypass-1", hugeLimit, window);
            assertThat(res1.allowed()).isTrue();
            assertThat(res1.remainingRequests()).isEqualTo(RateLimitService.MAX_OVERFLOW_BURST_CAP - 1);
        } finally {
            service.resetMaxFallbackEntries();
        }
    }

    @Test
    @DisplayName("Key safety: null, blank, whitespace and literal 'default' keys never collide")
    void nullBlankAndLiteralDefaultKeysNeverCollide() {
        String keyNull = RateLimitService.buildEffectiveKey(null, 60_000L, 5);
        String keyEmpty = RateLimitService.buildEffectiveKey("", 60_000L, 5);
        String keyWhitespace = RateLimitService.buildEffectiveKey("   ", 60_000L, 5);
        String keyLiteralDefault = RateLimitService.buildEffectiveKey("default", 60_000L, 5);

        // All four keys must be completely unique and non-colliding
        assertThat(keyNull).isNotEqualTo(keyEmpty);
        assertThat(keyNull).isNotEqualTo(keyWhitespace);
        assertThat(keyNull).isNotEqualTo(keyLiteralDefault);
        assertThat(keyEmpty).isNotEqualTo(keyWhitespace);
        assertThat(keyEmpty).isNotEqualTo(keyLiteralDefault);
        assertThat(keyWhitespace).isNotEqualTo(keyLiteralDefault);
    }

    @Test
    @DisplayName("Safe duration: sub-millisecond positive duration is clamped to 1ms and enforced")
    void subMillisecondDurationClampedAndEnforced() {
        RateLimitService service = new RateLimitService(providerOf(null), true);
        Duration subMs = Duration.ofNanos(500); // 500 nanos converts to 0 ms without clamping

        // 1st request allowed
        RateLimitService.RateLimitResult r1 = service.tryAcquire("sub-ms-bucket", 1, subMs);
        assertThat(r1.allowed()).isTrue();

        // 2nd request exceeded
        RateLimitService.RateLimitResult r2 = service.tryAcquire("sub-ms-bucket", 1, subMs);
        assertThat(r2.allowed()).isFalse();
    }

    @Test
    @DisplayName("Safe duration: excessively large duration does not overflow and is clamped safely")
    void excessivelyLargeDurationHandledSafelyWithoutCrashing() {
        RateLimitService service = new RateLimitService(providerOf(null), true);
        Duration huge = Duration.ofSeconds(Long.MAX_VALUE);

        // Does not throw ArithmeticException, safely clamped to MAX_WINDOW_MS
        RateLimitService.RateLimitResult r1 = service.tryAcquire("huge-window-bucket", 2, huge);
        assertThat(r1.allowed()).isTrue();

        RateLimitService.RateLimitResult r2 = service.tryAcquire("huge-window-bucket", 2, huge);
        assertThat(r2.allowed()).isTrue();

        RateLimitService.RateLimitResult r3 = service.tryAcquire("huge-window-bucket", 2, huge);
        assertThat(r3.allowed()).isFalse();
    }

    @Test
    @DisplayName("Safe duration & limit: non-positive limits and non-positive/null durations are rejected")
    void invalidDurationsAndLimitsAreSafelyRejected() {
        RateLimitService service = new RateLimitService(providerOf(null), true);

        // Null duration rejected
        assertThat(service.tryAcquire("b1", 5, null).allowed()).isFalse();

        // Zero duration rejected
        assertThat(service.tryAcquire("b2", 5, Duration.ZERO).allowed()).isFalse();

        // Negative duration rejected
        assertThat(service.tryAcquire("b3", 5, Duration.ofSeconds(-10)).allowed()).isFalse();

        // Zero maxRequests rejected
        assertThat(service.tryAcquire("b4", 0, Duration.ofMinutes(1)).allowed()).isFalse();

        // Negative maxRequests rejected
        assertThat(service.tryAcquire("b5", -5, Duration.ofMinutes(1)).allowed()).isFalse();
    }

    @Test
    @DisplayName("Strict Redis validation: extra response elements enters fallback safely")
    void redisResponseExtraElementsEntersFallback() {
        // 5 elements returned instead of exactly 4
        fakeRedisTemplate.returnResult = List.of(1L, 0L, 0L, 1700000000000L, 999L);

        RateLimitService service = new RateLimitService(redisProvider, true);
        RateLimitService.RateLimitResult res = service.tryAcquire("test-extra", 1, Duration.ofMinutes(1));

        assertThat(res.allowed()).isTrue();
        assertThat(res.fallbackActive()).isTrue();

        RateLimitService.RateLimitResult res2 = service.tryAcquire("test-extra", 1, Duration.ofMinutes(1));
        assertThat(res2.allowed()).isFalse();
        assertThat(res2.fallbackActive()).isTrue();
    }

    @Test
    @DisplayName("Strict Redis validation: invalid or negative allowed value enters fallback safely")
    void redisResponseInvalidAllowedEntersFallback() {
        // allowed = 2 (must be 0 or 1)
        fakeRedisTemplate.returnResult = List.of(2L, 0L, 0L, 1700000000000L);

        RateLimitService service = new RateLimitService(redisProvider, true);
        RateLimitService.RateLimitResult res1 = service.tryAcquire("test-invalid-allowed", 1, Duration.ofMinutes(1));
        assertThat(res1.allowed()).isTrue();
        assertThat(res1.fallbackActive()).isTrue();

        // allowed = -1
        fakeRedisTemplate.returnResult = List.of(-1L, 0L, 0L, 1700000000000L);
        RateLimitService.RateLimitResult res2 = service.tryAcquire("test-invalid-allowed-2", 1, Duration.ofMinutes(1));
        assertThat(res2.allowed()).isTrue();
        assertThat(res2.fallbackActive()).isTrue();
    }

    @Test
    @DisplayName("Strict Redis validation: negative remaining or retry-after enters fallback safely")
    void redisResponseNegativeRemainingOrRetryAfterEntersFallback() {
        // negative remaining
        fakeRedisTemplate.returnResult = List.of(1L, -5L, 0L, 1700000000000L);
        RateLimitService service = new RateLimitService(redisProvider, true);
        assertThat(service.tryAcquire("test-neg-rem", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // negative retry-after
        fakeRedisTemplate.returnResult = List.of(0L, 0L, -30L, 1700000000000L);
        assertThat(service.tryAcquire("test-neg-retry", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();
    }

    @Test
    @DisplayName("Strict Redis validation: zero or negative redisTime enters fallback safely")
    void redisResponseInvalidServerTimeEntersFallback() {
        // zero server time
        fakeRedisTemplate.returnResult = List.of(1L, 0L, 0L, 0L);
        RateLimitService service = new RateLimitService(redisProvider, true);
        assertThat(service.tryAcquire("test-zero-time", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // negative server time
        fakeRedisTemplate.returnResult = List.of(1L, 0L, 0L, -500L);
        assertThat(service.tryAcquire("test-neg-time", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();
    }

    @Test
    @DisplayName("Strict Redis validation: fractional values enter fallback safely")
    void redisResponseFractionalValuesEnterFallback() {
        RateLimitService service = new RateLimitService(redisProvider, true);

        // Fractional allowed value (1.5)
        fakeRedisTemplate.returnResult = List.of(1.5, 0L, 0L, 1700000000000L);
        assertThat(service.tryAcquire("test-frac-allowed", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // Fractional remaining quota (2.5)
        fakeRedisTemplate.returnResult = List.of(1L, 2.5, 0L, 1700000000000L);
        assertThat(service.tryAcquire("test-frac-remaining", 5, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // Fractional retry-after (3.7)
        fakeRedisTemplate.returnResult = List.of(0L, 0L, 3.7, 1700000000000L);
        assertThat(service.tryAcquire("test-frac-retry", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // Fractional redis server timestamp
        fakeRedisTemplate.returnResult = List.of(1L, 0L, 0L, 1700000000000.5);
        assertThat(service.tryAcquire("test-frac-time", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();
    }

    @Test
    @DisplayName("Strict Redis validation: excessive remaining quota enters fallback safely")
    void redisResponseExcessiveRemainingQuotaEntersFallback() {
        RateLimitService service = new RateLimitService(redisProvider, true);
        int maxRequests = 5;

        // remaining equals maxRequests (must be between 0 and maxRequests - 1 = 4)
        fakeRedisTemplate.returnResult = List.of(1L, 5L, 0L, 1700000000000L);
        assertThat(service.tryAcquire("test-excessive-rem-1", maxRequests, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // remaining far exceeds maxRequests
        fakeRedisTemplate.returnResult = List.of(1L, 100L, 0L, 1700000000000L);
        assertThat(service.tryAcquire("test-excessive-rem-2", maxRequests, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // Boundary test: remaining == 4 (maxRequests - 1) is valid and allowed
        fakeRedisTemplate.returnResult = List.of(1L, 4L, 0L, 1700000000000L);
        RateLimitService.RateLimitResult valid = service.tryAcquire("test-valid-rem", maxRequests, Duration.ofMinutes(1));
        assertThat(valid.fallbackActive()).isFalse();
        assertThat(valid.remainingRequests()).isEqualTo(4L);
    }

    @Test
    @DisplayName("Strict Redis validation: inconsistent allowed and retryAfter combinations enter fallback")
    void redisResponseInconsistentAllowedRetryAfterEntersFallback() {
        RateLimitService service = new RateLimitService(redisProvider, true);

        // allowed == 1 but retryAfter > 0 (when allowed, retryAfter must be 0)
        fakeRedisTemplate.returnResult = List.of(1L, 2L, 5L, 1700000000000L);
        assertThat(service.tryAcquire("test-inconsistent-allowed-1", 5, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // allowed == 1 and retryAfter == 0 is valid
        fakeRedisTemplate.returnResult = List.of(1L, 2L, 0L, 1700000000000L);
        RateLimitService.RateLimitResult valid = service.tryAcquire("test-valid-allowed", 5, Duration.ofMinutes(1));
        assertThat(valid.fallbackActive()).isFalse();
        assertThat(valid.allowed()).isTrue();
        assertThat(valid.retryAfterSeconds()).isEqualTo(0L);
    }

    @Test
    @DisplayName("Strict Redis validation: inconsistent denied and remaining combinations enter fallback")
    void redisResponseInconsistentDeniedRemainingEntersFallback() {
        RateLimitService service = new RateLimitService(redisProvider, true);

        // allowed == 0 but remaining > 0 (when denied, remaining must be 0)
        fakeRedisTemplate.returnResult = List.of(0L, 2L, 10L, 1700000000000L);
        assertThat(service.tryAcquire("test-inconsistent-denied-1", 5, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // allowed == 0 and remaining == 0, but retryAfter == 0 (when denied, retryAfter must be >= 1)
        fakeRedisTemplate.returnResult = List.of(0L, 0L, 0L, 1700000000000L);
        assertThat(service.tryAcquire("test-inconsistent-denied-2", 5, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // allowed == 0, remaining == 0, and retryAfter >= 1 is valid
        fakeRedisTemplate.returnResult = List.of(0L, 0L, 15L, 1700000000000L);
        RateLimitService.RateLimitResult valid = service.tryAcquire("test-valid-denied", 5, Duration.ofMinutes(1));
        assertThat(valid.fallbackActive()).isFalse();
        assertThat(valid.allowed()).isFalse();
        assertThat(valid.retryAfterSeconds()).isEqualTo(15L);
    }

    @Test
    @DisplayName("Strict Redis validation: fractional BigDecimal values (including 1.0000000000000000001) enter fallback")
    void bigDecimalFractionalValuesRejectedAndEntersFallback() {
        RateLimitService service = new RateLimitService(redisProvider, true);

        // Tiny fractional BigDecimal that defeats doubleValue equality rounding
        BigDecimal tinyFraction = new BigDecimal("1.0000000000000000001");
        fakeRedisTemplate.returnResult = List.of(tinyFraction, 0L, 0L, 1700000000000L);
        assertThat(service.tryAcquire("test-bd-tiny", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // Standard fractional BigDecimal in remaining quota
        fakeRedisTemplate.returnResult = List.of(1L, new BigDecimal("2.5"), 0L, 1700000000000L);
        assertThat(service.tryAcquire("test-bd-frac-rem", 5, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // Fractional retry-after
        fakeRedisTemplate.returnResult = List.of(0L, 0L, new BigDecimal("1.0000000000000000001"), 1700000000000L);
        assertThat(service.tryAcquire("test-bd-frac-retry", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // Out-of-range BigDecimal exceeding signed long range
        fakeRedisTemplate.returnResult = List.of(1L, 0L, 0L, new BigDecimal("999999999999999999999999999999999"));
        assertThat(service.tryAcquire("test-bd-overflow", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();
    }

    @Test
    @DisplayName("Strict Redis validation: BigInteger out of signed long range enters fallback safely")
    void bigIntegerOutOfRangeValuesRejectedAndEntersFallback() {
        RateLimitService service = new RateLimitService(redisProvider, true);

        // BigInteger exceeding Long.MAX_VALUE
        BigInteger huge = BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.ONE);
        fakeRedisTemplate.returnResult = List.of(1L, 0L, 0L, huge);
        assertThat(service.tryAcquire("test-bi-huge", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // BigInteger below Long.MIN_VALUE
        BigInteger hugeNeg = BigInteger.valueOf(Long.MIN_VALUE).subtract(BigInteger.ONE);
        fakeRedisTemplate.returnResult = List.of(1L, 0L, 0L, hugeNeg);
        assertThat(service.tryAcquire("test-bi-neg", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();

        // Massive BigInteger
        BigInteger massive = new BigInteger("999999999999999999999999999999999");
        fakeRedisTemplate.returnResult = List.of(1L, 0L, 0L, massive);
        assertThat(service.tryAcquire("test-bi-massive", 1, Duration.ofMinutes(1)).fallbackActive()).isTrue();
    }

    @Test
    @DisplayName("Strict Redis validation: valid integral values (BigDecimal, BigInteger, Long, Integer) are accepted")
    void validIntegralValuesAcceptedWithoutFallback() {
        RateLimitService service = new RateLimitService(redisProvider, true);

        // Valid integral BigDecimal with trailing zero scale
        fakeRedisTemplate.returnResult = List.of(new BigDecimal("1.00"), new BigDecimal("0.0"), new BigDecimal("0"), 1700000000000L);
        RateLimitService.RateLimitResult resBd = service.tryAcquire("test-valid-bd", 1, Duration.ofMinutes(1));
        assertThat(resBd.fallbackActive()).isFalse();
        assertThat(resBd.allowed()).isTrue();
        assertThat(resBd.remainingRequests()).isEqualTo(0L);

        // Valid in-range BigInteger
        fakeRedisTemplate.returnResult = List.of(BigInteger.ONE, BigInteger.ZERO, BigInteger.ZERO, BigInteger.valueOf(1700000000000L));
        RateLimitService.RateLimitResult resBi = service.tryAcquire("test-valid-bi", 1, Duration.ofMinutes(1));
        assertThat(resBi.fallbackActive()).isFalse();
        assertThat(resBi.allowed()).isTrue();

        // Valid Integer primitive wrapper
        fakeRedisTemplate.returnResult = List.of(1, 0, 0, 1700000000000L);
        RateLimitService.RateLimitResult resInt = service.tryAcquire("test-valid-int", 1, Duration.ofMinutes(1));
        assertThat(resInt.fallbackActive()).isFalse();
        assertThat(resInt.allowed()).isTrue();
    }

    @Test
    @DisplayName("Direct unit tests: isInteger strictly validates exact integers without double precision loss")
    void isIntegerDirectUnitTests() {
        assertThat(RateLimitService.isInteger(1L)).isTrue();
        assertThat(RateLimitService.isInteger(1)).isTrue();
        assertThat(RateLimitService.isInteger((short) 1)).isTrue();
        assertThat(RateLimitService.isInteger((byte) 1)).isTrue();

        assertThat(RateLimitService.isInteger(new BigDecimal("1"))).isTrue();
        assertThat(RateLimitService.isInteger(new BigDecimal("1.00"))).isTrue();
        assertThat(RateLimitService.isInteger(new BigDecimal("1.5"))).isFalse();
        assertThat(RateLimitService.isInteger(new BigDecimal("1.0000000000000000001"))).isFalse();
        assertThat(RateLimitService.isInteger(new BigDecimal("999999999999999999999999999999999"))).isFalse();

        assertThat(RateLimitService.isInteger(BigInteger.valueOf(Long.MAX_VALUE))).isTrue();
        assertThat(RateLimitService.isInteger(BigInteger.valueOf(Long.MIN_VALUE))).isTrue();
        assertThat(RateLimitService.isInteger(BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.ONE))).isFalse();
        assertThat(RateLimitService.isInteger(BigInteger.valueOf(Long.MIN_VALUE).subtract(BigInteger.ONE))).isFalse();
        assertThat(RateLimitService.isInteger(new BigInteger("999999999999999999999999999999999"))).isFalse();

        assertThat(RateLimitService.isInteger(1.0)).isTrue();
        assertThat(RateLimitService.isInteger(1.5)).isFalse();
        assertThat(RateLimitService.isInteger(Double.NaN)).isFalse();
        assertThat(RateLimitService.isInteger(Double.POSITIVE_INFINITY)).isFalse();
        assertThat(RateLimitService.isInteger(Double.NEGATIVE_INFINITY)).isFalse();

        assertThat(RateLimitService.isInteger(null)).isFalse();
        assertThat(RateLimitService.isInteger("1")).isFalse();
        assertThat(RateLimitService.isInteger(new Object())).isFalse();
    }

    @Test
    @DisplayName("checkStatus against Redis returns allowed with remaining quota and does not consume slots")
    void checkStatusRedisAllowed() {
        RateLimitService service = new RateLimitService(redisProvider, true);
        fakeRedisTemplate.returnResult = List.of(1L, 4L, 0L, 1000L);
        RateLimitService.RateLimitResult res = service.checkStatus("status-test", 5, Duration.ofMinutes(1));
        assertThat(res.allowed()).isTrue();
        assertThat(res.remainingRequests()).isEqualTo(4L);
        assertThat(res.retryAfterSeconds()).isEqualTo(0L);
        assertThat(res.fallbackActive()).isFalse();
    }

    @Test
    @DisplayName("checkStatus against Redis returns denied when limit reached")
    void checkStatusRedisDenied() {
        RateLimitService service = new RateLimitService(redisProvider, true);
        fakeRedisTemplate.returnResult = List.of(0L, 0L, 15L, 1000L);
        RateLimitService.RateLimitResult res = service.checkStatus("status-test", 5, Duration.ofMinutes(1));
        assertThat(res.allowed()).isFalse();
        assertThat(res.remainingRequests()).isEqualTo(0L);
        assertThat(res.retryAfterSeconds()).isEqualTo(15L);
        assertThat(res.fallbackActive()).isFalse();
    }

    @Test
    @DisplayName("checkLimitWithoutIncrement throws RateLimitExceededException when denied and succeeds when allowed")
    void checkLimitWithoutIncrementBehavior() {
        RateLimitService service = new RateLimitService(redisProvider, true);
        fakeRedisTemplate.returnResult = List.of(0L, 0L, 25L, 1000L);
        assertThatThrownBy(() -> service.checkLimitWithoutIncrement("status-test", 5, Duration.ofMinutes(1)))
                .isInstanceOf(RateLimitExceededException.class)
                .satisfies(ex -> assertThat(((RateLimitExceededException) ex).getRetryAfterSeconds()).isEqualTo(25L));

        fakeRedisTemplate.returnResult = List.of(1L, 2L, 0L, 1000L);
        service.checkLimitWithoutIncrement("status-test", 5, Duration.ofMinutes(1));
    }

    @Test
    @DisplayName("checkStatus in degraded in-memory fallback handles unmapped buckets and preserves quota")
    void checkStatusInMemoryFallbackBehavior() {
        RateLimitService inMemService = new RateLimitService(providerOf(null), true);

        // 1. Unmapped bucket returns allowed with full quota without allocating an empty window
        RateLimitService.RateLimitResult res1 = inMemService.checkStatus("inmem-check", 5, Duration.ofMinutes(1));
        assertThat(res1.allowed()).isTrue();
        assertThat(res1.remainingRequests()).isEqualTo(5L);
        assertThat(inMemService.getFallbackWindowCount()).isEqualTo(0);

        // 2. Consume 2 slots
        inMemService.tryAcquire("inmem-check", 5, Duration.ofMinutes(1));
        inMemService.tryAcquire("inmem-check", 5, Duration.ofMinutes(1));
        assertThat(inMemService.getFallbackWindowCount()).isEqualTo(1);

        // 3. checkStatus observes 3 remaining and does not consume quota on repeated calls
        RateLimitService.RateLimitResult res2 = inMemService.checkStatus("inmem-check", 5, Duration.ofMinutes(1));
        assertThat(res2.allowed()).isTrue();
        assertThat(res2.remainingRequests()).isEqualTo(3L);

        RateLimitService.RateLimitResult res3 = inMemService.checkStatus("inmem-check", 5, Duration.ofMinutes(1));
        assertThat(res3.allowed()).isTrue();
        assertThat(res3.remainingRequests()).isEqualTo(3L);

        // 4. Exhaust the remaining 3 slots
        inMemService.tryAcquire("inmem-check", 5, Duration.ofMinutes(1));
        inMemService.tryAcquire("inmem-check", 5, Duration.ofMinutes(1));
        inMemService.tryAcquire("inmem-check", 5, Duration.ofMinutes(1));

        // 5. checkStatus now reports denied with retry-after >= 1
        RateLimitService.RateLimitResult res4 = inMemService.checkStatus("inmem-check", 5, Duration.ofMinutes(1));
        assertThat(res4.allowed()).isFalse();
        assertThat(res4.remainingRequests()).isEqualTo(0L);
        assertThat(res4.retryAfterSeconds()).isGreaterThanOrEqualTo(1L);
    }

    @Test
    @DisplayName("resetLimit deletes Redis key and clears in-memory window")
    void resetLimitBehavior() {
        RateLimitService service = new RateLimitService(redisProvider, true);

        // Redis deletion
        service.resetLimit("redis-reset", 5, Duration.ofMinutes(15));
        String expectedRedisKey = RateLimitService.buildRedisKey("redis-reset", 15 * 60 * 1000L, 5);
        assertThat(fakeRedisTemplate.deletedKeys).contains(expectedRedisKey);

        // In-memory clearing
        RateLimitService inMemService = new RateLimitService(providerOf(null), true);
        inMemService.tryAcquire("inmem-reset", 2, Duration.ofMinutes(1));
        inMemService.tryAcquire("inmem-reset", 2, Duration.ofMinutes(1));
        assertThat(inMemService.checkStatus("inmem-reset", 2, Duration.ofMinutes(1)).allowed()).isFalse();

        inMemService.resetLimit("inmem-reset", 2, Duration.ofMinutes(1));
        assertThat(inMemService.getFallbackWindowCount()).isEqualTo(0);
        assertThat(inMemService.checkStatus("inmem-reset", 2, Duration.ofMinutes(1)).allowed()).isTrue();
    }
}
