package com.islandride.core.security;

import com.islandride.core.exception.RateLimitExceededException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

/**
 * High-performance sliding-window rate limiter backed by Redis ZSET and atomic Lua scripting,
 * with conservative local in-memory sliding-window fallback when Redis is unavailable.
 *
 * <p><strong>Cluster Clock Synchronization:</strong>
 * The Lua script queries Redis's internal server clock via {@code redis.call('TIME')}, ensuring
 * that all backend instances evaluate rates against a single authoritative time source,
 * completely eliminating application host clock-skew vulnerabilities.
 *
 * <p><strong>In-Memory Monotonic Time Source:</strong>
 * When operating in degraded in-memory fallback mode, elapsed durations, sliding window cutoffs,
 * and retry-after calculations are computed strictly using a monotonic nanosecond time source
 * ({@link System#nanoTime()}), making in-memory evaluation immune to NTP adjustments and wall-clock shifts.
 *
 * <p><strong>Redis Key Safety & Privacy:</strong>
 * Effective bucket keys incorporate canonical length-prefixed encoding and SHA-256 hashing
 * of the logical bucket identifier and policy parameters. This prevents delimiter collision attacks
 * and ensures sensitive personal data (emails, usernames, account IDs) is never exposed in Redis keys.
 *
 * <p><strong>Fallback Safety & Limitation Warning:</strong>
 * In the event of a Redis outage or network partition, the service falls back to a node-local
 * in-memory rate limiter. <em>Local in-memory fallback provides instance-level protection only;
 * it is NOT distributed across multiple backend nodes.</em> Redis failures are actively logged
 * as high-severity security alerts.
 */
@Service
public class RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitService.class);

    public static final int MAX_FALLBACK_ENTRIES = 10_000;
    public static final int MAX_OVERFLOW_BURST_CAP = 100;
    public static final int MAX_OVERFLOW_CAPACITY = 10_000;
    private static final long MIN_WINDOW_MS = 1L;
    private static final long MAX_WINDOW_MS = 31_536_000_000L; // 365 days in milliseconds

    private static final String SLIDING_WINDOW_LUA = """
        local key = KEYS[1]
        local window = tonumber(ARGV[1])
        local limit = tonumber(ARGV[2])
        local memberSuffix = ARGV[3]

        -- 1. Obtain authoritative server time from Redis (milliseconds)
        local rtime = redis.call('TIME')
        local now = (tonumber(rtime[1]) * 1000) + math.floor(tonumber(rtime[2]) / 1000)
        local member = tostring(now) .. ':' .. memberSuffix
        local clearBefore = now - window

        -- 2. Remove expired entries strictly older than the sliding window
        redis.call('ZREMRANGEBYSCORE', key, '-inf', clearBefore)

        -- 3. Count active requests within current sliding window
        local currentCount = redis.call('ZCARD', key)

        if currentCount < limit then
            -- 4. Allowed: insert unique member with Redis timestamp score and refresh TTL
            redis.call('ZADD', key, now, member)
            redis.call('PEXPIRE', key, window)
            local remaining = limit - currentCount - 1
            return {1, remaining, 0, now}
        else
            -- 5. Exceeded: calculate exact Retry-After based on the oldest element in window
            local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
            local retryAfterMs = window
            if oldest and #oldest >= 2 then
                local oldestScore = tonumber(oldest[2])
                if oldestScore then
                    retryAfterMs = (oldestScore + window) - now
                end
            end
            if retryAfterMs < 0 then
                retryAfterMs = 0
            end
            local retryAfterSec = math.ceil(retryAfterMs / 1000)
            if retryAfterSec < 1 then
                retryAfterSec = 1
            end
            local currentTtl = redis.call('PTTL', key)
            if currentTtl < 0 then
                redis.call('PEXPIRE', key, window)
            end
            return {0, 0, retryAfterSec, now}
        end
        """;

    private static final String CHECK_STATUS_LUA = """
        local key = KEYS[1]
        local window = tonumber(ARGV[1])
        local limit = tonumber(ARGV[2])

        -- 1. Obtain authoritative server time from Redis (milliseconds)
        local rtime = redis.call('TIME')
        local now = (tonumber(rtime[1]) * 1000) + math.floor(tonumber(rtime[2]) / 1000)
        local clearBefore = now - window

        -- 2. Remove expired entries strictly older than the sliding window
        redis.call('ZREMRANGEBYSCORE', key, '-inf', clearBefore)

        -- 3. Count active requests within current sliding window
        local currentCount = redis.call('ZCARD', key)

        if currentCount < limit then
            -- 4. Allowed: remaining quota without consuming a slot
            local remaining = limit - currentCount
            return {1, remaining, 0, now}
        else
            -- 5. Exceeded: calculate exact Retry-After based on the oldest element in window
            local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
            local retryAfterMs = window
            if oldest and #oldest >= 2 then
                local oldestScore = tonumber(oldest[2])
                if oldestScore then
                    retryAfterMs = (oldestScore + window) - now
                end
            end
            if retryAfterMs < 0 then
                retryAfterMs = 0
            end
            local retryAfterSec = math.ceil(retryAfterMs / 1000)
            if retryAfterSec < 1 then
                retryAfterSec = 1
            end
            local currentTtl = redis.call('PTTL', key)
            if currentTtl < 0 then
                redis.call('PEXPIRE', key, window)
            end
            return {0, 0, retryAfterSec, now}
        end
        """;

    private final StringRedisTemplate redisTemplate;
    private final boolean enabled;
    private final LongSupplier nanoClock;
    private final RedisScript<List> slidingWindowScript;
    private final RedisScript<List> checkStatusScript;
    private final ConcurrentHashMap<String, InMemorySlidingWindow> fallbackWindows = new ConcurrentHashMap<>();
    private final SharedOverflowSlidingWindow sharedOverflowWindow = new SharedOverflowSlidingWindow();
    private final Object allocationLock = new Object();
    private volatile int maxFallbackEntries = MAX_FALLBACK_ENTRIES;
    private final AtomicLong lastCapacityExhaustionLogNanos = new AtomicLong(0);
    private final AtomicLong lastPeriodicPruneNanos = new AtomicLong(0);

    public record RateLimitResult(
            boolean allowed,
            long remainingRequests,
            long retryAfterSeconds,
            boolean fallbackActive,
            long serverTimeMs
    ) {
        public static RateLimitResult allowed(long remaining, boolean fallbackActive, long serverTimeMs) {
            return new RateLimitResult(true, remaining, 0, fallbackActive, serverTimeMs);
        }

        public static RateLimitResult denied(long retryAfterSeconds, boolean fallbackActive, long serverTimeMs) {
            return new RateLimitResult(false, 0, Math.max(1, retryAfterSeconds), fallbackActive, serverTimeMs);
        }
    }

    @Autowired
    public RateLimitService(ObjectProvider<StringRedisTemplate> redisTemplateProvider,
                            @Value("${islandride.ratelimit.enabled:true}") boolean enabled) {
        this(redisTemplateProvider, enabled, System::nanoTime);
    }

    RateLimitService(ObjectProvider<StringRedisTemplate> redisTemplateProvider,
                     boolean enabled,
                     LongSupplier nanoClock) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
        this.enabled = enabled;
        this.nanoClock = nanoClock != null ? nanoClock : System::nanoTime;

        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setScriptText(SLIDING_WINDOW_LUA);
        script.setResultType(List.class);
        this.slidingWindowScript = script;

        DefaultRedisScript<List> checkScript = new DefaultRedisScript<>();
        checkScript.setScriptText(CHECK_STATUS_LUA);
        checkScript.setResultType(List.class);
        this.checkStatusScript = checkScript;
    }

    /**
     * Constructs an unambiguous, privacy-preserving effective bucket key.
     * Explicitly separates null, empty/blank, and legitimate literal bucket keys (such as "default")
     * into distinct canonical encodings, combined with length-prefixed parameters and SHA-256 hashing.
     */
    public static String buildEffectiveKey(String bucketKey, long windowMs, int maxRequests) {
        String canonical;
        if (bucketKey == null) {
            canonical = "N:" + windowMs + ":" + maxRequests;
        } else {
            canonical = "K:" + bucketKey.length() + ":" + bucketKey + ":" + windowMs + ":" + maxRequests;
        }
        return sha256Hex(canonical);
    }

    /**
     * Constructs the full Redis key for the given bucket and policy identity.
     */
    public static String buildRedisKey(String bucketKey, long windowMs, int maxRequests) {
        return "ratelimit:" + buildEffectiveKey(bucketKey, windowMs, maxRequests);
    }

    public static String sha256Hex(String input) {
        if (input == null) {
            input = "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 message digest algorithm unavailable", e);
        }
    }

    /**
     * Attempts to acquire a rate limit slot for the given bucket key.
     *
     * @param bucketKey   the logical bucket key
     * @param maxRequests maximum permitted requests in the window
     * @param window      sliding window duration
     * @return the evaluation result containing allowance, remaining quota, retry-after, and authoritative server time
     */
    public RateLimitResult tryAcquire(String bucketKey, int maxRequests, Duration window) {
        if (!enabled) {
            return RateLimitResult.allowed(maxRequests, false, System.currentTimeMillis());
        }

        // Strict input validation: reject non-positive request limits or non-positive/null durations
        if (maxRequests <= 0 || window == null || window.isNegative() || window.isZero()) {
            return RateLimitResult.denied(60L, false, System.currentTimeMillis());
        }

        // Safely extract windowMs preventing arithmetic overflow or sub-millisecond collapse to 0
        long windowMs;
        try {
            long millis = window.toMillis();
            if (millis < MIN_WINDOW_MS) {
                windowMs = MIN_WINDOW_MS; // Clamp positive sub-millisecond durations to 1 ms
            } else if (millis > MAX_WINDOW_MS) {
                windowMs = MAX_WINDOW_MS; // Clamp excessively large durations to 365 days
            } else {
                windowMs = millis;
            }
        } catch (ArithmeticException overflow) {
            windowMs = MAX_WINDOW_MS;
        }

        String effectiveKey = buildEffectiveKey(bucketKey, windowMs, maxRequests);

        if (redisTemplate != null) {
            try {
                String fullKey = buildRedisKey(bucketKey, windowMs, maxRequests);
                String memberSuffix = UUID.randomUUID().toString();

                @SuppressWarnings("unchecked")
                List<?> rawResult = redisTemplate.execute(
                        slidingWindowScript,
                        Collections.singletonList(fullKey),
                        String.valueOf(windowMs),
                        String.valueOf(maxRequests),
                        memberSuffix
                );

                if (rawResult == null || rawResult.size() != 4) {
                    logRedisMalformedResponse(bucketKey, rawResult == null ? "null_result" : "invalid_element_count");
                    return evaluateInMemoryFallback(effectiveKey, maxRequests, windowMs);
                }

                Object allowedObj = rawResult.get(0);
                Object remainingObj = rawResult.get(1);
                Object retryAfterObj = rawResult.get(2);
                Object redisTimeObj = rawResult.get(3);

                if (!isInteger(allowedObj) || !isInteger(remainingObj)
                        || !isInteger(retryAfterObj) || !isInteger(redisTimeObj)) {
                    logRedisMalformedResponse(bucketKey, "non_numeric_elements");
                    return evaluateInMemoryFallback(effectiveKey, maxRequests, windowMs);
                }

                long allowed = ((Number) allowedObj).longValue();
                long remaining = ((Number) remainingObj).longValue();
                long retryAfter = ((Number) retryAfterObj).longValue();
                long redisTime = ((Number) redisTimeObj).longValue();

                // Strict contract validation:
                // 1. allowed must be exactly 0 or 1
                // 2. remaining must be between 0 and maxRequests - 1
                // 3. retryAfter must be non-negative (>= 0)
                // 4. redisTime must be positive (> 0)
                // 5. If allowed == 1, retryAfter must be exactly 0
                // 6. If allowed == 0, remaining must be exactly 0 and retryAfter must be >= 1
                boolean validRanges = (allowed == 0L || allowed == 1L)
                        && (remaining >= 0L && remaining <= (maxRequests - 1))
                        && retryAfter >= 0L
                        && redisTime > 0L;

                boolean validContract = (allowed == 1L && retryAfter == 0L)
                        || (allowed == 0L && remaining == 0L && retryAfter >= 1L);

                if (!validRanges || !validContract) {
                    logRedisMalformedResponse(bucketKey, "out_of_range_values");
                    return evaluateInMemoryFallback(effectiveKey, maxRequests, windowMs);
                }

                if (allowed == 1L) {
                    return RateLimitResult.allowed(remaining, false, redisTime);
                } else {
                    return RateLimitResult.denied(Math.max(1L, retryAfter), false, redisTime);
                }
            } catch (Exception ex) {
                logRedisFallback(bucketKey, ex);
                return evaluateInMemoryFallback(effectiveKey, maxRequests, windowMs);
            }
        }

        return evaluateInMemoryFallback(effectiveKey, maxRequests, windowMs);
    }

    /**
     * Checks the rate limit and throws RateLimitExceededException if exceeded.
     * Preserves backward compatibility with existing callers.
     */
    public void checkLimit(String bucketKey, int maxRequests, Duration window) {
        RateLimitResult result = tryAcquire(bucketKey, maxRequests, window);
        if (!result.allowed()) {
            throw new RateLimitExceededException(
                    "Rate limit exceeded. Please try again shortly.",
                    result.retryAfterSeconds()
            );
        }
    }

    /**
     * Inspects the sliding window status for the given bucket key and policy without consuming a request slot.
     *
     * @param bucketKey   the logical bucket key
     * @param maxRequests maximum permitted requests in the window
     * @param window      sliding window duration
     * @return the evaluation result containing allowance, remaining quota, retry-after, and authoritative server time
     */
    public RateLimitResult checkStatus(String bucketKey, int maxRequests, Duration window) {
        if (!enabled) {
            return RateLimitResult.allowed(maxRequests, false, System.currentTimeMillis());
        }

        // Strict input validation: reject non-positive request limits or non-positive/null durations
        if (maxRequests <= 0 || window == null || window.isNegative() || window.isZero()) {
            return RateLimitResult.denied(60L, false, System.currentTimeMillis());
        }

        // Safely extract windowMs preventing arithmetic overflow or sub-millisecond collapse to 0
        long windowMs;
        try {
            long millis = window.toMillis();
            if (millis < MIN_WINDOW_MS) {
                windowMs = MIN_WINDOW_MS;
            } else if (millis > MAX_WINDOW_MS) {
                windowMs = MAX_WINDOW_MS;
            } else {
                windowMs = millis;
            }
        } catch (ArithmeticException overflow) {
            windowMs = MAX_WINDOW_MS;
        }

        String effectiveKey = buildEffectiveKey(bucketKey, windowMs, maxRequests);

        if (redisTemplate != null) {
            try {
                String fullKey = buildRedisKey(bucketKey, windowMs, maxRequests);

                @SuppressWarnings("unchecked")
                List<?> rawResult = redisTemplate.execute(
                        checkStatusScript,
                        Collections.singletonList(fullKey),
                        String.valueOf(windowMs),
                        String.valueOf(maxRequests)
                );

                if (rawResult == null || rawResult.size() != 4) {
                    logRedisMalformedResponse(bucketKey, rawResult == null ? "null_result" : "invalid_element_count");
                    return checkStatusInMemoryFallback(effectiveKey, maxRequests, windowMs);
                }

                Object allowedObj = rawResult.get(0);
                Object remainingObj = rawResult.get(1);
                Object retryAfterObj = rawResult.get(2);
                Object redisTimeObj = rawResult.get(3);

                if (!isInteger(allowedObj) || !isInteger(remainingObj)
                        || !isInteger(retryAfterObj) || !isInteger(redisTimeObj)) {
                    logRedisMalformedResponse(bucketKey, "non_numeric_elements");
                    return checkStatusInMemoryFallback(effectiveKey, maxRequests, windowMs);
                }

                long allowed = ((Number) allowedObj).longValue();
                long remaining = ((Number) remainingObj).longValue();
                long retryAfter = ((Number) retryAfterObj).longValue();
                long redisTime = ((Number) redisTimeObj).longValue();

                // Strict contract validation for read-only check:
                // 1. allowed must be exactly 0 or 1
                // 2. remaining must be between 0 and maxRequests
                // 3. retryAfter must be non-negative (>= 0)
                // 4. redisTime must be positive (> 0)
                // 5. If allowed == 1, retryAfter must be exactly 0
                // 6. If allowed == 0, remaining must be exactly 0 and retryAfter must be >= 1
                boolean validRanges = (allowed == 0L || allowed == 1L)
                        && (remaining >= 0L && remaining <= maxRequests)
                        && retryAfter >= 0L
                        && redisTime > 0L;

                boolean validContract = (allowed == 1L && retryAfter == 0L)
                        || (allowed == 0L && remaining == 0L && retryAfter >= 1L);

                if (!validRanges || !validContract) {
                    logRedisMalformedResponse(bucketKey, "out_of_range_values");
                    return checkStatusInMemoryFallback(effectiveKey, maxRequests, windowMs);
                }

                if (allowed == 1L) {
                    return RateLimitResult.allowed(remaining, false, redisTime);
                } else {
                    return RateLimitResult.denied(Math.max(1L, retryAfter), false, redisTime);
                }
            } catch (Exception ex) {
                logRedisFallback(bucketKey, ex);
                return checkStatusInMemoryFallback(effectiveKey, maxRequests, windowMs);
            }
        }

        return checkStatusInMemoryFallback(effectiveKey, maxRequests, windowMs);
    }

    /**
     * Checks the rate limit without incrementing and throws RateLimitExceededException if exceeded.
     */
    public void checkLimitWithoutIncrement(String bucketKey, int maxRequests, Duration window) {
        RateLimitResult result = checkStatus(bucketKey, maxRequests, window);
        if (!result.allowed()) {
            throw new RateLimitExceededException(
                    "Rate limit exceeded. Please try again shortly.",
                    result.retryAfterSeconds()
            );
        }
    }

    /**
     * Resets and clears the rate limit history for the given bucket and policy identity.
     * Clears both Redis and local in-memory fallback state.
     */
    public void resetLimit(String bucketKey, int maxRequests, Duration window) {
        if (bucketKey == null || maxRequests <= 0 || window == null || window.isNegative() || window.isZero()) {
            return;
        }

        long windowMs;
        try {
            long millis = window.toMillis();
            if (millis < MIN_WINDOW_MS) {
                windowMs = MIN_WINDOW_MS;
            } else if (millis > MAX_WINDOW_MS) {
                windowMs = MAX_WINDOW_MS;
            } else {
                windowMs = millis;
            }
        } catch (ArithmeticException overflow) {
            windowMs = MAX_WINDOW_MS;
        }

        String effectiveKey = buildEffectiveKey(bucketKey, windowMs, maxRequests);

        if (redisTemplate != null) {
            try {
                String fullKey = buildRedisKey(bucketKey, windowMs, maxRequests);
                redisTemplate.delete(fullKey);
            } catch (Exception ex) {
                logRedisFallback(bucketKey, ex);
            }
        }

        InMemorySlidingWindow windowObj = fallbackWindows.remove(effectiveKey);
        if (windowObj != null) {
            synchronized (windowObj) {
                windowObj.clear();
                windowObj.markPruned();
            }
        }
    }

    private RateLimitResult checkStatusInMemoryFallback(String effectiveKey, int maxRequests, long windowMs) {
        long nowNanos = nanoClock.getAsLong();
        long windowNanos = windowMs * 1_000_000L;
        periodicPruneIfNecessary(nowNanos);

        InMemorySlidingWindow existing = fallbackWindows.get(effectiveKey);
        if (existing != null) {
            RateLimitResult result = existing.checkStatus(nowNanos, windowNanos, maxRequests);
            if (result != null) {
                return result;
            }
        }

        if (fallbackWindows.size() >= maxFallbackEntries) {
            return sharedOverflowWindow.checkStatus(nowNanos, windowNanos, maxRequests);
        }

        return RateLimitResult.allowed(maxRequests, true, System.currentTimeMillis());
    }

    private RateLimitResult evaluateInMemoryFallback(String effectiveKey, int maxRequests, long windowMs) {
        long nowNanos = nanoClock.getAsLong();
        long windowNanos = windowMs * 1_000_000L;
        periodicPruneIfNecessary(nowNanos);

        // 1. Fast path: If key is already actively tracked in dedicated bucket, evaluate directly without allocationLock
        InMemorySlidingWindow existing = fallbackWindows.get(effectiveKey);
        if (existing != null) {
            RateLimitResult result = existing.evaluate(nowNanos, windowNanos, maxRequests);
            if (result != null) {
                return result;
            }
            // If result was null, the bucket was pruned right before evaluation; fall through to synchronized allocation
        }

        // 2. Slow path: capacity-safe allocation and overflow handling under allocationLock
        synchronized (allocationLock) {
            // Re-check after acquiring allocationLock
            existing = fallbackWindows.get(effectiveKey);
            if (existing != null) {
                RateLimitResult result = existing.evaluate(nowNanos, windowNanos, maxRequests);
                if (result != null) {
                    return result;
                }
            }

            // Purge expired buckets first if approaching or at capacity
            if (fallbackWindows.size() >= maxFallbackEntries) {
                pruneExpiredBuckets(nowNanos);
            }

            // If capacity remains exhausted after purging expired buckets, apply shared conservative overflow bucket
            if (fallbackWindows.size() >= maxFallbackEntries) {
                logCapacityExhaustion(nowNanos);
                return sharedOverflowWindow.evaluate(nowNanos, windowNanos, maxRequests);
            }

            // Strictly within capacity: allocate new window for this key
            InMemorySlidingWindow newWindow = new InMemorySlidingWindow();
            fallbackWindows.put(effectiveKey, newWindow);
            return newWindow.evaluate(nowNanos, windowNanos, maxRequests);
        }
    }

    private void periodicPruneIfNecessary(long nowNanos) {
        if (fallbackWindows.size() >= 500) {
            long last = lastPeriodicPruneNanos.get();
            if (nowNanos - last > 30_000_000_000L) {
                if (lastPeriodicPruneNanos.compareAndSet(last, nowNanos)) {
                    pruneExpiredBuckets(nowNanos);
                }
            }
        }
    }

    void pruneExpiredBuckets(long nowNanos) {
        for (Map.Entry<String, InMemorySlidingWindow> entry : fallbackWindows.entrySet()) {
            InMemorySlidingWindow window = entry.getValue();
            synchronized (window) {
                if (window.isExpired(nowNanos)) {
                    window.markPruned();
                    fallbackWindows.remove(entry.getKey(), window);
                }
            }
        }
    }

    void pruneFallbackEntriesIfNecessary(long nowNanos) {
        pruneExpiredBuckets(nowNanos);
    }

    void pruneFallbackEntriesIfNecessary() {
        pruneExpiredBuckets(nanoClock.getAsLong());
    }

    private void logCapacityExhaustion(long nowNanos) {
        long last = lastCapacityExhaustionLogNanos.get();
        if (nowNanos - last > 5_000_000_000L) {
            if (lastCapacityExhaustionLogNanos.compareAndSet(last, nowNanos)) {
                log.warn("SECURITY ALERT: In-memory rate limiter capacity exhausted (activeBuckets={}). " +
                        "Applying conservative shared overflow bucket.", fallbackWindows.size());
            }
        }
    }

    int getFallbackWindowCount() {
        return fallbackWindows.size();
    }

    void clearFallbackWindows() {
        synchronized (allocationLock) {
            fallbackWindows.clear();
            sharedOverflowWindow.clear();
        }
    }

    void setMaxFallbackEntriesForTesting(int max) {
        synchronized (allocationLock) {
            this.maxFallbackEntries = max;
        }
    }

    void resetMaxFallbackEntries() {
        synchronized (allocationLock) {
            this.maxFallbackEntries = MAX_FALLBACK_ENTRIES;
        }
    }

    int getSharedOverflowRequestCount(long nowNanos) {
        return sharedOverflowWindow.getActiveRequestCount(nowNanos, 60_000_000_000L);
    }

    int getSharedOverflowRequestCount(long nowNanos, Duration window) {
        return sharedOverflowWindow.getActiveRequestCount(nowNanos, window.toNanos());
    }

    private void logRedisFallback(String bucketKey, Exception ex) {
        String safeHash = hashKeyForLogging(bucketKey);
        String errorType = ex != null ? ex.getClass().getSimpleName() : "UnknownException";
        log.error("SECURITY ALERT: Redis rate limiter unavailable [keyHash={}, errorType={}]. Operating in degraded LOCAL IN-MEMORY fallback mode.",
                safeHash, errorType);
    }

    private void logRedisMalformedResponse(String bucketKey, String safeCategory) {
        String safeHash = hashKeyForLogging(bucketKey);
        log.error("SECURITY ALERT: Redis rate limiter returned unexpected response [keyHash={}, category={}]. Operating in degraded LOCAL IN-MEMORY fallback mode.",
                safeHash, safeCategory);
    }

    private static String hashKeyForLogging(String key) {
        if (key == null) return "null";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                sb.append(String.format("%02x", hash[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            return "hash_err";
        }
    }

    static boolean isInteger(Object obj) {
        if (obj == null) {
            return false;
        }
        if (obj instanceof Long || obj instanceof Integer || obj instanceof Short || obj instanceof Byte) {
            return true;
        }
        if (obj instanceof BigInteger bi) {
            try {
                bi.longValueExact();
                return true;
            } catch (ArithmeticException e) {
                return false;
            }
        }
        if (obj instanceof BigDecimal bd) {
            try {
                bd.longValueExact();
                return true;
            } catch (ArithmeticException e) {
                return false;
            }
        }
        if (obj instanceof Double d) {
            if (d.isNaN() || d.isInfinite()) {
                return false;
            }
            if (d % 1 != 0) {
                return false;
            }
            if (Math.abs(d) > 9_007_199_254_740_991.0) {
                return false;
            }
            return d == Math.floor(d);
        }
        if (obj instanceof Float f) {
            if (f.isNaN() || f.isInfinite()) {
                return false;
            }
            if (f % 1 != 0) {
                return false;
            }
            if (Math.abs(f) > 16_777_215.0) {
                return false;
            }
            return f == Math.floor(f);
        }
        return false;
    }

    static final class InMemorySlidingWindow {
        private final ConcurrentLinkedDeque<Long> timestamps = new ConcurrentLinkedDeque<>();
        private volatile long lastAccessedNanos = System.nanoTime();
        private volatile long lastWindowNanos = 60_000_000_000L;
        private boolean pruned = false;

        synchronized RateLimitResult evaluate(long nowNanos, long windowNanos, int maxRequests) {
            if (this.pruned) {
                return null;
            }
            this.lastAccessedNanos = nowNanos;
            this.lastWindowNanos = windowNanos;
            long cutoff = nowNanos - windowNanos;

            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }

            long wallClockMs = System.currentTimeMillis();

            if (timestamps.size() < maxRequests) {
                timestamps.addLast(nowNanos);
                long remaining = maxRequests - timestamps.size();
                return RateLimitResult.allowed(remaining, true, wallClockMs);
            } else {
                Long oldest = timestamps.peekFirst();
                long retryAfterNanos = windowNanos;
                if (oldest != null) {
                    retryAfterNanos = (oldest + windowNanos) - nowNanos;
                }
                long retryAfterMs = (long) Math.ceil(Math.max(0, retryAfterNanos) / 1_000_000.0);
                long retryAfterSec = Math.max(1, (long) Math.ceil(retryAfterMs / 1000.0));
                return RateLimitResult.denied(retryAfterSec, true, wallClockMs);
            }
        }

        synchronized RateLimitResult checkStatus(long nowNanos, long windowNanos, int maxRequests) {
            if (this.pruned) {
                return null;
            }
            this.lastAccessedNanos = nowNanos;
            this.lastWindowNanos = windowNanos;
            long cutoff = nowNanos - windowNanos;

            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }

            long wallClockMs = System.currentTimeMillis();

            if (timestamps.size() < maxRequests) {
                long remaining = maxRequests - timestamps.size();
                return RateLimitResult.allowed(remaining, true, wallClockMs);
            } else {
                Long oldest = timestamps.peekFirst();
                long retryAfterNanos = windowNanos;
                if (oldest != null) {
                    retryAfterNanos = (oldest + windowNanos) - nowNanos;
                }
                long retryAfterMs = (long) Math.ceil(Math.max(0, retryAfterNanos) / 1_000_000.0);
                long retryAfterSec = Math.max(1, (long) Math.ceil(retryAfterMs / 1000.0));
                return RateLimitResult.denied(retryAfterSec, true, wallClockMs);
            }
        }

        synchronized boolean isExpired(long nowNanos) {
            long cutoff = nowNanos - lastWindowNanos;
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            return timestamps.isEmpty() && (nowNanos - lastAccessedNanos >= lastWindowNanos);
        }

        synchronized boolean isActive(long nowNanos) {
            return !isExpired(nowNanos);
        }

        synchronized void markPruned() {
            this.pruned = true;
        }

        synchronized boolean isPruned() {
            return this.pruned;
        }

        synchronized void clear() {
            timestamps.clear();
            lastAccessedNanos = 0L;
            pruned = false;
        }

        synchronized int getActiveRequestCount(long nowNanos) {
            long cutoff = nowNanos - lastWindowNanos;
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            return timestamps.size();
        }
    }

    /**
     * Shared fallback overflow bucket used when fallbackWindows capacity (10,000 entries) is fully exhausted.
     *
     * <p><strong>Aggregate Overflow Behavior & No Independent Policy Histories:</strong>
     * The shared overflow window uses a single aggregate timestamp deque across all overflow traffic.
     * It provides conservative aggregate protection, NOT independent policy histories or per-client/per-policy isolation.
     * All unmapped keys and policies evaluate against this single shared sliding window. Consequently, traffic from
     * any client or policy counts against the aggregate capacity and quota of all overflow traffic, causing cross-client
     * and cross-policy over-blocking. This fail-secure trade-off prioritizes backend stability and resilience against
     * memory-exhaustion DoS over individual policy isolation during emergency overflow mode.
     *
     * <p><strong>Mixed-Window Expiry:</strong>
     * Timestamps are pruned using the maximum observed window duration across recent requests, ensuring that
     * short-window evaluations never prematurely evict timestamp history required by concurrent longer-window evaluations.
     *
     * <p><strong>Hard Capacity & Burst Limits:</strong>
     * Requests evaluated in overflow mode are capped at {@value #MAX_OVERFLOW_BURST_CAP} maximum requests per
     * window to prevent attackers from using endpoints with large limits to flood the shared window.
     * The queue is strictly capped at {@value #MAX_OVERFLOW_CAPACITY} entries to guarantee bounded memory consumption.
     */
    static final class SharedOverflowSlidingWindow {
        private final ConcurrentLinkedDeque<Long> timestamps = new ConcurrentLinkedDeque<>();
        private volatile long maxObservedWindowNanos = 60_000_000_000L;

        synchronized RateLimitResult evaluate(long nowNanos, long windowNanos, int maxRequests) {
            int effectiveLimit = Math.min(maxRequests, MAX_OVERFLOW_BURST_CAP);

            this.maxObservedWindowNanos = Math.max(this.maxObservedWindowNanos, windowNanos);
            long maxCutoff = nowNanos - this.maxObservedWindowNanos;

            // Purge only timestamps that are older than all actively observed windows
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= maxCutoff) {
                timestamps.pollFirst();
            }

            if (timestamps.isEmpty()) {
                this.maxObservedWindowNanos = windowNanos;
            }

            long wallClockMs = System.currentTimeMillis();

            if (timestamps.size() >= MAX_OVERFLOW_CAPACITY) {
                long retryAfterSec = Math.max(1, (long) Math.ceil(windowNanos / 1_000_000_000.0));
                return RateLimitResult.denied(retryAfterSec, true, wallClockMs);
            }

            // Count recent requests that fall strictly within this request's specific sliding window
            long requestCutoff = nowNanos - windowNanos;
            int countInWindow = 0;
            Long oldestInWindow = null;

            for (Long ts : timestamps) {
                if (ts > requestCutoff) {
                    countInWindow++;
                    if (oldestInWindow == null) {
                        oldestInWindow = ts;
                    }
                }
            }

            if (countInWindow < effectiveLimit) {
                timestamps.addLast(nowNanos);
                long remaining = effectiveLimit - countInWindow - 1;
                return RateLimitResult.allowed(remaining, true, wallClockMs);
            } else {
                long retryAfterNanos = windowNanos;
                if (oldestInWindow != null) {
                    retryAfterNanos = (oldestInWindow + windowNanos) - nowNanos;
                }
                long retryAfterMs = (long) Math.ceil(Math.max(0, retryAfterNanos) / 1_000_000.0);
                long retryAfterSec = Math.max(1, (long) Math.ceil(retryAfterMs / 1000.0));
                return RateLimitResult.denied(retryAfterSec, true, wallClockMs);
            }
        }

        synchronized RateLimitResult checkStatus(long nowNanos, long windowNanos, int maxRequests) {
            int effectiveLimit = Math.min(maxRequests, MAX_OVERFLOW_BURST_CAP);

            this.maxObservedWindowNanos = Math.max(this.maxObservedWindowNanos, windowNanos);
            long maxCutoff = nowNanos - this.maxObservedWindowNanos;

            while (!timestamps.isEmpty() && timestamps.peekFirst() <= maxCutoff) {
                timestamps.pollFirst();
            }

            if (timestamps.isEmpty()) {
                this.maxObservedWindowNanos = windowNanos;
            }

            long wallClockMs = System.currentTimeMillis();

            if (timestamps.size() >= MAX_OVERFLOW_CAPACITY) {
                long retryAfterSec = Math.max(1, (long) Math.ceil(windowNanos / 1_000_000_000.0));
                return RateLimitResult.denied(retryAfterSec, true, wallClockMs);
            }

            long requestCutoff = nowNanos - windowNanos;
            int countInWindow = 0;
            Long oldestInWindow = null;

            for (Long ts : timestamps) {
                if (ts > requestCutoff) {
                    countInWindow++;
                    if (oldestInWindow == null) {
                        oldestInWindow = ts;
                    }
                }
            }

            if (countInWindow < effectiveLimit) {
                long remaining = effectiveLimit - countInWindow;
                return RateLimitResult.allowed(remaining, true, wallClockMs);
            } else {
                long retryAfterNanos = windowNanos;
                if (oldestInWindow != null) {
                    retryAfterNanos = (oldestInWindow + windowNanos) - nowNanos;
                }
                long retryAfterMs = (long) Math.ceil(Math.max(0, retryAfterNanos) / 1_000_000.0);
                long retryAfterSec = Math.max(1, (long) Math.ceil(retryAfterMs / 1000.0));
                return RateLimitResult.denied(retryAfterSec, true, wallClockMs);
            }
        }

        synchronized void clear() {
            timestamps.clear();
            maxObservedWindowNanos = 60_000_000_000L;
        }

        synchronized int getActiveRequestCount(long nowNanos, long windowNanos) {
            long requestCutoff = nowNanos - windowNanos;
            int count = 0;
            for (Long ts : timestamps) {
                if (ts > requestCutoff) {
                    count++;
                }
            }
            return count;
        }
    }
}
