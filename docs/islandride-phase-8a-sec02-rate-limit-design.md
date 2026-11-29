# IslandRide — Phase 8A SEC-02 Step 1: Rate Limiting & Abuse Prevention Design Audit

- **Audit Date:** November 15, 2026
- **Auditor:** Antigravity (Google DeepMind Security & Architecture Reviewer)
- **Target Repository:** IslandRide (`https://github.com/Mr-Dev7/IslandRide`)
- **Active Branch:** `main`
- **Current HEAD Commit:** `b448cc1` (`fix(security): revoke refresh tokens after password changes`)
- **Document Status:** Design & Architecture Proposal (Inspection Only — No Code Modifications)

---

## 1. Existing Implementation Analysis

### 1.1 Existing `RateLimitService`
The repository contains an initial rate-limiting component located at:
`backend/src/main/java/com/islandride/core/security/RateLimitService.java`

```java
public class RateLimitService {
    private final StringRedisTemplate redisTemplate;
    private final boolean enabled;
    private final Map<String, WindowCounter> localFallbackCounters = new ConcurrentHashMap<>();

    public void checkLimit(String bucketKey, int maxRequests, Duration window) {
        if (!enabled || maxRequests <= 0) return;
        long count = incrementCounter(bucketKey, window);
        if (count > maxRequests) {
            throw new RateLimitExceededException("Rate limit exceeded. Please try again shortly.");
        }
    }
}
```

#### Observations & Limitations:
1. **Fixed-Window Counter**:
   - Uses Redis `opsForValue().increment(fullKey)`.
   - On `value == 1L`, it issues a separate `redisTemplate.expire(fullKey, window)`.
   - **Race Condition & Orphaned Keys**: If the application crashes, the Redis connection is interrupted, or an exception occurs between the `increment` and `expire` operations, the Redis key is created with no TTL (`TTL = -1`). Because Redis in `docker-compose.yml` uses `--maxmemory-policy volatile-lru`, keys without TTL are **never evicted**, resulting in permanent lockout of that key and Redis memory leakage.
   - **Boundary Bursting**: A fixed-window counter permits $2 \times \text{limit}$ requests across the window boundary (e.g., $N$ requests at second 59 and $N$ requests at second 01 of the next minute).
2. **Current Usage Scope**:
   - `RateLimitService` is currently invoked in only **one** place across the entire backend: `VehicleMediaDocumentService.java` (line 83) for vehicle image uploads (`upload:user:<userId>`).
   - It is **completely unintegrated** into authentication, registration, password recovery, or public catalog discovery.

---

### 1.2 Redis Configuration & Connectivity
- **Local Profile (`application-local.yml`)**:
  - Connects to Redis via `REDIS_HOST:localhost`, `REDIS_PORT:6379`, `REDIS_PASSWORD:redis_dev_password`.
  - Configures `timeout: 2000ms`.
  - Spring Boot auto-configures `StringRedisTemplate`.
- **Production Profile (`application-prod.yml`)**:
  - Connects via `${REDIS_HOST}`, `${REDIS_PORT}`, `${REDIS_PASSWORD}`, with optional `${REDIS_SSL_ENABLED:false}`.
  - Configures `timeout: 3000ms`.
- **Docker Compose (`docker-compose.yml`)**:
  - Image: `redis:7.4-alpine`, container: `islandride-redis`.
  - Flags: `--requirepass`, `--appendonly yes`, `--maxmemory 256mb`, `--maxmemory-policy volatile-lru`.
  - Port: `127.0.0.1:6379->6379`.
  - Status: Up and healthy.

---

### 1.3 Spring Security Filter Chain (`SecurityConfig.java`)
- **Publicly Permitted Auth Endpoints**:
  - `POST /api/v1/auth/login`
  - `POST /api/v1/auth/register`
  - `POST /api/v1/auth/refresh`
  - `POST /api/v1/auth/logout`
  - `POST /api/v1/auth/forgot-password`
  - `POST /api/v1/auth/reset-password`
  - `POST /api/v1/partners/register`
- All the above endpoints are configured with `.permitAll()` and are excluded from CSRF validation (`ignoringRequestMatchers`).
- The security filter chain contains `JwtAuthenticationFilter` before `UsernamePasswordAuthenticationFilter`.
- **There is no Rate Limiting Filter** in the Spring Security filter chain. All incoming HTTP requests reach `AuthController` and `PartnerController` directly without rate checks.

---

### 1.4 Authentication Controller & Service (`AuthController.java`, `AuthService.java`)
1. **Login (`POST /api/v1/auth/login`)**:
   - Calls `authService.login(request)`.
   - If user not found or password invalid, throws `BadCredentialsException("Invalid email or password")`.
   - **No failure tracking**: Failed login attempts are not counted in Redis or memory.
   - **No lockout mechanism**: An attacker can submit millions of login requests without delay, throttling, or backoff.
2. **Registration (`POST /api/v1/auth/register` & `POST /api/v1/partners/register`)**:
   - Direct database queries: `userRepository.existsByEmail(...)` and `existsByPhone(...)`.
   - No rate limiting exists. Automated scripts can mass-register bot accounts, inflating MySQL storage and triggering outbound welcome emails.
3. **Forgot Password (`POST /api/v1/auth/forgot-password`)**:
   - Calls `authService.forgotPassword(request)`.
   - Dispatches reset email if user exists.
   - Generates a new `PasswordResetToken` on every request.
   - No rate limiting exists. An attacker can repeatedly submit a victim's email address, causing email provider quota exhaustion, financial costs, and victim inbox flooding.
4. **Reset Password (`POST /api/v1/auth/reset-password`)**:
   - Performs hash comparison and single-use invalidation.
   - No rate limiting exists. Attackers can attempt automated brute force of reset tokens.

---

### 1.5 Edge Proxy & Client IP Propagation (`default.conf`)
- Nginx config (`infrastructure/nginx/default.conf`):
  ```nginx
  location /api/ {
      proxy_pass http://backend:8080/api/;
      proxy_set_header Host $host;
      proxy_set_header X-Real-IP $remote_addr;
      proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
      proxy_set_header X-Forwarded-Proto $scheme;
  }
  ```
- **Spring Boot Proxy Trust Vulnerability**:
  - `application.yml` and `application-prod.yml` do **not** configure `server.forward-headers-strategy: framework` (or `native`).
  - Without this configuration, `request.getRemoteAddr()` in Spring Boot returns the IP of the immediate TCP connection: the Nginx container's internal IP (e.g., `172.20.0.x`).
  - If rate limiting naively used `request.getRemoteAddr()`, all clients routing through Nginx would share a single IP bucket, causing a single abusive user to lock out all legitimate users globally.
  - Conversely, if the backend naively reads `X-Forwarded-For` without validating trusted proxies, external clients can spoof `X-Forwarded-For: 1.2.3.4` and change it on every request, trivially bypassing IP rate limits.

---

### 1.6 Exception Handling & Response Conventions (`GlobalExceptionHandler.java`)
- `GlobalExceptionHandler.java` already defines a handler for `RateLimitExceededException`:
  ```java
  @ExceptionHandler(RateLimitExceededException.class)
  public ResponseEntity<ErrorResponse> handleRateLimit(RateLimitExceededException ex, HttpServletRequest request) {
      String correlationId = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
      log.warn("Rate limit exceeded [correlationId={}]: {}", correlationId, ex.getMessage());

      ErrorResponse error = ErrorResponse.of(
              "https://errors.islandride.in/rate-limit-exceeded",
              "Too Many Requests",
              HttpStatus.TOO_MANY_REQUESTS.value(),
              ex.getMessage(),
              request.getRequestURI(),
              correlationId
      );
      return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(error);
  }
  ```
- **Limitation**:
  - Does not emit standard `Retry-After: <seconds>` HTTP header.
  - Does not emit standard rate-limit telemetry headers (`X-RateLimit-Limit`, `X-RateLimit-Remaining`, `X-RateLimit-Reset`).

---

### 1.7 Existing Rate Limiting Test Coverage
- `git grep -i "RateLimit" backend/src/test/` returns **0 results**.
- There are currently **zero** automated unit or integration tests for `RateLimitService` or rate limiting in the test suite.

---

## 2. Confirmed Security Gaps

| Vulnerability ID | Endpoint | Severity | Description |
|:---|:---|:---|:---|
| **GAP-SEC02-01** | `POST /api/v1/auth/login` | **CRITICAL** | **Unrestricted Credential Stuffing & Brute Force**: No rate limiting per IP or per account identifier. Attackers can execute dictionary attacks against passwords and password spraying across accounts. |
| **GAP-SEC02-02** | `POST /api/v1/auth/forgot-password` | **HIGH** | **Mail Bombing & Outbound Quota Exhaustion**: Unrestricted password-reset requests allow automated harassment of registered users and depletion of SMTP provider quotas. |
| **GAP-SEC02-03** | `POST /api/v1/auth/register` & `POST /api/v1/partners/register` | **HIGH** | **Automated Account Creation & Account Enumeration**: Unthrottled tourist and partner registration enables bot account flooding and user enumeration via duplicate email collision checks. |
| **GAP-SEC02-04** | `POST /api/v1/auth/reset-password` | **MEDIUM** | **Automated Token Guessing**: No rate limiting on reset-token validation attempts. |
| **GAP-SEC02-05** | `RateLimitService` | **MEDIUM** | **TTL Race Condition & Orphaned Key Leakage**: Fixed-window counter separates `INCR` and `EXPIRE`. Network drops or exceptions leave keys without TTLs, causing permanent blockage under `volatile-lru`. |
| **GAP-SEC02-06** | `GlobalExceptionHandler` | **LOW** | **Missing RFC 6585 `Retry-After` Header**: 429 response does not inform legitimate clients when the block will be lifted. |
| **GAP-SEC02-07** | Spring Boot Configuration | **HIGH** | **Missing Trusted Proxy / Forwarded Header Strategy**: `request.getRemoteAddr()` resolves to Nginx container IP, risking cluster-wide DoS if IP limiting is applied without trusted header resolution. |
| **GAP-SEC02-08** | Testing Suite | **MEDIUM** | **Zero Test Coverage**: Rate-limiting logic is completely untested in unit and integration suites. |

---

## 3. Recommended Architecture

### 3.1 Rate Limiting Enforcement Layers
To achieve robust defense-in-depth, rate limiting must operate across two distinct layers:

```
[ Incoming Request ]
        │
        ▼
[ Edge Nginx Proxy ] ── (Sets X-Real-IP, X-Forwarded-For)
        │
        ▼
[ Spring Security Filter Chain ]
        │
        ├──► [ RateLimitFilter ] ──► (Tier 1: IP-Based Protection)
        │       Checks: RateLimitService.isAllowed(ipKey, limit, window)
        │       If Exceeded ──► Returns HTTP 429 + Retry-After + ErrorResponse
        │
        ▼
[ AuthController / AuthService ]
        │
        └──► [ AuthRateLimiter ] ──► (Tier 2: Account-Based Protection)
                Checks: Failed login attempts by normalized email SHA-256 hash.
                On Failure ──► Increments failed counter in Redis.
                On Success ──► Resets failed counter in Redis.
                If Exceeded ──► Throws RateLimitExceededException (HTTP 429)
```

1. **Tier 1 — IP-Based Rate Limiting Filter (`RateLimitFilter`)**:
   - Executes early in the HTTP request lifecycle (before controller invocation, body serialization, and DB queries).
   - Resolves the verified client IP from trusted headers.
   - Throttles burst requests from a single IP to protect against volume-based brute force, denial of service, and registration flooding.
2. **Tier 2 — Account-Based Failed Attempt Protection (`AuthRateLimiter` / `AuthService`)**:
   - Evaluated inside `AuthService.login` and `AuthService.forgotPassword`.
   - Protects against **distributed password spraying** (where an attacker distributes login attempts against a single victim email across hundreds of different IP addresses).
   - Increments an attempt counter **only upon authentication failure** (`BadCredentialsException`).
   - Resets the failed counter upon successful login.

---

### 3.2 Algorithm Selection: Atomic Sliding Window Log (Redis ZSET)
Rather than a naive fixed-window counter, SEC-02 should implement a **Sliding Window Log** using Redis Sorted Sets (`ZSET`) executed atomically via a Redis Lua script:

```lua
-- KEYS[1]: Rate limit key
-- ARGV[1]: Current epoch millisecond timestamp
-- ARGV[2]: Window duration in milliseconds
-- ARGV[3]: Maximum requests permitted
-- ARGV[4]: Unique member identifier (timestamp-uuid)

local key = KEYS[1]
local now = tonumber(ARGV[1])
local window = tonumber(ARGV[2])
local limit = tonumber(ARGV[3])
local member = ARGV[4]
local clearBefore = now - window

-- 1. Remove entries outside the sliding window
redis.call('ZREMRANGEBYSCORE', key, 0, clearBefore)

-- 2. Count active requests in current sliding window
local currentCount = redis.call('ZCARD', key)

if currentCount < limit then
    -- 3. Add current request and reset TTL to window duration
    redis.call('ZADD', key, now, member)
    redis.call('PEXPIRE', key, window)
    return {1, limit - currentCount - 1, 0} -- {allowed=true, remaining, retryAfterSeconds=0}
else
    -- 4. Rate limit exceeded: compute remaining TTL for Retry-After
    local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
    local retryAfterMs = 0
    if oldest and #oldest >= 2 then
        retryAfterMs = (tonumber(oldest[2]) + window) - now
    else
        retryAfterMs = window
    end
    if retryAfterMs < 0 then retryAfterMs = 0 end
    local retryAfterSeconds = math.ceil(retryAfterMs / 1000)
    return {0, 0, retryAfterSeconds} -- {allowed=false, remaining=0, retryAfterSeconds}
end
```

#### Advantages:
1. **100% Atomic**: `ZREMRANGEBYSCORE`, `ZCARD`, `ZADD`, and `PEXPIRE` execute within a single atomic Redis Lua script. Eliminates race conditions and orphaned keys without TTL.
2. **Zero Boundary Bursting**: Guarantees that at no time can a client exceed the limit within any continuous window of length $W$.
3. **Exact `Retry-After` Calculation**: Automatically calculates the exact number of seconds until the oldest entry expires from the sliding window.

---

### 3.3 Trusted Proxy & Client IP Resolution Strategy
To ensure client IP rate limiting cannot be spoofed or cause shared-proxy lockouts:

1. **Configure Spring Boot Forwarded Headers**:
   In `application.yml` and `application-prod.yml`:
   ```yaml
   server:
     forward-headers-strategy: framework
   ```
2. **Client IP Resolver Utility (`ClientIpResolver.java`)**:
   - Inspects `X-Forwarded-For`.
   - Extracts the leftmost public/external IP address when requests arrive through the trusted reverse proxy network (Docker bridge `172.16.0.0/12`, localhost `127.0.0.1`, `::1`).
   - Falls back to `request.getRemoteAddr()`.
   - Validates IP syntax (IPv4/IPv6 regex) to prevent key injection into Redis.

---

### 3.4 Preventing Account Enumeration & Malicious Account Lockouts

#### A. Preventing Account Enumeration
1. **Login**:
   - Both non-existent accounts and invalid passwords increment the account-level failure counter.
   - When account rate limiting triggers, return a generic 429 response:
     `"Too many failed login attempts. Please try again in 15 minutes."`
   - The response timing and error message are identical whether the account exists in MySQL or not.
2. **Forgot Password**:
   - Both existing and non-existent accounts decrement the rate limit counter for that email.
   - Response is always HTTP 200: `"If an account exists with this email, a password reset link has been dispatched"`.

#### B. Preventing Malicious Denial of Service (DoS) Lockouts
- **Vulnerability**: If an attacker can lock an account permanently by sending 5 failed passwords for `admin@islandride.in`, the attacker can deny service to legitimate users across the platform at will.
- **Strict Mitigation Rules**:
  1. **Zero Database Modifications**: Failed login attempts **must never** update `users.status = LOCKED` in MySQL. Database locks remain strictly reserved for manual admin governance.
  2. **Temporary Ephemeral Throttling**: Account lockout is strictly a temporary Redis-backed throttle (e.g., 15 minutes TTL). Once the window elapses, the account unlocks automatically.
  3. **Dual-Key Threshold Balancing**:
     - IP-level threshold is set to permit normal household/office NAT sharing (e.g., 20 attempts / 15 min per IP).
     - Account-level threshold triggers after 5 consecutive failed attempts across any IP.
     - Even during temporary account throttling, the legitimate user can immediately initiate a password reset via email, bypassing the attacker's lockout.

---

### 3.5 Privacy & PII Protection (No PII in Redis or Logs)
- **Email Hashing**: Account rate limit keys must **never** contain plaintext email addresses.
- Keys must use SHA-256 of the normalized (trimmed and lowercased) email address:
  `ratelimit:auth:login:account:<sha256(email)>`
- **Zero PII Logging**: Rate limit warnings must log only the masked IP (e.g. `192.168.1.***`) and the correlation ID. Passwords, emails, and full tokens must never appear in log files.

---

### 3.6 Redis Failure & Fallback Strategy (Fail-Open vs. Fail-Closed)

| Mode | Behavior on Redis Outage | Trade-off Analysis | Recommendation |
|:---|:---|:---|:---|
| **Fail-Closed** | Reject all authentication requests with HTTP 503 / 500 if Redis fails. | Guarantees no unthrottled traffic ever reaches backend, but Redis restarts cause 100% outage for all legitimate users. | **Rejected** for auth endpoints. |
| **Fail-Open (Unprotected)** | Allow all auth requests through without checking limits. | High availability, but leaves system completely defenseless during a Redis outage. | **Rejected**. |
| **Hybrid In-Memory Fallback** | Fall back to local, bounded in-memory `ConcurrentHashMap` with clean TTL pruning on each instance if Redis is unavailable. | Each backend instance independently enforces rate limits. High availability is preserved while maintaining brute-force protection. | **Recommended**. |

- When Redis is reachable, all backend instances share cluster-wide atomic counters.
- If Redis times out or throws `QueryTimeoutException` / `RedisConnectionException`:
  - Log a single rate-limited `WARN` message.
  - Switch transparently to local in-memory sliding window for that request.

#### 3.6.1 Local In-Memory Architecture & Aggregate Overflow Semantics
1. **Dedicated Sliding-Window Buckets (`MAX_FALLBACK_ENTRIES = 10,000`)**:
   - Each distinct bucket key and policy is assigned an isolated `InMemorySlidingWindow` using canonical length-prefixed SHA-256 key encoding (`K:<len>:<key>:<windowMs>:<maxRequests>`).
   - Monotonic nanosecond clock (`System.nanoTime()`) drives timestamp tracking, sliding-window cutoffs, and retry-after calculations, immune to host wall-clock jumps or NTP adjustments.
   - Concurrency safety: atomic insertion and double-checked locking under `allocationLock` guarantees capacity is never exceeded by race conditions.
   - Expired buckets are safely pruned; active buckets are never evicted to make room for new keys.

2. **Shared Aggregate Overflow Bucket (`SharedOverflowSlidingWindow`)**:
   - When the 10,000 dedicated bucket capacity is exhausted, new unmapped keys route to `SharedOverflowSlidingWindow`.
   - **Aggregate Protection Semantics**: Uses a single shared timestamp deque across all overflow clients and policies. It provides conservative aggregate protection to safeguard backend resources under DoS attacks; it does **not** provide independent per-policy histories or client isolation.
   - **Mixed-Window Expiry**: Prunes timestamps strictly against the maximum observed window duration so that shorter-window traffic does not erase timestamps required by longer-window evaluations.
   - **Strict Bounds**: Hard-capped at `MAX_OVERFLOW_CAPACITY = 10,000` entries and `MAX_OVERFLOW_BURST_CAP = 100` maximum requests per window.

---

## 4. Proposed Limits and Rationale

| Endpoint | Target Metric | Window | Limit | Rationale |
|:---|:---|:---|:---|:---|
| `POST /api/v1/auth/login` | Client IP | 15 minutes | **30 attempts** | Accommodates shared NATs (hotels, corporate Wi-Fi) while blocking automated brute force scripts. |
| `POST /api/v1/auth/login` | Account Identifier (Email Hash) | 15 minutes | **5 failed attempts** | Blocks credential stuffing and password guessing on targeted accounts. Resets to 0 upon successful login. |
| `POST /api/v1/auth/register` | Client IP | 1 hour | **5 accounts** | Legitimate users only register once or twice; prevents bot account generation. |
| `POST /api/v1/partners/register`| Client IP | 1 hour | **3 requests** | B2B partner registration; high volume indicates automated spam. |
| `POST /api/v1/auth/forgot-password`| Client IP | 15 minutes | **5 requests** | Protects email gateway against flood attacks. |
| `POST /api/v1/auth/forgot-password`| Account Identifier (Email Hash) | 15 minutes | **3 requests** | Prevents inbox harassment and reset email storming for a victim. |
| `POST /api/v1/auth/reset-password` | Client IP | 15 minutes | **10 attempts** | Blocks automated token brute-forcing. |

---

## 5. Redis Key Design

All rate limiting keys follow a structured, namespaced hierarchy:

| Key Pattern | Data Structure | TTL | Description |
|:---|:---|:---|:---|
| `ratelimit:auth:login:ip:<client_ip>` | Redis ZSET | 15 min | Sliding window log of login attempts from IP. |
| `ratelimit:auth:login:account:<sha256_email>` | Redis String (Counter) / ZSET | 15 min | Failed login attempts for account. Deleted upon successful authentication. |
| `ratelimit:auth:register:ip:<client_ip>` | Redis ZSET | 1 hour | Sliding window log of tourist registrations from IP. |
| `ratelimit:auth:partner-reg:ip:<client_ip>` | Redis ZSET | 1 hour | Sliding window log of partner registrations from IP. |
| `ratelimit:auth:forgot-pwd:ip:<client_ip>` | Redis ZSET | 15 min | Sliding window log of forgot-password requests from IP. |
| `ratelimit:auth:forgot-pwd:account:<sha256_email>` | Redis ZSET | 15 min | Sliding window log of forgot-password requests for account. |
| `ratelimit:auth:reset-pwd:ip:<client_ip>` | Redis ZSET | 15 min | Sliding window log of reset-password token submissions from IP. |

---

## 6. Required Regression & Unit Tests

The implementation must include comprehensive tests verifying:

1. **IP-Level Login Rate Limiting**:
   - 30 requests within 15 minutes from the same IP succeed (or fail with 401 Bad Credentials).
   - The 31st request from that IP is rejected with **HTTP 429 Too Many Requests**.
   - Verifies `Retry-After` header is present and $> 0$.
   - Verifies RFC 7807 error body structure (`type`, `title`, `status`, `detail`, `correlationId`).
2. **Account-Level Login Rate Limiting (Distributed Password Spraying)**:
   - 5 failed login attempts for `target@example.com` from 5 *different* mock IPs.
   - The 6th login attempt for `target@example.com` (even from a fresh 6th IP) is rejected with **HTTP 429**.
   - Other accounts (e.g. `other@example.com`) can still log in successfully.
3. **Successful Login Clears Failed Counter**:
   - 4 failed login attempts for an account.
   - 5th login attempt succeeds with the correct password.
   - Subsequent failed login attempt starts count fresh at 1 (not locked out).
4. **Forgot-Password Rate Limiting**:
   - 3 forgot-password requests for an email within 15 minutes return HTTP 200.
   - The 4th request returns **HTTP 429** and does **not** dispatch a 4th email.
5. **Registration Throttling**:
   - 5 tourist registration requests from one IP succeed.
   - The 6th registration from the same IP returns **HTTP 429**.
6. **Sliding Window Burst Prevention**:
   - Verifies that boundary attacks across fixed-window intervals are smoothly throttled.
7. **Trusted Proxy & Client IP Extraction**:
   - Verifies that `X-Forwarded-For` from trusted internal Nginx is parsed correctly.
   - Verifies that spoofed `X-Forwarded-For` headers from untrusted clients are disregarded.
8. **Redis Outage Fail-Open / In-Memory Fallback**:
   - Verifies that when Redis template throws an exception, the in-memory fallback engages without 500 errors and continues to protect the endpoint locally.

---

## 7. Exact Files Expected to Change During SEC-02 Implementation

### New Files to Create:
1. `backend/src/main/java/com/islandride/core/security/ratelimit/RateLimitRule.java` (Configuration model for limits, window, and key prefix)
2. `backend/src/main/java/com/islandride/core/security/ratelimit/SlidingWindowRateLimiter.java` (Redis ZSET Lua script engine + local fallback)
3. `backend/src/main/java/com/islandride/core/security/ratelimit/ClientIpResolver.java` (Trusted proxy header resolver)
4. `backend/src/main/java/com/islandride/core/security/ratelimit/RateLimitFilter.java` (Spring Security / OncePerRequestFilter for IP rate limiting)
5. `backend/src/test/java/com/islandride/core/security/ratelimit/SlidingWindowRateLimiterTest.java` (Unit tests for rate limit engine)
6. `backend/src/test/java/com/islandride/auth/AuthenticationRateLimitIntegrationTest.java` (MockMvc integration tests covering all auth rate limit scenarios)

### Existing Files to Modify:
1. `backend/src/main/java/com/islandride/core/security/RateLimitService.java` (Refactor to use sliding window engine, maintaining backward compatibility for upload limits)
2. `backend/src/main/java/com/islandride/core/config/SecurityConfig.java` (Register `RateLimitFilter` before `JwtAuthenticationFilter`)
3. `backend/src/main/java/com/islandride/identityaccess/service/AuthService.java` (Integrate account-level login failure tracking and forgot-password throttling)
4. `backend/src/main/java/com/islandride/core/exception/RateLimitExceededException.java` (Add `retryAfterSeconds` field)
5. `backend/src/main/java/com/islandride/core/exception/GlobalExceptionHandler.java` (Populate `HttpHeaders.RETRY_AFTER` in 429 responses)
6. `backend/src/main/resources/application.yml` & `application-prod.yml` (Add `server.forward-headers-strategy: framework` and rate-limit configuration properties)

---

## 8. Recommended Implementation Sequence

```
Step 1: Audit & Architecture Design (COMPLETED - This Document)
   │
   ▼
Step 2: Core Rate Limiting Engine & Lua Script
   - Implement `SlidingWindowRateLimiter` with atomic Lua script.
   - Implement `ClientIpResolver` with proxy awareness.
   - Enhance `RateLimitExceededException` & `GlobalExceptionHandler` with `Retry-After`.
   - Unit test engine with mock Redis and in-memory fallback.
   - Run verification.
   │
   ▼
Step 3: Edge & IP-Level Protection (`RateLimitFilter`)
   - Register `RateLimitFilter` in `SecurityConfig`.
   - Protect `/api/v1/auth/register`, `/partners/register`, `/forgot-password`, `/reset-password`.
   - Configure `server.forward-headers-strategy: framework`.
   - Integration test IP rate limiting via MockMvc.
   - Run verification.
   │
   ▼
Step 4: Account-Level Defense in `AuthService`
   - Implement account-level failed login counter with SHA-256 email hashing.
   - Increment on `BadCredentialsException`, reset on login success.
   - Enforce temporary account throttling.
   - Protect `/forgot-password` against target email flooding.
   - Integration test dual-key and distributed password-spray scenarios.
   - Run verification.
   │
   ▼
Step 5: Full Test Suite, Diff Review & Commit
   - Run complete backend test suite (`mvn clean verify`).
   - Run complete frontend test suite (`npm run test:ci`).
   - Review complete git diff for secrets and cleanliness.
   - Commit and push SEC-02.
```

---

## 9. Verification & Health Confirmation

- **Working Tree State:** Completely clean. Zero source code, database, or configuration files were modified.
- **Git HEAD:** `b448cc1` on branch `main` (synchronized with `origin/main`).
- **Docker Containers:**
  - `islandride-mysql` — Up (healthy)
  - `islandride-redis` — Up (healthy)
  - `islandride-backend` — Up (healthy)
  - `islandride-frontend` — Up (healthy)

