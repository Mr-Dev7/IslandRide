package com.islandride.core.storage;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.core.security.JwtTokenProvider;
import com.islandride.core.security.UserPrincipal;
import com.islandride.identityaccess.domain.Role;
import com.islandride.identityaccess.domain.RoleType;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.repository.RoleRepository;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.PartnerStaff;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.repository.BusinessDocumentRepository;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.PartnerStaffRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class SecureMediaAccessIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private BusinessDocumentRepository businessDocumentRepository;

    @Autowired
    private PartnerStaffRepository partnerStaffRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private EntityManager entityManager;

    private final List<Long> businessesToClean = new CopyOnWriteArrayList<>();
    private final List<Long> usersToClean = new CopyOnWriteArrayList<>();

    @AfterEach
    void tearDown() {
        new TransactionTemplate(transactionManager).executeWithoutResult(s -> {
            for (Long bid : businessesToClean) {
                entityManager.createQuery("DELETE FROM BusinessDocument bd WHERE bd.business.id = :bid")
                        .setParameter("bid", bid).executeUpdate();
                entityManager.createQuery("DELETE FROM PartnerStaff ps WHERE ps.business.id = :bid")
                        .setParameter("bid", bid).executeUpdate();
                entityManager.createQuery("DELETE FROM Business b WHERE b.id = :bid")
                        .setParameter("bid", bid).executeUpdate();
            }
            for (Long uid : usersToClean) {
                entityManager.createQuery("DELETE FROM User u WHERE u.id = :uid")
                        .setParameter("uid", uid).executeUpdate();
            }
        });
        businessesToClean.clear();
        usersToClean.clear();
    }

    private User createTestUser(String prefix, RoleType roleType) {
        Role role = roleRepository.findByName(roleType.name()).orElseThrow();
        User u = new User();
        u.setEmail((prefix + "_" + UUID.randomUUID() + "@islandride.test").toLowerCase(Locale.ROOT));
        u.setPasswordHash(passwordEncoder.encode("Password123!"));
        u.setFirstName("Secure");
        u.setLastName("User");
        u.setPhone("+9197" + String.format("%08d", Math.abs(UUID.randomUUID().hashCode()) % 100000000));
        u.setStatus(UserStatus.ACTIVE);
        u.addRole(role);
        User saved = userRepository.save(u);
        usersToClean.add(saved.getId());
        return saved;
    }

    private String tokenFor(User u, Long businessId) {
        UserPrincipal principal = UserPrincipal.create(u, businessId);
        return jwtTokenProvider.generateAccessToken(principal);
    }

    private Business createTestBusiness(User owner, String tradeName, VerificationStatus status) {
        Business biz = new Business();
        biz.setOwnerUser(owner);
        biz.setTradeName(tradeName);
        biz.setLegalName(tradeName + " Legal Entity");
        biz.setGstin("35AABCA1234F1Z0");
        biz.setPanNumber("AABCA1234F");
        biz.setVerificationStatus(status);
        biz = businessRepository.save(biz);
        businessesToClean.add(biz.getId());

        PartnerStaff ownerStaff = new PartnerStaff();
        ownerStaff.setBusiness(biz);
        ownerStaff.setUser(owner);
        ownerStaff.setRoleInBusiness("OWNER");
        ownerStaff.setActive(true);
        ownerStaff.setCanRecordHandover(true);
        ownerStaff.setCanCollectOfflinePayments(true);
        ownerStaff.setCanMarkNoShow(true);
        partnerStaffRepository.save(ownerStaff);

        return biz;
    }

    @Test
    @DisplayName("Admin security status endpoint requires admin role; forbidden to customer")
    void adminSecurityStatusAccessControl() throws Exception {
        User customer = createTestUser("cust_sec", RoleType.ROLE_TOURIST);
        String customerToken = tokenFor(customer, null);

        User admin = createTestUser("admin_sec", RoleType.ROLE_SUPER_ADMIN);
        String adminToken = tokenFor(admin, null);

        // Unauthenticated -> 401
        mockMvc.perform(get("/api/v1/admin/security/scans/status"))
                .andExpect(status().isUnauthorized());

        // Customer -> 403
        mockMvc.perform(get("/api/v1/admin/security/scans/status")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // Admin -> 200 OK
        mockMvc.perform(get("/api/v1/admin/security/scans/status")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scannerName").exists())
                .andExpect(jsonPath("$.storageProvider").value("LOCAL"));
    }

    @Test
    @DisplayName("Admin can view security scan logs")
    void adminCanViewScanLogs() throws Exception {
        User admin = createTestUser("admin_logs", RoleType.ROLE_SUPER_ADMIN);
        String adminToken = tokenFor(admin, null);

        mockMvc.perform(get("/api/v1/admin/security/scans/logs")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @DisplayName("Partner document upload triggers security scan and enforces tenant download isolation")
    void partnerDocumentUploadScanAndTenantIsolation() throws Exception {
        User partner1 = createTestUser("part1_sec", RoleType.ROLE_PARTNER_OWNER);
        Business biz1 = createTestBusiness(partner1, "Fleet One", VerificationStatus.APPROVED);
        String token1 = tokenFor(partner1, biz1.getId());

        User partner2 = createTestUser("part2_sec", RoleType.ROLE_PARTNER_OWNER);
        Business biz2 = createTestBusiness(partner2, "Fleet Two", VerificationStatus.APPROVED);
        String token2 = tokenFor(partner2, biz2.getId());

        User customer = createTestUser("cust_doc", RoleType.ROLE_TOURIST);
        String customerToken = tokenFor(customer, null);

        // Upload clean document by Partner 1
        MockMultipartFile docFile = new MockMultipartFile(
                "file",
                "trade_license.pdf",
                "application/pdf",
                "%PDF-1.4\n%clean test document content\n%%EOF".getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );

        String responseJson = mockMvc.perform(multipart("/api/v1/partners/documents")
                        .file(docFile)
                        .param("documentType", "TRADE_LICENSE")
                        .param("documentNumber", "TL/2026/001")
                        .with(csrf())
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scanStatus").value("CLEAN"))
                .andReturn().getResponse().getContentAsString();

        ObjectMapper mapper = new ObjectMapper();
        String docPublicId = mapper.readTree(responseJson).get("publicId").asText();

        // 1. Partner 1 (owner) can download
        mockMvc.perform(get("/api/v1/partners/documents/" + docPublicId + "/download")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk());

        // 2. Partner 2 (different business) CANNOT download (tenant isolation) -> 404
        mockMvc.perform(get("/api/v1/partners/documents/" + docPublicId + "/download")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());

        // 3. Customer CANNOT download private business document -> 403
        mockMvc.perform(get("/api/v1/partners/documents/" + docPublicId + "/download")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }
}
