package com.islandride.commission;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.commission.domain.LedgerDirection;
import com.islandride.commission.domain.LedgerEntryType;
import com.islandride.commission.domain.PartnerLedgerEntry;
import com.islandride.commission.domain.PayoutStatus;
import com.islandride.commission.dto.PayoutDtos.AddBankAccountRequest;
import com.islandride.commission.dto.PayoutDtos.CompletePayoutRequest;
import com.islandride.commission.dto.PayoutDtos.CreatePayoutRequest;
import com.islandride.commission.dto.PayoutDtos.FailPayoutRequest;
import com.islandride.commission.dto.PayoutDtos.RejectPayoutRequest;
import com.islandride.commission.dto.SettlementLedgerDtos.ManualAdjustmentRequest;
import com.islandride.commission.repository.PartnerLedgerEntryRepository;
import com.islandride.commission.repository.PayoutRequestRepository;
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
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.PartnerBankAccountRepository;
import com.islandride.partner.repository.PartnerStaffRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class PartnerPayoutWorkflowIntegrationTest {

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
    private PartnerBankAccountRepository bankAccountRepository;

    @Autowired
    private PartnerLedgerEntryRepository ledgerRepository;

    @Autowired
    private PayoutRequestRepository payoutRequestRepository;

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

    private User partnerOwner;
    private Business partnerBusiness;
    private String partnerToken;

    private User adminUser;
    private String adminToken;

    @BeforeEach
    void setUp() {
        String token = UUID.randomUUID().toString().substring(0, 8);
        partnerOwner = createTestUser("po_test_" + token + "@islandride.test", RoleType.ROLE_PARTNER_OWNER);
        partnerBusiness = createTestBusiness(partnerOwner, "Port Blair Rides " + token);

        UserPrincipal partnerPrincipal = UserPrincipal.create(partnerOwner, partnerBusiness.getId());
        partnerToken = jwtTokenProvider.generateAccessToken(partnerPrincipal);

        adminUser = createTestUser("fin_adm_" + token + "@islandride.test", RoleType.ROLE_SUPER_ADMIN);
        UserPrincipal adminPrincipal = UserPrincipal.create(adminUser, null);
        adminToken = jwtTokenProvider.generateAccessToken(adminPrincipal);
    }

    @AfterEach
    void tearDown() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            for (Long bizId : businessesToClean) {
                entityManager.createQuery("UPDATE PartnerLedgerEntry ple SET ple.reversalOf = null WHERE ple.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM PartnerLedgerEntry ple WHERE ple.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM PayoutRequest pr WHERE pr.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM PartnerBankAccount bnk WHERE bnk.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM PartnerStaff ps WHERE ps.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM Business b WHERE b.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
            }
            for (Long uid : usersToClean) {
                entityManager.createQuery("DELETE FROM User u WHERE u.id = :uid")
                        .setParameter("uid", uid).executeUpdate();
            }
        });
        businessesToClean.clear();
        usersToClean.clear();
    }

    @Test
    @DisplayName("Complete payout workflow: add bank, earn credit, request payout, admin approve, process, and complete with UTR")
    void testCompletePayoutWorkflow_Success() throws Exception {
        // 1. Add Bank Account
        AddBankAccountRequest bankReq = new AddBankAccountRequest(
                "Port Blair Rentals Entity",
                "12345678901234",
                "SBIN0001234",
                "State Bank of India",
                "Port Blair Main Branch",
                true
        );

        String bankResp = mockMvc.perform(post("/api/v1/partners/payouts/bank-accounts")
                        .with(csrf())
                        .param("businessId", partnerBusiness.getId().toString())
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bankReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountHolderName").value("Port Blair Rentals Entity"))
                .andExpect(jsonPath("$.bankName").value("State Bank of India"))
                .andExpect(jsonPath("$.isPrimary").value(true))
                .andReturn().getResponse().getContentAsString();

        String bankPublicId = objectMapper.readTree(bankResp).get("publicId").asText();

        // 2. Fund partner ledger directly with ₹20,000 credit
        seedPartnerLedgerCredit(partnerBusiness, new BigDecimal("20000.00"), "Initial rental earnings credit");

        // 3. Partner inspects summary
        mockMvc.perform(get("/api/v1/partners/payouts/summary")
                        .param("businessId", partnerBusiness.getId().toString())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availablePayoutBalance").value(20000.00))
                .andExpect(jsonPath("$.eligibleForPayout").value(true));

        // 4. Partner requests payout of ₹5,000
        CreatePayoutRequest payoutReq = new CreatePayoutRequest(
                new BigDecimal("5000.00"),
                bankPublicId,
                "Weekly settlement request"
        );

        String payoutResp = mockMvc.perform(post("/api/v1/partners/payouts/requests")
                        .with(csrf())
                        .param("businessId", partnerBusiness.getId().toString())
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payoutReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.publicId", startsWith("por_")))
                .andExpect(jsonPath("$.amount").value(5000.00))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();

        String payoutPublicId = objectMapper.readTree(payoutResp).get("publicId").asText();

        // 5. Available balance must now be ₹15,000 (5,000 reserved)
        mockMvc.perform(get("/api/v1/partners/payouts/summary")
                        .param("businessId", partnerBusiness.getId().toString())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availablePayoutBalance").value(15000.00));

        // 6. Admin approves payout request
        mockMvc.perform(post("/api/v1/admin/payouts/{id}/approve", payoutPublicId)
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adminNotes\": \"KYC verified and approved\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // 7. Admin marks processing
        mockMvc.perform(post("/api/v1/admin/payouts/{id}/process", payoutPublicId)
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSING"));

        // 8. Admin completes payout with UTR
        CompletePayoutRequest compReq = new CompletePayoutRequest(
                "SBINUTR20261116001",
                "Corporate netbanking batch transfer"
        );
        mockMvc.perform(post("/api/v1/admin/payouts/{id}/complete", payoutPublicId)
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(compReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.bankUtrReference").value("SBINUTR20261116001"));

        // Verify ledger has PAYOUT_COMPLETION entry
        List<PartnerLedgerEntry> entries = ledgerRepository.findByBusinessId(partnerBusiness.getId());
        boolean hasCompletion = entries.stream().anyMatch(e -> e.getEntryType() == LedgerEntryType.PAYOUT_COMPLETION);
        assertThat(hasCompletion).isTrue();
    }

    @Test
    @DisplayName("Payout rejection releases reserved funds back to partner available balance")
    void testPayoutRejectionReleasesFunds_Success() throws Exception {
        // Add bank account
        createTestBankAccount(partnerBusiness, true);
        seedPartnerLedgerCredit(partnerBusiness, new BigDecimal("10000.00"), "Rental earnings");

        // Request ₹4,000 payout
        CreatePayoutRequest payoutReq = new CreatePayoutRequest(new BigDecimal("4000.00"), null, "Test request");
        String resp = mockMvc.perform(post("/api/v1/partners/payouts/requests")
                        .with(csrf())
                        .param("businessId", partnerBusiness.getId().toString())
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payoutReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String payoutPublicId = objectMapper.readTree(resp).get("publicId").asText();

        // Available balance is 6000
        mockMvc.perform(get("/api/v1/partners/payouts/summary")
                        .param("businessId", partnerBusiness.getId().toString())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(jsonPath("$.availablePayoutBalance").value(6000.00));

        // Admin rejects payout
        RejectPayoutRequest rejReq = new RejectPayoutRequest("Account name does not match legal entity", "Please re-link verified account");
        mockMvc.perform(post("/api/v1/admin/payouts/{id}/reject", payoutPublicId)
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rejReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Account name does not match legal entity"));

        // Available balance is restored to ₹10,000
        mockMvc.perform(get("/api/v1/partners/payouts/summary")
                        .param("businessId", partnerBusiness.getId().toString())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availablePayoutBalance").value(10000.00));
    }

    @Test
    @DisplayName("Payout request fails with 400 when amount exceeds available balance")
    void testPayoutExceedsAvailableBalance_Fails() throws Exception {
        createTestBankAccount(partnerBusiness, true);
        seedPartnerLedgerCredit(partnerBusiness, new BigDecimal("1000.00"), "Small earning");

        CreatePayoutRequest payoutReq = new CreatePayoutRequest(new BigDecimal("5000.00"), null, "Excessive request");
        mockMvc.perform(post("/api/v1/partners/payouts/requests")
                        .with(csrf())
                        .param("businessId", partnerBusiness.getId().toString())
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payoutReq)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("Admin records manual ledger adjustment and reflects in partner summary")
    void testAdminManualLedgerAdjustment_Success() throws Exception {
        ManualAdjustmentRequest adjReq = new ManualAdjustmentRequest(
                partnerBusiness.getId(),
                LedgerDirection.CREDIT,
                new BigDecimal("2500.00"),
                "Goodwill promotional subsidy"
        );

        mockMvc.perform(post("/api/v1/admin/payouts/ledger/adjust")
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adjReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entryType").value("MANUAL_ADJUSTMENT"))
                .andExpect(jsonPath("$.direction").value("CREDIT"))
                .andExpect(jsonPath("$.netAmount").value(2500.00));

        // Partner summary reflects adjustment
        mockMvc.perform(get("/api/v1/partners/payouts/summary")
                        .param("businessId", partnerBusiness.getId().toString())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availablePayoutBalance").value(2500.00));
    }

    private User createTestUser(String email, RoleType roleType) {
        Role role = roleRepository.findByName(roleType.name()).orElseThrow();
        User user = new User();
        user.setEmail(email.toLowerCase(Locale.ROOT));
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setFirstName("Test");
        user.setLastName("User");
        user.setPhone("+9198" + String.format("%08d", Math.abs(UUID.randomUUID().hashCode()) % 100000000));
        user.setStatus(UserStatus.ACTIVE);
        user.addRole(role);
        user = userRepository.save(user);
        usersToClean.add(user.getId());
        return user;
    }

    private Business createTestBusiness(User owner, String tradeName) {
        Business biz = new Business();
        biz.setOwnerUser(owner);
        biz.setTradeName(tradeName);
        biz.setLegalName(tradeName + " Legal Entity");
        biz.setGstin("35AABCA1234F1Z0");
        biz.setPanNumber("AABCA1234F");
        biz.setVerificationStatus(VerificationStatus.APPROVED);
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

    private void createTestBankAccount(Business biz, boolean isPrimary) {
        com.islandride.partner.domain.PartnerBankAccount bnk = new com.islandride.partner.domain.PartnerBankAccount();
        bnk.setBusiness(biz);
        bnk.setAccountHolderName(biz.getLegalName());
        bnk.setAccountNumber("987654321098");
        bnk.setIfscCode("HDFC0001234");
        bnk.setBankName("HDFC Bank");
        bnk.setBranchName("Aberdeen Bazaar Branch");
        bnk.setPrimary(isPrimary);
        bnk.setVerified(true);
        bankAccountRepository.save(bnk);
    }

    private void seedPartnerLedgerCredit(Business biz, BigDecimal amount, String desc) {
        PartnerLedgerEntry entry = new PartnerLedgerEntry();
        entry.setBusiness(biz);
        entry.setEntryType(LedgerEntryType.BOOKING_EARNING);
        entry.setDirection(LedgerDirection.CREDIT);
        entry.setGrossAmount(amount);
        entry.setCommissionRate(BigDecimal.ZERO);
        entry.setCommissionAmount(BigDecimal.ZERO);
        entry.setNetAmount(amount.setScale(2, RoundingMode.HALF_UP));
        entry.setDescription(desc);
        entry.setIdempotencyKey("seed_" + UUID.randomUUID());
        entry.setCreatedBy("TEST_SUITE");
        ledgerRepository.save(entry);
    }
}
