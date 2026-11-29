package com.islandride.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.identityaccess.domain.Role;
import com.islandride.identityaccess.domain.RoleType;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.dto.GoogleAuthRequest;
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
import org.springframework.transaction.annotation.Transactional;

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
class GoogleAuthenticationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Role touristRole;

    @BeforeEach
    void setUp() {
        touristRole = roleRepository.findByName(RoleType.ROLE_TOURIST.name()).orElseGet(() -> {
            Role r = new Role();
            r.setName(RoleType.ROLE_TOURIST.name());
            r.setDescription("Tourist Role");
            return roleRepository.save(r);
        });
    }

    @Test
    @DisplayName("Google OAuth auto-provisions new tourist account with valid JWT session")
    void testGoogleLogin_NewUserAutoProvisioning() throws Exception {
        String testEmail = "google_new_" + UUID.randomUUID().toString().substring(0, 8) + "@gmail.com";
        String mockToken = "mock-google-token:" + testEmail + ":Aarav:Sen";

        GoogleAuthRequest req = new GoogleAuthRequest(mockToken, "TOURIST");

        mockMvc.perform(post("/api/v1/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(testEmail))
                .andExpect(jsonPath("$.user.firstName").value("Aarav"))
                .andExpect(jsonPath("$.user.lastName").value("Sen"))
                .andExpect(jsonPath("$.user.roles", hasItem("ROLE_TOURIST")));

        // Verify persisted in database
        User created = userRepository.findByEmail(testEmail).orElseThrow();
        assertThat(created.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(created.getRoles()).extracting(Role::getName).contains("ROLE_TOURIST");
    }

    @Test
    @DisplayName("Google OAuth links to existing password-registered account without creating duplicate")
    void testGoogleLogin_LinksExistingAccount() throws Exception {
        String testEmail = "existing_" + UUID.randomUUID().toString().substring(0, 8) + "@islandride.test";

        User existingUser = new User();
        existingUser.setEmail(testEmail);
        existingUser.setFirstName("Ritu");
        existingUser.setLastName("Varma");
        existingUser.setPasswordHash(passwordEncoder.encode("ExistingPassword@123"));
        existingUser.setStatus(UserStatus.ACTIVE);
        existingUser.addRole(touristRole);
        userRepository.save(existingUser);

        long userCountBefore = userRepository.count();

        // Sign in via Google with same email
        String mockToken = "mock-google-token:" + testEmail + ":Ritu:Varma";
        GoogleAuthRequest req = new GoogleAuthRequest(mockToken, "TOURIST");

        mockMvc.perform(post("/api/v1/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(testEmail));

        // Ensure no duplicate account was created
        long userCountAfter = userRepository.count();
        assertThat(userCountAfter).isEqualTo(userCountBefore);
    }

    @Test
    @DisplayName("Google OAuth rejects locked or suspended account")
    void testGoogleLogin_RejectsLockedAccount() throws Exception {
        String testEmail = "locked_" + UUID.randomUUID().toString().substring(0, 8) + "@islandride.test";

        User lockedUser = new User();
        lockedUser.setEmail(testEmail);
        lockedUser.setFirstName("Locked");
        lockedUser.setLastName("User");
        lockedUser.setPasswordHash(passwordEncoder.encode("LockedPassword@123"));
        lockedUser.setStatus(UserStatus.LOCKED);
        lockedUser.addRole(touristRole);
        userRepository.save(lockedUser);

        String mockToken = "mock-google-token:" + testEmail + ":Locked:User";
        GoogleAuthRequest req = new GoogleAuthRequest(mockToken, "TOURIST");

        mockMvc.perform(post("/api/v1/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Account Inactive or Locked"));
    }

    @Test
    @DisplayName("Google OAuth returns NOT_REGISTERED status when user logs in as partner without business")
    void testGoogleLogin_PartnerModeWithoutBusiness() throws Exception {
        String testEmail = "g_partner_" + UUID.randomUUID().toString().substring(0, 8) + "@gmail.com";
        String mockToken = "mock-google-token:" + testEmail + ":Vikram:Singh";

        GoogleAuthRequest req = new GoogleAuthRequest(mockToken, "PARTNER");

        mockMvc.perform(post("/api/v1/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(testEmail))
                .andExpect(jsonPath("$.user.partnerVerificationStatus").value("NOT_REGISTERED"));
    }

    @Test
    @DisplayName("Google OAuth rejects blank or empty ID token")
    void testGoogleLogin_RejectsEmptyToken() throws Exception {
        GoogleAuthRequest req = new GoogleAuthRequest("", "TOURIST");

        mockMvc.perform(post("/api/v1/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }
}
