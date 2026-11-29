package com.islandride.administration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.administration.domain.PartnerVerificationCase;
import com.islandride.administration.dto.AdminSubadminDtos;
import com.islandride.administration.dto.AdminVerificationDtos;
import com.islandride.administration.repository.PartnerVerificationCaseRepository;
import com.islandride.administration.service.AdminSubadminService;
import com.islandride.administration.service.AdminVerificationService;
import com.islandride.core.security.UserPrincipal;
import com.islandride.geography.domain.Island;
import com.islandride.geography.repository.IslandRepository;
import com.islandride.identityaccess.domain.Role;
import com.islandride.identityaccess.domain.RoleType;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.repository.RoleRepository;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.repository.BusinessRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
@TestPropertySource(properties = "islandride.storage.local-root=target/test-storage")
class AdminSubadminAndVerificationIntegrationTest {

    @Autowired
    private AdminSubadminService subadminService;

    @Autowired
    private AdminVerificationService verificationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private IslandRepository islandRepository;

    @Autowired
    private PartnerVerificationCaseRepository verificationCaseRepository;

    private UserPrincipal superAdminPrincipal;
    private UserPrincipal operationsAdminPrincipal;
    private Business testBusiness;

    @BeforeEach
    void setUp() {
        Role superAdminRole = roleRepository.findByName(RoleType.ROLE_SUPER_ADMIN.name()).orElse(null);
        Role opsAdminRole = roleRepository.findByName(RoleType.ROLE_OPERATIONS_ADMIN.name()).orElse(null);

        User superAdminUser = new User();
        superAdminUser.setEmail("superadmin_" + UUID.randomUUID() + "@islandride.in");
        superAdminUser.setFirstName("Super");
        superAdminUser.setLastName("Admin");
        superAdminUser.setStatus(UserStatus.ACTIVE);
        superAdminUser.setPasswordHash("hashed_pass");
        if (superAdminRole != null) superAdminUser.getRoles().add(superAdminRole);
        superAdminUser = userRepository.save(superAdminUser);
        superAdminPrincipal = UserPrincipal.create(superAdminUser, null);

        User opsUser = new User();
        opsUser.setEmail("opsadmin_" + UUID.randomUUID() + "@islandride.in");
        opsUser.setFirstName("Ops");
        opsUser.setLastName("User");
        opsUser.setStatus(UserStatus.ACTIVE);
        opsUser.setPasswordHash("hashed_pass");
        if (opsAdminRole != null) opsUser.getRoles().add(opsAdminRole);
        opsUser = userRepository.save(opsUser);

        operationsAdminPrincipal = UserPrincipal.create(opsUser, null);

        Island island = islandRepository.findByCode("PORT_BLAIR")
                .orElseGet(() -> islandRepository.findAll().stream().findFirst().orElseThrow());
        testBusiness = new Business();
        testBusiness.setLegalName("Test Partner KYC Enterprise");
        testBusiness.setTradeName("Test KYC Fleet");
        testBusiness.setOwnerUser(opsUser);
        testBusiness.setPrimaryIsland(island);
        testBusiness.setVerificationStatus(VerificationStatus.UNDER_REVIEW);
        testBusiness = businessRepository.save(testBusiness);
    }

    @Test
    void testSuperAdminCanProvisionSubadminWithPermissions() {
        AdminSubadminDtos.CreateSubadminRequest req = new AdminSubadminDtos.CreateSubadminRequest(
                "ops.staff_" + UUID.randomUUID() + "@islandride.in",
                "StrongPass@123",
                "Amit Sharma",
                "+919876541111",
                "OPERATIONS_ADMIN",
                List.of("KYC_DOCUMENT_VERIFICATION", "VEHICLE_DRIVER_VERIFICATION", "BOOKING_OPERATIONS")
        );

        AdminSubadminDtos.SubadminUserDto created = subadminService.createSubadmin(req, superAdminPrincipal);

        assertThat(created).isNotNull();
        assertThat(created.email()).isEqualTo(req.email().toLowerCase());
        assertThat(created.permissions()).containsExactlyInAnyOrder("KYC_DOCUMENT_VERIFICATION", "VEHICLE_DRIVER_VERIFICATION", "BOOKING_OPERATIONS");
        assertThat(created.role()).isEqualTo("ROLE_OPERATIONS_ADMIN");
    }

    @Test
    void testNonSuperAdminCannotProvisionSubadmins() {
        AdminSubadminDtos.CreateSubadminRequest req = new AdminSubadminDtos.CreateSubadminRequest(
                "unauth.staff_" + UUID.randomUUID() + "@islandride.in",
                "StrongPass@123",
                "Unauthorized User",
                null,
                "OPERATIONS_ADMIN",
                List.of("KYC_DOCUMENT_VERIFICATION")
        );

        assertThatThrownBy(() -> subadminService.createSubadmin(req, operationsAdminPrincipal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Only Super Admin can manage subadmin administrators");
    }

    @Test
    void testPartnerVerificationCaseReviewUpdatesComplianceStatus() {
        PartnerVerificationCase vCase = new PartnerVerificationCase();
        vCase.setBusiness(testBusiness);
        vCase.setTargetEntityType("BUSINESS");
        vCase.setTargetEntityId(testBusiness.getId());
        vCase.setTargetEntityName(testBusiness.getLegalName());
        vCase.setVerificationType("BUSINESS_IDENTITY");
        vCase.setStatus("PENDING");
        vCase = verificationCaseRepository.save(vCase);

        AdminVerificationDtos.ReviewVerificationCaseRequest reviewReq = new AdminVerificationDtos.ReviewVerificationCaseRequest(
                "APPROVED",
                "Trade license and GSTIN verified against official registry.",
                "GOV-VERIF-REF-99882"
        );

        AdminVerificationDtos.VerificationCaseDto reviewed = verificationService.reviewCase(
                vCase.getPublicId(), reviewReq, superAdminPrincipal
        );

        assertThat(reviewed).isNotNull();
        assertThat(reviewed.status()).isEqualTo("APPROVED");
        assertThat(reviewed.reviewerNotes()).contains("verified against official registry");

        // Verify target business status was updated to APPROVED
        Business updatedBusiness = businessRepository.findById(testBusiness.getId()).orElseThrow();
        assertThat(updatedBusiness.getVerificationStatus()).isEqualTo(VerificationStatus.APPROVED);
    }
}
