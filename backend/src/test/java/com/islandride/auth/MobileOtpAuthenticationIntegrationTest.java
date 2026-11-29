package com.islandride.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.core.security.RateLimitService;
import com.islandride.identityaccess.domain.Role;
import com.islandride.identityaccess.domain.RoleType;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.dto.LoginRequest;
import com.islandride.identityaccess.dto.SendOtpRequest;
import com.islandride.identityaccess.dto.VerifyOtpRequest;
import com.islandride.identityaccess.repository.MobileOtpRepository;
import com.islandride.identityaccess.repository.RoleRepository;
import com.islandride.identityaccess.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class MobileOtpAuthenticationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private MobileOtpRepository mobileOtpRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        rateLimitService.resetLimit("auth:otp:ip:127.0.0.1", 15, Duration.ofMinutes(15));
        rateLimitService.resetLimit("auth:otp:ip:unknown", 15, Duration.ofMinutes(15));
        rateLimitService.resetLimit("auth:otp-verify:ip:127.0.0.1", 30, Duration.ofMinutes(15));
        rateLimitService.resetLimit("auth:otp-verify:ip:unknown", 30, Duration.ofMinutes(15));

        roleRepository.findByName(RoleType.ROLE_TOURIST.name()).orElseGet(() -> {
            Role r = new Role();
            r.setName(RoleType.ROLE_TOURIST.name());
            r.setDescription("Tourist Role");
            return roleRepository.save(r);
        });
    }

    @Test
    @DisplayName("Send OTP successfully generates 6-digit code and enforces cooldown")
    void sendOtp_successful_andEnforcesCooldown() throws Exception {
        String testMobile = "9876543210";

        // 1. Send OTP first time
        SendOtpRequest req = new SendOtpRequest(testMobile, "+91");
        MvcResult result = mockMvc.perform(post("/api/v1/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cooldownSeconds").value(60))
                .andExpect(jsonPath("$.devOtp").isNotEmpty())
                .andReturn();

        // 2. Immediately sending again within 60s cooldown must fail with HTTP 422
        mockMvc.perform(post("/api/v1/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("Please wait")));
    }

    @Test
    @DisplayName("Verify OTP with incorrect code fails and decrements attempts counter")
    void verifyOtp_wrongCode_decrementsAttempts() throws Exception {
        String testMobile = "9876543211";

        // 1. Send OTP
        SendOtpRequest sendReq = new SendOtpRequest(testMobile, "+91");
        mockMvc.perform(post("/api/v1/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sendReq)))
                .andExpect(status().isOk());

        // 2. Verify with wrong code
        VerifyOtpRequest wrongVerifyReq = new VerifyOtpRequest(testMobile, "000000", "+91", "TOURIST");
        mockMvc.perform(post("/api/v1/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongVerifyReq)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail", containsString("attempt(s) remaining")));
    }

    @Test
    @DisplayName("Verify OTP with correct code successfully logs in and creates Tourist account")
    void verifyOtp_correctCode_provisionsTouristAndIssuesTokens() throws Exception {
        String testMobile = "9876543212";

        // 1. Send OTP
        SendOtpRequest sendReq = new SendOtpRequest(testMobile, "+91");
        MvcResult sendResult = mockMvc.perform(post("/api/v1/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sendReq)))
                .andExpect(status().isOk())
                .andReturn();

        String responseJson = sendResult.getResponse().getContentAsString();
        String devOtp = objectMapper.readTree(responseJson).get("devOtp").asText();
        assertThat(devOtp).hasSize(6);

        // 2. Verify OTP with correct code
        VerifyOtpRequest verifyReq = new VerifyOtpRequest(testMobile, devOtp, "+91", "TOURIST");
        mockMvc.perform(post("/api/v1/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.phone", containsString(testMobile)))
                .andExpect(jsonPath("$.user.roles", hasItem("ROLE_TOURIST")));

        // 3. Verify user exists in database
        assertThat(userRepository.findByPhoneDigits(testMobile, "+91 " + testMobile)).isNotEmpty();
    }

    @Test
    @DisplayName("User can authenticate using Mobile Number + Password in addition to Email")
    void loginWithMobileNumberAndPassword_succeeds() throws Exception {
        String testEmail = "testuser.phone." + UUID.randomUUID() + "@example.com";
        String mobile = "9822254321";
        String password = "Password123!";

        User user = new User();
        user.setEmail(testEmail);
        user.setPhone("+91 " + mobile);
        user.setFirstName("Arjun");
        user.setLastName("Mehta");
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setStatus(UserStatus.ACTIVE);
        user.addRole(roleRepository.findByName(RoleType.ROLE_TOURIST.name()).orElseThrow());
        userRepository.saveAndFlush(user);

        // Test logging in using the 10-digit mobile number directly as login identifier
        LoginRequest loginByPhone = new LoginRequest(mobile, password);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginByPhone)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(testEmail));
    }
}
