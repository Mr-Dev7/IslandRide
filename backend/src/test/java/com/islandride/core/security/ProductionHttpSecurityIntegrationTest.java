package com.islandride.core.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.identityaccess.domain.EmailVerificationToken;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.dto.LoginRequest;
import com.islandride.identityaccess.dto.VerifyEmailRequest;
import com.islandride.identityaccess.repository.EmailVerificationTokenRepository;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.dto.BusinessDto;
import com.islandride.partner.dto.PartnerRegisterRequest;
import com.islandride.partner.repository.BusinessRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@org.springframework.transaction.annotation.Transactional
class ProductionHttpSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Autowired(required = false)
    private RateLimitService rateLimitService;

    @org.junit.jupiter.api.BeforeEach
    void resetRateLimits() {
        if (rateLimitService != null) {
            rateLimitService.resetLimit("auth:partner-register:ip:127.0.0.1", 10, java.time.Duration.ofMinutes(15));
            rateLimitService.resetLimit("auth:login:ip:127.0.0.1", 30, java.time.Duration.ofMinutes(15));
            rateLimitService.resetLimit("auth:register:ip:127.0.0.1", 30, java.time.Duration.ofMinutes(15));
        }
    }

    @Test
    @DisplayName("Security Headers: Responses contain CSP, Permissions-Policy, HSTS, X-Frame-Options, and Referrer-Policy")
    void securityHeadersEnforcedOnResponses() throws Exception {
        mockMvc.perform(get("/actuator/health").secure(true))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Strict-Transport-Security", containsString("max-age=31536000")))
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", containsString("https://checkout.razorpay.com")))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(header().string("Permissions-Policy", containsString("payment=(self \"https://checkout.razorpay.com\")")));
    }

    @Test
    @DisplayName("CORS Policy: Allowed origin succeeds with credentials; disallowed origin is rejected")
    void corsAllowedAndDisallowedOrigins() throws Exception {
        // Allowed origin preflight
        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type,X-Correlation-ID"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("Retry-After")));

        // Disallowed untrusted origin preflight
        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, "https://malicious-phishing-site.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Actuator Telemetry: /actuator/health is UP with no internal leak; sensitive endpoints require ADMIN")
    void actuatorPublicVsRestricted() throws Exception {
        // Public health probe
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(content().string(not(containsString("islandride_db"))))
                .andExpect(content().string(not(containsString("redis_dev_password"))));

        // Sensitive Actuator probe (e.g. /actuator/beans) requires SUPER_ADMIN
        mockMvc.perform(get("/actuator/beans"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Partner Verification Lifecycle: Email verification is independent from business approval")
    void partnerRegistrationEmailVerificationIndependence() throws Exception {
        String testEmail = "partner_" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String testPhone = "+9197" + UUID.randomUUID().toString().replaceAll("[^0-9]", "3").substring(0, 8);

        PartnerRegisterRequest registerReq = new PartnerRegisterRequest(
                testEmail,
                "StrongPass123!",
                "Partner",
                "Vendor",
                testPhone,
                "Andaman Island Rentals Ltd",
                "Andaman Island Rentals",
                "35AABCA1234F1Z5",
                "ABCDE1234F"
        );

        // 1. Register Partner
        String responseContent = mockMvc.perform(post("/api/v1/partners/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        BusinessDto businessDto = objectMapper.readValue(responseContent, BusinessDto.class);
        assertThat(businessDto.verificationStatus()).isEqualTo(VerificationStatus.DRAFT.name());

        User partnerUser = userRepository.findByEmail(testEmail).orElseThrow();
        Business business = businessRepository.findByOwnerUserId(partnerUser.getId()).orElseThrow();

        // 2. Business verification status must be DRAFT (not approved)
        assertThat(business.getVerificationStatus()).isEqualTo(VerificationStatus.DRAFT);

        // 3. Simulate pending verification state on partner user
        partnerUser.setStatus(UserStatus.PENDING_VERIFICATION);
        userRepository.saveAndFlush(partnerUser);

        // 4. Unverified partner login attempt must be rejected with 401/DisabledException
        LoginRequest loginReq = new LoginRequest(testEmail, "StrongPass123!");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(containsString("pending verification")));

        // 5. Generate and execute email verification for partner
        String rawToken = UUID.randomUUID().toString();
        EmailVerificationToken token = new EmailVerificationToken();
        token.setUser(partnerUser);
        token.setTokenHash(RefreshTokenService.hashToken(rawToken));
        token.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
        token.setUsed(false);
        emailVerificationTokenRepository.save(token);

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyEmailRequest(rawToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Email has been successfully verified"));

        // 6. User status is now ACTIVE, but Business status is STILL DRAFT (strictly independent)
        User updatedUser = userRepository.findById(partnerUser.getId()).orElseThrow();
        Business updatedBusiness = businessRepository.findById(business.getId()).orElseThrow();

        assertThat(updatedUser.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(updatedBusiness.getVerificationStatus()).isEqualTo(VerificationStatus.DRAFT);

        // 7. Verified partner can now authenticate successfully
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(cookie().exists("refresh_token"))
                .andExpect(cookie().httpOnly("refresh_token", true));
    }
}

