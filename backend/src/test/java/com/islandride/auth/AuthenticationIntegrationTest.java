package com.islandride.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.core.security.RateLimitService;
import com.islandride.core.security.RefreshTokenService;
import com.islandride.identityaccess.domain.EmailVerificationToken;
import com.islandride.identityaccess.domain.PasswordResetToken;
import com.islandride.identityaccess.domain.RefreshToken;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.dto.*;
import com.islandride.identityaccess.repository.EmailVerificationTokenRepository;
import com.islandride.identityaccess.repository.PasswordResetTokenRepository;
import com.islandride.identityaccess.repository.RefreshTokenRepository;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.identityaccess.service.AuthService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@org.springframework.transaction.annotation.Transactional
@org.springframework.test.annotation.DirtiesContext
class AuthenticationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Autowired
    private AuthService authService;

    @Autowired
    private jakarta.persistence.EntityManager entityManager;

    @Autowired(required = false)
    private RateLimitService rateLimitService;

    private String testEmail;
    private String testPhone;

    @BeforeEach
    void setUp() {
        if (rateLimitService != null) {
            rateLimitService.resetLimit("auth:login:ip:127.0.0.1", AuthService.IP_MAX_LOGIN_ATTEMPTS, AuthService.IP_RATE_LIMIT_WINDOW);
            rateLimitService.resetLimit("auth:register:ip:127.0.0.1", 30, AuthService.IP_RATE_LIMIT_WINDOW);
            rateLimitService.resetLimit("auth:forgot-password:ip:127.0.0.1", 10, AuthService.IP_RATE_LIMIT_WINDOW);
            rateLimitService.resetLimit("auth:reset-password:ip:127.0.0.1", 10, AuthService.IP_RATE_LIMIT_WINDOW);
            rateLimitService.resetLimit("auth:partner-register:ip:127.0.0.1", 10, AuthService.IP_RATE_LIMIT_WINDOW);
        }
        testEmail = "tourist_" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        testPhone = "+9198" + UUID.randomUUID().toString().replaceAll("[^0-9]", "1").substring(0, 8);
    }

    @Test
    @DisplayName("Complete Tourist Auth Lifecycle: Register, Login, Refresh, and Logout")
    void testTouristAuthLifecycle() throws Exception {
        // 1. Register Tourist
        RegisterRequest registerReq = new RegisterRequest(
                testEmail,
                "Password123!",
                "Anand",
                "Sharma",
                testPhone
        );

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(testEmail))
                .andExpect(jsonPath("$.firstName").value("Anand"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_TOURIST"));

        // 2. Duplicate Registration Rejection
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isUnprocessableEntity());

        // 3. Login
        LoginRequest loginReq = new LoginRequest(testEmail, "Password123!");
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(cookie().exists("refresh_token"))
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().path("refresh_token", "/"))
                .andReturn();

        Cookie refreshCookie = loginResult.getResponse().getCookie("refresh_token");
        assertThat(refreshCookie).isNotNull();
        String rawRefreshToken = refreshCookie.getValue();

        // Verify Refresh Token is hashed in MySQL
        String tokenHash = RefreshTokenService.hashToken(rawRefreshToken);
        Optional<RefreshToken> storedToken = refreshTokenRepository.findByTokenHash(tokenHash);
        assertThat(storedToken).isPresent();
        assertThat(storedToken.get().isRevoked()).isFalse();
        assertThat(storedToken.get().getFamilyId()).isNotEmpty();

        // 4. Token Rotation (/refresh)
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(csrf())
                        .cookie(refreshCookie)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(cookie().exists("refresh_token"))
                .andReturn();

        Cookie rotatedRefreshCookie = refreshResult.getResponse().getCookie("refresh_token");
        assertThat(rotatedRefreshCookie).isNotNull();
        assertThat(rotatedRefreshCookie.getValue()).isNotEqualTo(rawRefreshToken);

        // Verify Old Token is Revoked in DB
        Optional<RefreshToken> oldTokenAfterRotation = refreshTokenRepository.findByTokenHash(tokenHash);
        assertThat(oldTokenAfterRotation).isPresent();
        assertThat(oldTokenAfterRotation.get().isRevoked()).isTrue();

        // 5. Replay Attack Detection: Presenting the already rotated (revoked) token
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(csrf())
                        .cookie(refreshCookie) // presenting the OLD raw token
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        // Entire family must now be revoked
        String newHash = RefreshTokenService.hashToken(rotatedRefreshCookie.getValue());
        Optional<RefreshToken> newTokenAfterReplay = refreshTokenRepository.findByTokenHash(newHash);
        assertThat(newTokenAfterReplay).isPresent();
        assertThat(newTokenAfterReplay.get().isRevoked()).isTrue(); // Family revoked!

        // 6. Logout
        mockMvc.perform(post("/api/v1/auth/logout")
                        .with(csrf())
                        .cookie(rotatedRefreshCookie))
                .andExpect(status().isOk())
                .andExpect(cookie().maxAge("refresh_token", 0))
                .andExpect(cookie().path("refresh_token", "/"));
    }

    @Test
    @DisplayName("Public registration prevents role escalation: Client cannot inject privileged roles")
    void testRoleEscalationPreventionOnRegistration() throws Exception {
        String escalationEmail = "attacker_" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String escalationPhone = "+9198" + UUID.randomUUID().toString().replaceAll("[^0-9]", "1").substring(0, 8);
        String payload = """
                {
                    "email": "%s",
                    "password": "Password123!",
                    "firstName": "Attacker",
                    "lastName": "User",
                    "phone": "%s",
                    "roles": ["ROLE_SUPER_ADMIN", "ROLE_OPERATIONS_ADMIN"]
                }
                """.formatted(escalationEmail, escalationPhone);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_TOURIST"));

        User savedUser = userRepository.findByEmail(escalationEmail).orElseThrow();
        assertThat(savedUser.getRoles()).hasSize(1);
        assertThat(savedUser.getRoles().iterator().next().getName()).isEqualTo("ROLE_TOURIST");
    }

    @Test
    @DisplayName("CSRF validation rejects mutating requests lacking valid CSRF token")
    void testCsrfProtectionEnforcedOnCookieEndpoints() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                testEmail,
                "Password123!",
                "Csrf",
                "Tester",
                testPhone
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        LoginRequest loginReq = new LoginRequest(testEmail, "Password123!");
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();

        Cookie refreshCookie = loginResult.getResponse().getCookie("refresh_token");
        assertThat(refreshCookie).isNotNull();

        // Calling /refresh WITHOUT csrf() token -> must be rejected with 403 Forbidden
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        // Calling /refresh WITH Spring test csrf() helper -> succeeds with 200 OK
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(csrf())
                        .cookie(refreshCookie)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("refresh_token"))
                .andExpect(cookie().path("refresh_token", "/"));
    }

    @Test
    @DisplayName("Logout revokes active refresh token and prevents further token refresh")
    void testLogoutRevokesRefreshToken() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                testEmail,
                "Password123!",
                "Logout",
                "Tester",
                testPhone
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        LoginRequest loginReq = new LoginRequest(testEmail, "Password123!");
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();

        Cookie refreshCookie = loginResult.getResponse().getCookie("refresh_token");
        assertThat(refreshCookie).isNotNull();
        String rawToken = refreshCookie.getValue();

        // Logout
        mockMvc.perform(post("/api/v1/auth/logout")
                        .with(csrf())
                        .cookie(refreshCookie))
                .andExpect(status().isOk())
                .andExpect(cookie().maxAge("refresh_token", 0))
                .andExpect(cookie().path("refresh_token", "/"));

        // Verify token in database is marked revoked
        String tokenHash = RefreshTokenService.hashToken(rawToken);
        Optional<RefreshToken> revokedToken = refreshTokenRepository.findByTokenHash(tokenHash);
        assertThat(revokedToken).isPresent();
        assertThat(revokedToken.get().isRevoked()).isTrue();

        // Attempting to refresh with the logged-out cookie must be rejected with 401
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(csrf())
                        .cookie(refreshCookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Expired and invalid access tokens are strictly rejected by security filter")
    void testExpiredAndInvalidAccessTokensRejected() throws Exception {
        // 1. Completely malformed token
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer invalid.malformed.jwt.token"))
                .andExpect(status().isUnauthorized());

        // 2. Token signed with wrong key / expired
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode("404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970"));
        String expiredJwt = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .claim("userId", 999999L)
                .claim("email", "expired@test.com")
                .claim("roles", List.of("ROLE_TOURIST"))
                .issuedAt(Date.from(Instant.now().minus(2, ChronoUnit.HOURS)))
                .expiration(Date.from(Instant.now().minus(1, ChronoUnit.HOURS)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + expiredJwt))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Password reset tokens: Single-use enforcement and replay rejection")
    void testPasswordResetTokenSingleUseAndExpiryEnforcement() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                testEmail,
                "OldPassword123!",
                "Reset",
                "Tester",
                testPhone
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail(testEmail).orElseThrow();

        // Create an explicit raw token and save it to test the full endpoint
        String rawToken = UUID.randomUUID().toString();
        PasswordResetToken explicitToken = new PasswordResetToken();
        explicitToken.setUser(user);
        explicitToken.setTokenHash(RefreshTokenService.hashToken(rawToken));
        explicitToken.setExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
        explicitToken.setUsed(false);
        passwordResetTokenRepository.save(explicitToken);

        // 1. Reset password with valid token
        ResetPasswordRequest resetReq = new ResetPasswordRequest(rawToken, "NewSecurePassword123!");
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password has been successfully updated"));

        // Verify user can now log in with the new password
        LoginRequest newLoginReq = new LoginRequest(testEmail, "NewSecurePassword123!");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newLoginReq)))
                .andExpect(status().isOk());

        // 2. Token reuse / Replay attack attempt: Using the SAME token a second time must fail!
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetReq)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("Login rejects invalid credentials")
    void testLoginInvalidCredentials() throws Exception {
        LoginRequest badPassword = new LoginRequest("nonexistent@example.com", "WrongPassword123!");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badPassword)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Login rejects locked user accounts")
    void testLockedUserAccountLogin() throws Exception {
        // Register user
        RegisterRequest registerReq = new RegisterRequest(
                testEmail,
                "Password123!",
                "Locked",
                "User",
                null
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        // Lock the user in DB
        User user = userRepository.findByEmail(testEmail).orElseThrow();
        user.setStatus(UserStatus.LOCKED);
        userRepository.save(user);

        // Attempt login
        LoginRequest loginReq = new LoginRequest(testEmail, "Password123!");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("SEC-01: Password change revokes all active refresh tokens for that user")
    void testPasswordChangeRevokesAllActiveRefreshTokens() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                testEmail,
                "OldPassword123!",
                "SecOne",
                "User",
                testPhone
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        // Session 1 login
        LoginRequest loginReq = new LoginRequest(testEmail, "OldPassword123!");
        MvcResult login1 = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();
        Cookie refreshCookie1 = login1.getResponse().getCookie("refresh_token");
        assertThat(refreshCookie1).isNotNull();
        String accessToken = objectMapper.readTree(login1.getResponse().getContentAsString()).get("accessToken").asText();

        // Session 2 login (e.g. from second device)
        MvcResult login2 = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();
        Cookie refreshCookie2 = login2.getResponse().getCookie("refresh_token");
        assertThat(refreshCookie2).isNotNull();

        User user = userRepository.findByEmail(testEmail).orElseThrow();
        List<RefreshToken> activeTokensBefore = refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId());
        assertThat(activeTokensBefore).hasSize(2);

        // Change password successfully
        ChangePasswordRequest changeReq = new ChangePasswordRequest("OldPassword123!", "NewPassword123!");
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .with(csrf())
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(changeReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password updated successfully"));

        // Verify all refresh tokens for user are now revoked in DB
        List<RefreshToken> activeTokensAfter = refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId());
        assertThat(activeTokensAfter).isEmpty();

        // Verify attempting to refresh with session 1 cookie is rejected (401)
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(csrf())
                        .cookie(refreshCookie1)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        // Verify attempting to refresh with session 2 cookie is rejected (401)
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(csrf())
                        .cookie(refreshCookie2)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        // Verify user can log in with new password and receives a valid active refresh token
        LoginRequest newLoginReq = new LoginRequest(testEmail, "NewPassword123!");
        MvcResult newLoginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newLoginReq)))
                .andExpect(status().isOk())
                .andReturn();
        Cookie newRefreshCookie = newLoginResult.getResponse().getCookie("refresh_token");
        assertThat(newRefreshCookie).isNotNull();
        List<RefreshToken> activeTokensNew = refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId());
        assertThat(activeTokensNew).hasSize(1);
    }

    @Test
    @DisplayName("SEC-01: Password reset revokes all active refresh tokens for that user")
    void testPasswordResetRevokesAllActiveRefreshTokens() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                testEmail,
                "OldPassword123!",
                "ResetRevoke",
                "User",
                testPhone
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        // Session 1 login
        LoginRequest loginReq = new LoginRequest(testEmail, "OldPassword123!");
        MvcResult login1 = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();
        Cookie refreshCookie1 = login1.getResponse().getCookie("refresh_token");
        assertThat(refreshCookie1).isNotNull();

        // Session 2 login
        MvcResult login2 = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();
        Cookie refreshCookie2 = login2.getResponse().getCookie("refresh_token");
        assertThat(refreshCookie2).isNotNull();

        User user = userRepository.findByEmail(testEmail).orElseThrow();
        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId())).hasSize(2);

        // Create explicit valid reset token
        String rawResetToken = UUID.randomUUID().toString();
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(RefreshTokenService.hashToken(rawResetToken));
        resetToken.setExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
        resetToken.setUsed(false);
        passwordResetTokenRepository.save(resetToken);

        // Reset password via endpoint
        ResetPasswordRequest resetReq = new ResetPasswordRequest(rawResetToken, "BrandNewPassword123!");
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password has been successfully updated"));

        // Verify all refresh tokens for user are now revoked in DB
        List<RefreshToken> activeTokensAfter = refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId());
        assertThat(activeTokensAfter).isEmpty();

        // Verify attempting to refresh with session 1 cookie is rejected (401)
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(csrf())
                        .cookie(refreshCookie1)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        // Verify attempting to refresh with session 2 cookie is rejected (401)
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(csrf())
                        .cookie(refreshCookie2)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        // Verify user can log in with new password
        LoginRequest newLoginReq = new LoginRequest(testEmail, "BrandNewPassword123!");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newLoginReq)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("SEC-01: Other users' refresh tokens remain valid when one user changes or resets password")
    void testOtherUsersRefreshTokensRemainValidOnPasswordChangeAndReset() throws Exception {
        String emailUserA = "user_a_" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String emailUserB = "user_b_" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";

        // Register user A
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(emailUserA, "PassUserA123!", "Alice", "User", null))))
                .andExpect(status().isCreated());

        // Register user B
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(emailUserB, "PassUserB123!", "Bob", "User", null))))
                .andExpect(status().isCreated());

        // Login user A
        MvcResult loginA = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(emailUserA, "PassUserA123!"))))
                .andExpect(status().isOk())
                .andReturn();
        Cookie cookieA = loginA.getResponse().getCookie("refresh_token");
        String accessTokenA = objectMapper.readTree(loginA.getResponse().getContentAsString()).get("accessToken").asText();

        // Login user B
        MvcResult loginB = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(emailUserB, "PassUserB123!"))))
                .andExpect(status().isOk())
                .andReturn();
        Cookie cookieB = loginB.getResponse().getCookie("refresh_token");

        User userA = userRepository.findByEmail(emailUserA).orElseThrow();
        User userB = userRepository.findByEmail(emailUserB).orElseThrow();

        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedFalse(userA.getId())).hasSize(1);
        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedFalse(userB.getId())).hasSize(1);

        // User A changes password
        ChangePasswordRequest changeReq = new ChangePasswordRequest("PassUserA123!", "NewPassUserA123!");
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .with(csrf())
                        .header("Authorization", "Bearer " + accessTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(changeReq)))
                .andExpect(status().isOk());

        // Verify User A's token is revoked
        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedFalse(userA.getId())).isEmpty();

        // Verify User B's token is NOT revoked and still active
        List<RefreshToken> activeTokensB = refreshTokenRepository.findAllByUserIdAndRevokedFalse(userB.getId());
        assertThat(activeTokensB).hasSize(1);
        assertThat(activeTokensB.get(0).isRevoked()).isFalse();

        // User B can still rotate their token normally
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(csrf())
                        .cookie(cookieB)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    @DisplayName("SEC-01: Failed password changes do not revoke tokens")
    void testFailedPasswordChangeDoesNotRevokeTokens() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                testEmail,
                "CorrectPassword123!",
                "FailChange",
                "User",
                testPhone
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(testEmail, "CorrectPassword123!"))))
                .andExpect(status().isOk())
                .andReturn();
        Cookie refreshCookie = loginResult.getResponse().getCookie("refresh_token");
        String accessToken = objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("accessToken").asText();

        User user = userRepository.findByEmail(testEmail).orElseThrow();
        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId())).hasSize(1);

        // Attempt password change with WRONG current password
        ChangePasswordRequest badReq = new ChangePasswordRequest("WrongOldPassword!", "NewPassword123!");
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .with(csrf())
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badReq)))
                .andExpect(status().isUnauthorized());

        // Verify refresh token is STILL active
        List<RefreshToken> activeTokens = refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId());
        assertThat(activeTokens).hasSize(1);
        assertThat(activeTokens.get(0).isRevoked()).isFalse();

        // Verify refresh still succeeds
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(csrf())
                        .cookie(refreshCookie)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("SEC-01: Invalid or expired reset tokens do not revoke tokens")
    void testInvalidOrExpiredResetTokenDoesNotRevokeTokens() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                testEmail,
                "OriginalPassword123!",
                "InvalidReset",
                "User",
                testPhone
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(testEmail, "OriginalPassword123!"))))
                .andExpect(status().isOk())
                .andReturn();
        Cookie refreshCookie = loginResult.getResponse().getCookie("refresh_token");

        User user = userRepository.findByEmail(testEmail).orElseThrow();
        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId())).hasSize(1);

        // 1. Completely bogus reset token
        ResetPasswordRequest bogusReq = new ResetPasswordRequest("bogus-token-value-does-not-exist", "NewPassword123!");
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bogusReq)))
                .andExpect(status().isUnprocessableEntity());

        // Verify refresh token is STILL active
        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId())).hasSize(1);

        // 2. Expired reset token
        String expiredRawToken = UUID.randomUUID().toString();
        PasswordResetToken expiredToken = new PasswordResetToken();
        expiredToken.setUser(user);
        expiredToken.setTokenHash(RefreshTokenService.hashToken(expiredRawToken));
        expiredToken.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        expiredToken.setUsed(false);
        passwordResetTokenRepository.save(expiredToken);

        ResetPasswordRequest expiredReq = new ResetPasswordRequest(expiredRawToken, "NewPassword123!");
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(expiredReq)))
                .andExpect(status().isUnprocessableEntity());

        // Verify refresh token is STILL active
        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId())).hasSize(1);

        // 3. User can still refresh successfully
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(csrf())
                        .cookie(refreshCookie)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("SEC-01: Repeated password-reset requests do not create inconsistent token states")
    void testRepeatedPasswordResetRequestsDoNotCreateInconsistentTokenStates() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                testEmail,
                "Password123!",
                "Repeated",
                "Reset",
                testPhone
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(testEmail, "Password123!"))))
                .andExpect(status().isOk())
                .andReturn();
        Cookie refreshCookie = loginResult.getResponse().getCookie("refresh_token");

        User user = userRepository.findByEmail(testEmail).orElseThrow();
        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId())).hasSize(1);

        // Request 1: Forgot password
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ForgotPasswordRequest(testEmail))))
                .andExpect(status().isOk());

        List<PasswordResetToken> tokensAfterFirst = passwordResetTokenRepository.findAll();
        assertThat(tokensAfterFirst).hasSize(1);
        PasswordResetToken firstToken = tokensAfterFirst.get(0);
        assertThat(firstToken.isUsed()).isFalse();

        // Request 2: Forgot password again (repeated request)
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ForgotPasswordRequest(testEmail))))
                .andExpect(status().isOk());

        entityManager.clear();

        // Verify first token is marked used, exactly 2 tokens exist in total
        List<PasswordResetToken> tokensAfterSecond = passwordResetTokenRepository.findAll();
        assertThat(tokensAfterSecond).hasSize(2);
        PasswordResetToken oldToken = passwordResetTokenRepository.findById(firstToken.getId()).orElseThrow();
        assertThat(oldToken.isUsed()).isTrue();

        PasswordResetToken latestToken = tokensAfterSecond.stream()
                .filter(t -> !t.getId().equals(firstToken.getId()))
                .findFirst().orElseThrow();
        assertThat(latestToken.isUsed()).isFalse();

        // Refresh token is STILL active prior to actual password reset
        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId())).hasSize(1);

        // Now perform password reset using an explicit token to test the completion
        String finalResetRaw = UUID.randomUUID().toString();
        PasswordResetToken finalToken = new PasswordResetToken();
        finalToken.setUser(user);
        finalToken.setTokenHash(RefreshTokenService.hashToken(finalResetRaw));
        finalToken.setExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
        finalToken.setUsed(false);
        passwordResetTokenRepository.save(finalToken);

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ResetPasswordRequest(finalResetRaw, "FinalNewPassword123!"))))
                .andExpect(status().isOk());

        // Verify refresh token is revoked
        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedFalse(user.getId())).isEmpty();

        // Verify refresh fails
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .with(csrf())
                        .cookie(refreshCookie)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Email Verification Workflow: Token verification, profile update, and single-use enforcement")
    void testEmailVerificationWorkflow() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                testEmail,
                "Password123!",
                "Verify",
                "Tester",
                testPhone
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail(testEmail).orElseThrow();
        List<EmailVerificationToken> tokens = emailVerificationTokenRepository.findAll();
        assertThat(tokens).isNotEmpty();

        // Create an explicit verification token to test /verify-email endpoint deterministically
        String rawToken = UUID.randomUUID().toString();
        EmailVerificationToken explicitToken = new EmailVerificationToken();
        explicitToken.setUser(user);
        explicitToken.setTokenHash(RefreshTokenService.hashToken(rawToken));
        explicitToken.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
        explicitToken.setUsed(false);
        emailVerificationTokenRepository.save(explicitToken);

        // 1. Verify email successfully
        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyEmailRequest(rawToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Email has been successfully verified"));

        // 2. Token is marked used
        EmailVerificationToken updatedToken = emailVerificationTokenRepository.findById(explicitToken.getId()).orElseThrow();
        assertThat(updatedToken.isUsed()).isTrue();

        // 3. Replay fails with 422 Unprocessable Entity (BusinessRuleException)
        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyEmailRequest(rawToken))))
                .andExpect(status().isUnprocessableEntity());

        // 4. Resend verification token generates fresh token
        mockMvc.perform(post("/api/v1/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ResendVerificationRequest(testEmail))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("If an unverified account exists with this email, a verification link has been sent."));
    }

    @Test
    @DisplayName("Password Length & Complexity: Enforces length bounds and character diversity")
    void testPasswordComplexityEnforcement() throws Exception {
        String baseEmail = "complex_" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String basePhone = "+9196" + UUID.randomUUID().toString().replaceAll("[^0-9]", "8").substring(0, 8);

        // 1. Too short (< 8 chars)
        RegisterRequest shortReq = new RegisterRequest(baseEmail, "Pass1!", "First", "Last", basePhone);
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(shortReq)))
                .andExpect(status().isBadRequest());

        // 2. No digits (letters only)
        RegisterRequest noDigitReq = new RegisterRequest(baseEmail, "PasswordOnlyLetters", "First", "Last", basePhone);
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(noDigitReq)))
                .andExpect(status().isBadRequest());

        // 3. Valid password (letters + numbers, >= 8 chars) succeeds
        RegisterRequest validReq = new RegisterRequest(baseEmail, "ValidPass123!", "First", "Last", basePhone);
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isCreated());
    }
}
