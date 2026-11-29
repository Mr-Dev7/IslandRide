package com.islandride.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.core.security.RateLimitService;
import com.islandride.identityaccess.dto.LoginRequest;
import com.islandride.identityaccess.dto.RegisterRequest;
import com.islandride.identityaccess.service.AuthService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class LoginRateLimitIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    @Autowired
    private RateLimitService rateLimitService;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private final Set<String> redisKeysToClean = ConcurrentHashMap.newKeySet();
    private final AtomicInteger ipSubnetCounter = new AtomicInteger(10);

    private String nextClientIp() {
        return "198.51.100." + ipSubnetCounter.incrementAndGet();
    }

    private void trackRedisKey(String bucketKey, int maxRequests, Duration window) {
        redisKeysToClean.add(RateLimitService.buildRedisKey(bucketKey, window.toMillis(), maxRequests));
    }

    @BeforeEach
    void setUp() {
        redisKeysToClean.clear();
    }

    @AfterEach
    void cleanUp() {
        if (redisTemplate != null && !redisKeysToClean.isEmpty()) {
            try {
                redisTemplate.delete(redisKeysToClean);
            } catch (Exception ignored) {
            }
        }
    }

    private String createTestUser(String password) {
        String email = "rate_limit_user_" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String phone = "+9197" + UUID.randomUUID().toString().replaceAll("[^0-9]", "2").substring(0, 8);
        authService.registerTourist(new RegisterRequest(email, password, "Rate", "Tester", phone));
        return email;
    }

    private ResultActions performLogin(String email, String password, String directPeerIp, String forwardedFor) throws Exception {
        LoginRequest req = new LoginRequest(email, password);
        return mockMvc.perform(post("/api/v1/auth/login")
                .with(request -> {
                    if (directPeerIp != null) {
                        request.setRemoteAddr(directPeerIp);
                    }
                    return request;
                })
                .headers(headers -> {
                    if (forwardedFor != null) {
                        headers.set("X-Forwarded-For", forwardedFor);
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)));
    }

    @Test
    @DisplayName("IP Rate Limiting: 30 attempts permitted per 15 minutes; 31st returns HTTP 429 with Retry-After")
    void ipRateLimitingEnforcedAt30Attempts() throws Exception {
        String clientIp = nextClientIp();
        trackRedisKey("auth:login:ip:" + clientIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

        // 30 consecutive attempts from same IP (testing different emails to avoid hitting 5-attempt account limit)
        for (int i = 1; i <= 30; i++) {
            String targetEmail = "ip_test_target_" + i + "_" + UUID.randomUUID().toString().substring(0, 6) + "@example.com";
            trackRedisKey("auth:login:account:" + RateLimitService.sha256Hex(targetEmail),
                    AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

            performLogin(targetEmail, "WrongPass123!", clientIp, null)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.title").value("Authentication Failed"));
        }

        // 31st attempt from the same IP must be rejected with HTTP 429 Too Many Requests
        String finalEmail = "ip_test_target_31_" + UUID.randomUUID().toString().substring(0, 6) + "@example.com";
        trackRedisKey("auth:login:account:" + RateLimitService.sha256Hex(finalEmail),
                AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

        performLogin(finalEmail, "WrongPass123!", clientIp, null)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.type").value("https://errors.islandride.in/rate-limit-exceeded"))
                .andExpect(jsonPath("$.title").value("Too Many Requests"))
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    @DisplayName("Account Failed-Login Limiting: 5 failed attempts permitted; 6th attempt is blocked with HTTP 429")
    void accountFailedLoginLimitingEnforcedAt5Attempts() throws Exception {
        String password = "CorrectPassword123!";
        String email = createTestUser(password);
        String accountBucket = "auth:login:account:" + RateLimitService.sha256Hex(email);
        trackRedisKey(accountBucket, AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

        // Perform 5 failed attempts from 5 distinct IPs (defeating IP limits to test distributed password spraying)
        for (int i = 1; i <= 5; i++) {
            String ip = nextClientIp();
            trackRedisKey("auth:login:ip:" + ip, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

            performLogin(email, "BadPassword" + i, ip, null)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.title").value("Authentication Failed"));
        }

        // 6th attempt from a fresh IP (even with CORRECT credentials!) is blocked with HTTP 429
        String freshIp = nextClientIp();
        trackRedisKey("auth:login:ip:" + freshIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

        performLogin(email, password, freshIp, null)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.type").value("https://errors.islandride.in/rate-limit-exceeded"))
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    @DisplayName("Account Normalization: Case variations cannot bypass account rate limit")
    void accountNormalizationPreventsBypass() throws Exception {
        String password = "SecurePassword123!";
        String email = createTestUser(password);
        String accountBucket = "auth:login:account:" + RateLimitService.sha256Hex(email);
        trackRedisKey(accountBucket, AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

        int atIndex = email.indexOf('@');
        // 5 failures using varied casing across local part and domain
        String[] variations = {
                email.toUpperCase(),
                email.toLowerCase(),
                email.substring(0, 4).toUpperCase() + email.substring(4),
                email.substring(0, atIndex).toUpperCase() + email.substring(atIndex),
                email.substring(0, atIndex) + email.substring(atIndex).toUpperCase()
        };

        for (String variation : variations) {
            String ip = nextClientIp();
            trackRedisKey("auth:login:ip:" + ip, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

            performLogin(variation, "WrongPass!", ip, null)
                    .andExpect(status().isUnauthorized());
        }

        // 6th attempt with canonical email is blocked with HTTP 429
        String finalIp = nextClientIp();
        trackRedisKey("auth:login:ip:" + finalIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

        performLogin(email, password, finalIp, null)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    @Test
    @DisplayName("Successful Login: Clears failed login counter so subsequent failures start from 0")
    void successfulLoginResetsFailedAttemptCounter() throws Exception {
        String password = "MySecretPassword123!";
        String email = createTestUser(password);
        String accountBucket = "auth:login:account:" + RateLimitService.sha256Hex(email);
        trackRedisKey(accountBucket, AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

        // 3 failed attempts
        for (int i = 1; i <= 3; i++) {
            String ip = nextClientIp();
            trackRedisKey("auth:login:ip:" + ip, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

            performLogin(email, "WrongPassword!", ip, null)
                    .andExpect(status().isUnauthorized());
        }

        // Successful login
        String successIp = nextClientIp();
        trackRedisKey("auth:login:ip:" + successIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

        performLogin(email, password, successIp, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(cookie().exists("refresh_token"));

        // After successful login, the user can fail again up to 5 times without being blocked at 4
        for (int i = 1; i <= 5; i++) {
            String ip = nextClientIp();
            trackRedisKey("auth:login:ip:" + ip, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

            performLogin(email, "WrongPasswordAgain!", ip, null)
                    .andExpect(status().isUnauthorized());
        }

        // 6th attempt after reset is now blocked with HTTP 429
        String freshIp = nextClientIp();
        trackRedisKey("auth:login:ip:" + freshIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

        performLogin(email, password, freshIp, null)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    @Test
    @DisplayName("Enumeration & Timing Defense: Nonexistent email returns identical 401 and enforces 5-attempt rate limit")
    void nonExistentAccountEnforcesRateLimitAndIdenticalResponse() throws Exception {
        String nonExistentEmail = "ghost_user_" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String accountBucket = "auth:login:account:" + RateLimitService.sha256Hex(nonExistentEmail);
        trackRedisKey(accountBucket, AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

        // 5 failed attempts against non-existent account
        for (int i = 1; i <= 5; i++) {
            String ip = nextClientIp();
            trackRedisKey("auth:login:ip:" + ip, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

            performLogin(nonExistentEmail, "Guess123!", ip, null)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.title").value("Authentication Failed"))
                    .andExpect(jsonPath("$.detail").value("Invalid email or password"));
        }

        // 6th attempt against non-existent account returns HTTP 429 Too Many Requests
        String finalIp = nextClientIp();
        trackRedisKey("auth:login:ip:" + finalIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

        performLogin(nonExistentEmail, "Guess123!", finalIp, null)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.type").value("https://errors.islandride.in/rate-limit-exceeded"))
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    @DisplayName("Account Isolation: Rate limiting one account does not impact independent accounts")
    void rateLimitingOneAccountDoesNotImpactOthers() throws Exception {
        String passwordA = "PasswordA123!";
        String emailA = createTestUser(passwordA);
        String bucketA = "auth:login:account:" + RateLimitService.sha256Hex(emailA);
        trackRedisKey(bucketA, AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

        String passwordB = "PasswordB123!";
        String emailB = createTestUser(passwordB);
        String bucketB = "auth:login:account:" + RateLimitService.sha256Hex(emailB);
        trackRedisKey(bucketB, AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

        // Lock out Account A with 5 failed attempts
        for (int i = 1; i <= 5; i++) {
            String ip = nextClientIp();
            trackRedisKey("auth:login:ip:" + ip, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);
            performLogin(emailA, "WrongPass!", ip, null).andExpect(status().isUnauthorized());
        }

        // Account A is blocked
        String ipA = nextClientIp();
        trackRedisKey("auth:login:ip:" + ipA, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);
        performLogin(emailA, passwordA, ipA, null).andExpect(status().isTooManyRequests());

        // Account B logs in successfully
        String ipB = nextClientIp();
        trackRedisKey("auth:login:ip:" + ipB, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);
        performLogin(emailB, passwordB, ipB, null).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Trusted Proxy Resolution: X-Forwarded-For from 127.0.0.1 trusted proxy correctly resolves client IP")
    void trustedProxyXForwardedForResolvedCorrectly() throws Exception {
        String clientIp = nextClientIp();
        trackRedisKey("auth:login:ip:" + clientIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

        // 30 attempts routed through trusted proxy 127.0.0.1 with X-Forwarded-For
        for (int i = 1; i <= 30; i++) {
            String targetEmail = "proxy_target_" + i + "_" + UUID.randomUUID().toString().substring(0, 6) + "@example.com";
            trackRedisKey("auth:login:account:" + RateLimitService.sha256Hex(targetEmail),
                    AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

            performLogin(targetEmail, "WrongPass!", "127.0.0.1", clientIp)
                    .andExpect(status().isUnauthorized());
        }

        // 31st attempt from clientIp via trusted proxy is rate-limited
        String finalEmail = "proxy_target_31_" + UUID.randomUUID().toString().substring(0, 6) + "@example.com";
        trackRedisKey("auth:login:account:" + RateLimitService.sha256Hex(finalEmail),
                AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

        performLogin(finalEmail, "WrongPass!", "127.0.0.1", clientIp)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

        // A different client IP via the same trusted proxy is NOT rate limited
        String otherClientIp = nextClientIp();
        trackRedisKey("auth:login:ip:" + otherClientIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);
        performLogin(finalEmail, "WrongPass!", "127.0.0.1", otherClientIp)
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Untrusted Direct Peer: Spoofed X-Forwarded-For is ignored, direct peer IP is enforced")
    void untrustedDirectPeerIgnoresSpoofedForwardedHeader() throws Exception {
        String attackerDirectIp = nextClientIp();
        trackRedisKey("auth:login:ip:" + attackerDirectIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

        // Attacker attempts 30 logins from attackerDirectIp, each time forging a different X-Forwarded-For
        for (int i = 1; i <= 30; i++) {
            String targetEmail = "spoof_target_" + i + "_" + UUID.randomUUID().toString().substring(0, 6) + "@example.com";
            trackRedisKey("auth:login:account:" + RateLimitService.sha256Hex(targetEmail),
                    AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

            String spoofedHeader = "10.0.0." + i + ", 192.168.1." + i;
            performLogin(targetEmail, "WrongPass!", attackerDirectIp, spoofedHeader)
                    .andExpect(status().isUnauthorized());
        }

        // 31st attempt from attackerDirectIp is blocked regardless of forged header
        String finalEmail = "spoof_target_31_" + UUID.randomUUID().toString().substring(0, 6) + "@example.com";
        trackRedisKey("auth:login:account:" + RateLimitService.sha256Hex(finalEmail),
                AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

        performLogin(finalEmail, "WrongPass!", attackerDirectIp, "8.8.8.8")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    private record AttemptResponse(int status, String retryAfter) {}

    @Test
    @DisplayName("Concurrent Failed Logins: Multiple parallel failed requests strictly enforce rate limit")
    void concurrentFailedLoginsSafelyEnforceLimit() throws Exception {
        String password = "ConcurrentPassword123!";
        String email = createTestUser(password);
        String accountBucket = "auth:login:account:" + RateLimitService.sha256Hex(email);
        trackRedisKey(accountBucket, AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

        int totalThreads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalThreads);
        ConcurrentLinkedQueue<AttemptResponse> responses = new ConcurrentLinkedQueue<>();

        for (int i = 0; i < totalThreads; i++) {
            String threadIp = nextClientIp();
            trackRedisKey("auth:login:ip:" + threadIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

            executor.submit(() -> {
                try {
                    startLatch.await();
                    var mvcResult = performLogin(email, "WrongPassword!", threadIp, null).andReturn();
                    int status = mvcResult.getResponse().getStatus();
                    String retryAfter = mvcResult.getResponse().getHeader(HttpHeaders.RETRY_AFTER);
                    responses.add(new AttemptResponse(status, retryAfter));
                } catch (Exception e) {
                    responses.add(new AttemptResponse(500, null));
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertThat(doneLatch.await(15, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        // Exactly 5 failed requests must receive 401 Unauthorized
        long count401 = responses.stream().filter(r -> r.status() == 401).count();
        // Remaining 5 requests must receive 429 Too Many Requests
        long count429 = responses.stream().filter(r -> r.status() == 429).count();

        assertThat(count401).isEqualTo(5L);
        assertThat(count429).isEqualTo(5L);

        // Every 429 response must provide a valid positive Retry-After header
        responses.stream()
                .filter(r -> r.status() == 429)
                .forEach(r -> {
                    assertThat(r.retryAfter()).isNotNull();
                    assertThat(Long.parseLong(r.retryAfter())).isPositive();
                });

        // Account must now be blocked
        String checkIp = nextClientIp();
        trackRedisKey("auth:login:ip:" + checkIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);
        performLogin(email, password, checkIp, null)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    @Test
    @DisplayName("Concurrent Failed Logins (Non-existent Account): Strictly enforces 5-attempt limit without leaking account state")
    void concurrentFailedLoginsNonExistentAccountSafelyEnforcesLimit() throws Exception {
        String nonExistentEmail = "ghost_concurrent_" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String accountBucket = "auth:login:account:" + RateLimitService.sha256Hex(nonExistentEmail);
        trackRedisKey(accountBucket, AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

        int totalThreads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalThreads);
        ConcurrentLinkedQueue<AttemptResponse> responses = new ConcurrentLinkedQueue<>();

        for (int i = 0; i < totalThreads; i++) {
            String threadIp = nextClientIp();
            trackRedisKey("auth:login:ip:" + threadIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);

            executor.submit(() -> {
                try {
                    startLatch.await();
                    var mvcResult = performLogin(nonExistentEmail, "WrongPassword!", threadIp, null).andReturn();
                    int status = mvcResult.getResponse().getStatus();
                    String retryAfter = mvcResult.getResponse().getHeader(HttpHeaders.RETRY_AFTER);
                    responses.add(new AttemptResponse(status, retryAfter));
                } catch (Exception e) {
                    responses.add(new AttemptResponse(500, null));
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertThat(doneLatch.await(15, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        // Exactly 5 failed requests must receive 401 Unauthorized
        long count401 = responses.stream().filter(r -> r.status() == 401).count();
        // Remaining 5 requests must receive 429 Too Many Requests
        long count429 = responses.stream().filter(r -> r.status() == 429).count();

        assertThat(count401).isEqualTo(5L);
        assertThat(count429).isEqualTo(5L);

        // Every 429 response must provide a valid positive Retry-After header
        responses.stream()
                .filter(r -> r.status() == 429)
                .forEach(r -> {
                    assertThat(r.retryAfter()).isNotNull();
                    assertThat(Long.parseLong(r.retryAfter())).isPositive();
                });

        // Non-existent account must now be blocked
        String checkIp = nextClientIp();
        trackRedisKey("auth:login:ip:" + checkIp, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);
        performLogin(nonExistentEmail, "AnyPassword123!", checkIp, null)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    @Test
    @DisplayName("Locale-Independent Normalization: Email handling is immune to Turkish dotless-i JVM default locale")
    void localeIndependentEmailNormalization() throws Exception {
        Locale originalDefault = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));

            String password = "TurkishPassword123!";
            // Use an email containing ASCII 'i'/'I' which would lowercase to dotless 'ı' under Turkish default locale
            String baseEmail = "island_tourist_" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
            String upperEmail = baseEmail.toUpperCase(Locale.ROOT);
            String phone = "+9197" + UUID.randomUUID().toString().replaceAll("[^0-9]", "4").substring(0, 8);

            // 1. Registration with uppercase email normalizes with Locale.ROOT
            authService.registerTourist(new RegisterRequest(upperEmail, password, "Ali", "Kaya", phone));

            String ip1 = nextClientIp();
            trackRedisKey("auth:login:ip:" + ip1, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);
            trackRedisKey("auth:login:account:" + RateLimitService.sha256Hex(baseEmail),
                    AuthService.ACCOUNT_MAX_FAILED_ATTEMPTS, AuthService.ACCOUNT_RATE_LIMIT_WINDOW);

            // 2. Authentication with uppercase email succeeds
            performLogin(upperEmail, password, ip1, null)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").isNotEmpty());

            // 3. Authentication with lowercase email succeeds
            String ip2 = nextClientIp();
            trackRedisKey("auth:login:ip:" + ip2, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);
            performLogin(baseEmail, password, ip2, null)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").isNotEmpty());

            // 4. Rate-limit key sharing under Turkish locale: 5 failed attempts with upperEmail
            for (int i = 1; i <= 5; i++) {
                String ipFail = nextClientIp();
                trackRedisKey("auth:login:ip:" + ipFail, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);
                performLogin(upperEmail, "WrongPass!", ipFail, null)
                        .andExpect(status().isUnauthorized());
            }

            // 5. 6th attempt with lowercase email is blocked with HTTP 429 because both mapped to the same Locale.ROOT hash
            String ipBlocked = nextClientIp();
            trackRedisKey("auth:login:ip:" + ipBlocked, AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);
            performLogin(baseEmail, password, ipBlocked, null)
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
        } finally {
            Locale.setDefault(originalDefault);
        }
    }
}

