package com.islandride.core.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.DataType;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@SpringBootTest
@ActiveProfiles("local")
class RateLimitRedisIntegrationTest {

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    @Autowired
    private RateLimitService rateLimitService;

    private String testBucket;
    private final Set<String> createdRedisKeys = ConcurrentHashMap.newKeySet();

    private RateLimitService.RateLimitResult acquire(String bucket, int maxRequests, Duration window) {
        createdRedisKeys.add(RateLimitService.buildRedisKey(bucket, window.toMillis(), maxRequests));
        return rateLimitService.tryAcquire(bucket, maxRequests, window);
    }

    @BeforeEach
    void verifyRedisAvailability() {
        assumeTrue(redisTemplate != null, "StringRedisTemplate bean is not configured in current profile");
        try {
            RedisConnection connection = redisTemplate.getConnectionFactory().getConnection();
            String pong = connection.ping();
            connection.close();
            assumeTrue("PONG".equalsIgnoreCase(pong), "Redis server is not responding to PING");
        } catch (Exception ex) {
            assumeTrue(false, "Skipping Redis integration test: Redis server is unreachable (" + ex.getMessage() + ")");
        }
        testBucket = "integration-test-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @AfterEach
    void cleanupRedisKeys() {
        if (redisTemplate != null && !createdRedisKeys.isEmpty()) {
            try {
                redisTemplate.delete(createdRedisKeys);
                createdRedisKeys.clear();
            } catch (Exception ignored) {
            }
        }
    }

    @Test
    @DisplayName("Real Redis executes Lua script, creates ZSET, and assigns valid TTL")
    void realRedisExecutesLuaAndManagesZset() {
        int maxRequests = 5;
        Duration window = Duration.ofSeconds(30);

        RateLimitService.RateLimitResult result1 = acquire(testBucket, maxRequests, window);
        assertThat(result1.allowed()).isTrue();
        assertThat(result1.remainingRequests()).isEqualTo(4L);
        assertThat(result1.fallbackActive()).isFalse();

        // Verify key exists in real Redis as a ZSET
        String fullKey = RateLimitService.buildRedisKey(testBucket, window.toMillis(), maxRequests);
        DataType keyType = redisTemplate.type(fullKey);
        assertThat(keyType).isEqualTo(DataType.ZSET);

        Long zsetSize = redisTemplate.opsForZSet().size(fullKey);
        assertThat(zsetSize).isEqualTo(1L);

        // Verify TTL is actively managed in real Redis
        Long ttl = redisTemplate.getExpire(fullKey, TimeUnit.SECONDS);
        assertThat(ttl).isNotNull();
        assertThat(ttl).isGreaterThan(0L).isLessThanOrEqualTo(30L);
    }

    @Test
    @DisplayName("Real Redis uses authoritative Redis TIME with millisecond precision")
    void realRedisUsesAuthoritativeServerTime() {
        RateLimitService.RateLimitResult result = acquire(testBucket, 10, Duration.ofMinutes(1));

        assertThat(result.allowed()).isTrue();
        assertThat(result.serverTimeMs()).isGreaterThan(0L);

        // Server time should be reasonably close to system clock (within 10 seconds)
        long systemNow = System.currentTimeMillis();
        assertThat(Math.abs(systemNow - result.serverTimeMs())).isLessThan(10_000L);
    }

    @Test
    @DisplayName("Real Redis accurately enforces limit and calculates Retry-After")
    void realRedisEnforcesLimitAndRetryAfter() {
        int maxRequests = 3;
        Duration window = Duration.ofSeconds(10);

        // Consume 3 slots
        for (int i = 0; i < maxRequests; i++) {
            RateLimitService.RateLimitResult result = acquire(testBucket, maxRequests, window);
            assertThat(result.allowed()).isTrue();
        }

        // 4th request must be rejected by real Redis
        RateLimitService.RateLimitResult denied = acquire(testBucket, maxRequests, window);
        assertThat(denied.allowed()).isFalse();
        assertThat(denied.remainingRequests()).isEqualTo(0L);
        assertThat(denied.retryAfterSeconds()).isBetween(1L, 10L);
    }

    @Test
    @DisplayName("Real Redis sliding window purges expired entries and restores quota")
    void realRedisSlidingWindowPurgesExpiredEntries() throws InterruptedException {
        int maxRequests = 2;
        Duration window = Duration.ofMillis(800);

        assertThat(acquire(testBucket, maxRequests, window).allowed()).isTrue();
        assertThat(acquire(testBucket, maxRequests, window).allowed()).isTrue();
        assertThat(acquire(testBucket, maxRequests, window).allowed()).isFalse();

        // Wait for sliding window to expire in Redis
        Thread.sleep(1000);

        // Real Redis Lua script purges expired scores and allows new request
        RateLimitService.RateLimitResult restored = acquire(testBucket, maxRequests, window);
        assertThat(restored.allowed()).isTrue();
    }

    @Test
    @DisplayName("Real Redis atomic Lua script prevents race conditions under high concurrent load")
    void realRedisHandlesConcurrentRequestsAtomically() throws Exception {
        int maxRequests = 10;
        int totalThreads = 25;
        Duration window = Duration.ofSeconds(30);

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
                    RateLimitService.RateLimitResult res = acquire(testBucket, maxRequests, window);
                    if (res.allowed()) {
                        allowedCount.incrementAndGet();
                    } else {
                        deniedCount.incrementAndGet();
                    }
                } catch (Exception e) {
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

        // Real Redis atomic Lua script guarantees EXACTLY maxRequests allowed
        assertThat(allowedCount.get()).isEqualTo(maxRequests);
        assertThat(deniedCount.get()).isEqualTo(totalThreads - maxRequests);

        // Verify ZSET size in Redis equals exactly maxRequests
        String fullKey = RateLimitService.buildRedisKey(testBucket, window.toMillis(), maxRequests);
        Long zsetSize = redisTemplate.opsForZSet().size(fullKey);
        assertThat(zsetSize).isEqualTo((long) maxRequests);
    }

    @Test
    @DisplayName("Policy isolation in real Redis: different policies on same logical bucket do not destroy history")
    void realRedisEnforcesPolicyIsolationOnSameLogicalBucket() throws InterruptedException {
        Duration longWindow = Duration.ofSeconds(60);
        Duration shortWindow = Duration.ofMillis(800);

        // 1. Consume 1 slot on 60s policy (limit 2)
        RateLimitService.RateLimitResult long1 = acquire(testBucket, 2, longWindow);
        assertThat(long1.allowed()).isTrue();
        assertThat(long1.remainingRequests()).isEqualTo(1L);

        // 2. Consume 1 slot on short policy (limit 1)
        RateLimitService.RateLimitResult short1 = acquire(testBucket, 1, shortWindow);
        assertThat(short1.allowed()).isTrue();
        assertThat(short1.remainingRequests()).isEqualTo(0L);

        // 3. 2nd short request is rejected
        RateLimitService.RateLimitResult short2 = acquire(testBucket, 1, shortWindow);
        assertThat(short2.allowed()).isFalse();

        // 4. Consume 2nd slot on 60s policy: history was not destroyed by shortWindow evaluation
        RateLimitService.RateLimitResult long2 = acquire(testBucket, 2, longWindow);
        assertThat(long2.allowed()).isTrue();
        assertThat(long2.remainingRequests()).isEqualTo(0L);

        // 5. 3rd 60s request is rejected
        RateLimitService.RateLimitResult long3 = acquire(testBucket, 2, longWindow);
        assertThat(long3.allowed()).isFalse();

        // 6. Verify independent Redis ZSET keys and sizes
        String longRedisKey = RateLimitService.buildRedisKey(testBucket, longWindow.toMillis(), 2);
        String shortRedisKey = RateLimitService.buildRedisKey(testBucket, shortWindow.toMillis(), 1);

        assertThat(redisTemplate.opsForZSet().size(longRedisKey)).isEqualTo(2L);
        assertThat(redisTemplate.opsForZSet().size(shortRedisKey)).isEqualTo(1L);

        // 7. Wait for short window to elapse in Redis
        Thread.sleep(1000);

        // Short policy quota is restored
        RateLimitService.RateLimitResult short3 = acquire(testBucket, 1, shortWindow);
        assertThat(short3.allowed()).isTrue();

        // Long policy is STILL BLOCKED in Redis
        RateLimitService.RateLimitResult long4 = acquire(testBucket, 2, longWindow);
        assertThat(long4.allowed()).isFalse();
    }

    @Test
    @DisplayName("Real Redis checkStatus inspects sliding window without incrementing or creating key")
    void realRedisCheckStatusInspectsWithoutIncrementing() {
        int maxRequests = 3;
        Duration window = Duration.ofSeconds(10);
        String fullKey = RateLimitService.buildRedisKey(testBucket, window.toMillis(), maxRequests);
        createdRedisKeys.add(fullKey);

        // 1. Initial check: bucket is empty, key does NOT exist
        RateLimitService.RateLimitResult initial = rateLimitService.checkStatus(testBucket, maxRequests, window);
        assertThat(initial.allowed()).isTrue();
        assertThat(initial.remainingRequests()).isEqualTo(3L);
        assertThat(redisTemplate.hasKey(fullKey)).isFalse();

        // 2. Consume 1 slot
        RateLimitService.RateLimitResult acq1 = acquire(testBucket, maxRequests, window);
        assertThat(acq1.allowed()).isTrue();
        assertThat(acq1.remainingRequests()).isEqualTo(2L);
        assertThat(redisTemplate.opsForZSet().size(fullKey)).isEqualTo(1L);

        // 3. checkStatus reflects 2 remaining without adding any entry
        RateLimitService.RateLimitResult check1 = rateLimitService.checkStatus(testBucket, maxRequests, window);
        assertThat(check1.allowed()).isTrue();
        assertThat(check1.remainingRequests()).isEqualTo(2L);
        assertThat(redisTemplate.opsForZSet().size(fullKey)).isEqualTo(1L);

        // 4. Consume remaining 2 slots
        acquire(testBucket, maxRequests, window);
        acquire(testBucket, maxRequests, window);
        assertThat(redisTemplate.opsForZSet().size(fullKey)).isEqualTo(3L);

        // 5. checkStatus reflects denied with valid Retry-After
        RateLimitService.RateLimitResult checkDenied = rateLimitService.checkStatus(testBucket, maxRequests, window);
        assertThat(checkDenied.allowed()).isFalse();
        assertThat(checkDenied.remainingRequests()).isEqualTo(0L);
        assertThat(checkDenied.retryAfterSeconds()).isBetween(1L, 10L);
        assertThat(redisTemplate.opsForZSet().size(fullKey)).isEqualTo(3L);
    }

    @Test
    @DisplayName("Real Redis resetLimit deletes Redis ZSET key cleanly")
    void realRedisResetLimitDeletesKey() {
        int maxRequests = 2;
        Duration window = Duration.ofSeconds(15);
        String fullKey = RateLimitService.buildRedisKey(testBucket, window.toMillis(), maxRequests);
        createdRedisKeys.add(fullKey);

        // Consume 2 slots
        acquire(testBucket, maxRequests, window);
        acquire(testBucket, maxRequests, window);
        assertThat(redisTemplate.hasKey(fullKey)).isTrue();
        assertThat(rateLimitService.checkStatus(testBucket, maxRequests, window).allowed()).isFalse();

        // Reset limit
        rateLimitService.resetLimit(testBucket, maxRequests, window);
        assertThat(redisTemplate.hasKey(fullKey)).isFalse();

        // Status is now allowed with full quota
        RateLimitService.RateLimitResult resetCheck = rateLimitService.checkStatus(testBucket, maxRequests, window);
        assertThat(resetCheck.allowed()).isTrue();
        assertThat(resetCheck.remainingRequests()).isEqualTo(2L);
    }
}

