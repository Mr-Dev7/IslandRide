package com.islandride.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.core.security.JwtTokenProvider;
import com.islandride.core.security.UserPrincipal;
import com.islandride.identityaccess.domain.Role;
import com.islandride.identityaccess.domain.RoleType;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.dto.AdminLoginRequest;
import com.islandride.identityaccess.dto.GoogleAuthRequest;
import com.islandride.identityaccess.dto.LoginRequest;
import com.islandride.identityaccess.repository.RoleRepository;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.PartnerStaff;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.dto.PartnerApplyRequest;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.PartnerStaffRepository;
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

import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class MultiPortalAuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private PartnerStaffRepository partnerStaffRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private User touristUser;
    private User partnerOwnerUser;
    private Business partnerBusiness;
    private User adminUser;

    private String rawPassword = "Password123!";

    @BeforeEach
    void setUp() {
        String token = UUID.randomUUID().toString().substring(0, 8);

        // 1. Tourist User
        touristUser = new User();
        touristUser.setEmail("tourist_" + token + "@islandride.test");
        touristUser.setPasswordHash(passwordEncoder.encode(rawPassword));
        touristUser.setFirstName("Rohan");
        touristUser.setLastName("Verma");
        touristUser.setPhone("+919811" + token.substring(0, 6));
        touristUser.setStatus(UserStatus.ACTIVE);
        touristUser.addRole(roleRepository.findByName(RoleType.ROLE_TOURIST.name()).orElseThrow());
        touristUser = userRepository.save(touristUser);

        // 2. Partner Owner User
        partnerOwnerUser = new User();
        partnerOwnerUser.setEmail("partner_" + token + "@islandride.test");
        partnerOwnerUser.setPasswordHash(passwordEncoder.encode(rawPassword));
        partnerOwnerUser.setFirstName("Vijay");
        partnerOwnerUser.setLastName("Kumar");
        partnerOwnerUser.setPhone("+919822" + token.substring(0, 6));
        partnerOwnerUser.setStatus(UserStatus.ACTIVE);
        partnerOwnerUser.addRole(roleRepository.findByName(RoleType.ROLE_PARTNER_OWNER.name()).orElseThrow());
        partnerOwnerUser = userRepository.save(partnerOwnerUser);

        // Partner Business
        partnerBusiness = new Business();
        partnerBusiness.setOwnerUser(partnerOwnerUser);
        partnerBusiness.setTradeName("Andaman Waves Rentals");
        partnerBusiness.setLegalName("Andaman Waves Rentals Pvt Ltd");
        partnerBusiness.setGstin("35AAAAA0000A1Z5");
        partnerBusiness.setPanNumber("AAAAA0000A");
        partnerBusiness.setVerificationStatus(VerificationStatus.APPROVED);
        partnerBusiness = businessRepository.save(partnerBusiness);

        PartnerStaff staff = new PartnerStaff();
        staff.setBusiness(partnerBusiness);
        staff.setUser(partnerOwnerUser);
        staff.setRoleInBusiness("OWNER");
        staff.setActive(true);
        partnerStaffRepository.save(staff);

        // 3. Super Admin User
        adminUser = new User();
        adminUser.setEmail("admin_" + token + "@islandride.test");
        adminUser.setPasswordHash(passwordEncoder.encode(rawPassword));
        adminUser.setFirstName("Admin");
        adminUser.setLastName("Super");
        adminUser.setPhone("+919833" + token.substring(0, 6));
        adminUser.setStatus(UserStatus.ACTIVE);
        adminUser.addRole(roleRepository.findByName(RoleType.ROLE_SUPER_ADMIN.name()).orElseThrow());
        adminUser = userRepository.save(adminUser);
    }

    @Test
    @DisplayName("Public login with mode=TOURIST succeeds for tourist user")
    void testTouristPublicLogin_Success() throws Exception {
        LoginRequest req = new LoginRequest(touristUser.getEmail(), rawPassword, "TOURIST");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(touristUser.getEmail()))
                .andExpect(jsonPath("$.user.roles", hasItem("ROLE_TOURIST")));
    }

    @Test
    @DisplayName("Public login with mode=PARTNER succeeds for partner owner and returns business info")
    void testPartnerPublicLogin_Success() throws Exception {
        LoginRequest req = new LoginRequest(partnerOwnerUser.getEmail(), rawPassword, "PARTNER");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(partnerOwnerUser.getEmail()))
                .andExpect(jsonPath("$.user.roles", hasItem("ROLE_PARTNER_OWNER")))
                .andExpect(jsonPath("$.user.businessId").value(partnerBusiness.getId()))
                .andExpect(jsonPath("$.user.partnerVerificationStatus").value("APPROVED"));
    }

    @Test
    @DisplayName("Public login with mode=PARTNER rejects tourist who is not registered as a partner")
    void testPartnerLogin_RejectsTouristWithoutPartnerAccount() throws Exception {
        LoginRequest req = new LoginRequest(touristUser.getEmail(), rawPassword, "PARTNER");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail", containsString("not registered as a partner business")));
    }

    @Test
    @DisplayName("Public login rejects Admin credentials to enforce admin portal isolation")
    void testPublicLogin_RejectsAdminCredentials() throws Exception {
        LoginRequest req = new LoginRequest(adminUser.getEmail(), rawPassword, "TOURIST");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail", containsString("admin.islandride.in")));
    }

    @Test
    @DisplayName("Dedicated Admin Login endpoint succeeds for admin credentials")
    void testAdminDedicatedLogin_Success() throws Exception {
        AdminLoginRequest req = new AdminLoginRequest(adminUser.getEmail(), rawPassword);

        mockMvc.perform(post("/api/v1/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(adminUser.getEmail()))
                .andExpect(jsonPath("$.user.roles", hasItem("ROLE_SUPER_ADMIN")));
    }

    @Test
    @DisplayName("Dedicated Admin Login endpoint rejects non-admin users")
    void testAdminDedicatedLogin_RejectsTourist() throws Exception {
        AdminLoginRequest req = new AdminLoginRequest(touristUser.getEmail(), rawPassword);

        mockMvc.perform(post("/api/v1/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail", containsString("Administrative access required")));
    }

    @Test
    @DisplayName("Google OAuth login with mock tourist token auto-provisions new tourist")
    void testGoogleLogin_TouristAutoProvisioning() throws Exception {
        String googleEmail = "g_tourist_" + UUID.randomUUID().toString().substring(0, 6) + "@gmail.com";
        String mockToken = "mock-google-token:" + googleEmail + ":Pooja:Hegde";

        GoogleAuthRequest req = new GoogleAuthRequest(mockToken, "TOURIST");

        mockMvc.perform(post("/api/v1/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(googleEmail))
                .andExpect(jsonPath("$.user.roles", hasItem("ROLE_TOURIST")));
    }

    @Test
    @DisplayName("Existing authenticated tourist applies to become partner without duplicate email conflicts")
    void testTouristApplyPartner_UnifiedIdentity() throws Exception {
        UserPrincipal principal = UserPrincipal.create(touristUser, null);
        String touristJwt = jwtTokenProvider.generateAccessToken(principal);

        PartnerApplyRequest applyReq = new PartnerApplyRequest(
                "Rohan Island Rentals Pvt Ltd",
                "Rohan Rides Havelock",
                "35BBBBB1111B1Z2",
                "BBBBB1111B",
                "+919811223344"
        );

        mockMvc.perform(post("/api/v1/partners/apply")
                        .with(csrf())
                        .header("Authorization", "Bearer " + touristJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.legalName").value("Rohan Island Rentals Pvt Ltd"))
                .andExpect(jsonPath("$.verificationStatus").value("DRAFT"));

        // User now has ROLE_PARTNER_OWNER added to their existing account
        User updated = userRepository.findById(touristUser.getId()).orElseThrow();
        boolean hasPartnerRole = updated.getRoles().stream().anyMatch(r -> r.getName().equals(RoleType.ROLE_PARTNER_OWNER.name()));
        boolean hasTouristRole = updated.getRoles().stream().anyMatch(r -> r.getName().equals(RoleType.ROLE_TOURIST.name()));
        assertThat(hasPartnerRole).isTrue();
        assertThat(hasTouristRole).isTrue();

        // Tourist can now log in with mode=PARTNER
        LoginRequest partnerLoginReq = new LoginRequest(touristUser.getEmail(), rawPassword, "PARTNER");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(partnerLoginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.roles", hasItem("ROLE_PARTNER_OWNER")))
                .andExpect(jsonPath("$.user.partnerVerificationStatus").value("DRAFT"));
    }
}

