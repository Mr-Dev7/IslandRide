package com.islandride.administration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.administration.domain.AuditLog;
import com.islandride.administration.domain.SystemSetting;
import com.islandride.administration.dto.CustomerDtos.UpdateCustomerStatusRequest;
import com.islandride.administration.dto.SystemSettingDtos.UpdateSettingRequest;
import com.islandride.administration.repository.AuditLogRepository;
import com.islandride.administration.repository.SystemSettingRepository;
import com.islandride.booking.domain.Booking;
import com.islandride.booking.domain.BookingStatus;
import com.islandride.booking.repository.BookingRepository;
import com.islandride.commission.domain.Commission;
import com.islandride.commission.domain.CommissionStatus;
import com.islandride.commission.repository.CommissionRepository;
import com.islandride.core.security.JwtTokenProvider;
import com.islandride.core.security.UserPrincipal;
import com.islandride.geography.domain.Island;
import com.islandride.geography.domain.Location;
import com.islandride.geography.repository.IslandRepository;
import com.islandride.geography.repository.LocationRepository;
import com.islandride.identityaccess.domain.Role;
import com.islandride.identityaccess.domain.RoleType;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.repository.RoleRepository;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.inventory.domain.BookingMode;
import com.islandride.inventory.domain.Vehicle;
import com.islandride.inventory.domain.VehicleCategory;
import com.islandride.inventory.domain.VehicleStatus;
import com.islandride.inventory.repository.VehicleCategoryRepository;
import com.islandride.inventory.repository.VehicleRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.support.domain.TicketCategory;
import com.islandride.support.domain.TicketPriority;
import com.islandride.support.domain.TicketStatus;
import com.islandride.support.dto.SupportDtos.CreateTicketRequest;
import com.islandride.support.dto.SupportDtos.TicketMessageRequest;
import com.islandride.support.dto.SupportDtos.TicketStatusUpdateRequest;
import com.islandride.support.repository.SupportTicketRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class AdminGovernanceAndPlatformManagementIntegrationTest {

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
    private VehicleRepository vehicleRepository;

    @Autowired
    private VehicleCategoryRepository categoryRepository;

    @Autowired
    private IslandRepository islandRepository;

    @Autowired
    private LocationRepository locationRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private CommissionRepository commissionRepository;

    @Autowired
    private SupportTicketRepository supportTicketRepository;

    @Autowired
    private SystemSettingRepository systemSettingRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private User superAdmin;
    private String superAdminToken;

    private User opsAdmin;
    private String opsAdminToken;

    private User financeAdmin;
    private String financeAdminToken;

    private User supportAgent;
    private String supportAgentToken;

    private User touristUser;
    private String touristToken;
    private User otherTouristUser;
    private String otherTouristToken;
    private User partnerOwner;
    private String partnerToken;

    private Business partnerBusiness;
    private Vehicle testVehicle;
    private Booking testBooking;

    @BeforeEach
    void setUp() {
        String uid = UUID.randomUUID().toString().substring(0, 8);

        superAdmin = createTestUser("super_" + uid + "@test.com", RoleType.ROLE_SUPER_ADMIN);
        superAdminToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(superAdmin, null));

        opsAdmin = createTestUser("ops_" + uid + "@test.com", RoleType.ROLE_OPERATIONS_ADMIN);
        opsAdminToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(opsAdmin, null));

        financeAdmin = createTestUser("fin_" + uid + "@test.com", RoleType.ROLE_FINANCE_ADMIN);
        financeAdminToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(financeAdmin, null));

        supportAgent = createTestUser("supp_" + uid + "@test.com", RoleType.ROLE_SUPPORT_AGENT);
        supportAgentToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(supportAgent, null));

        touristUser = createTestUser("tourist_" + uid + "@test.com", RoleType.ROLE_TOURIST);
        touristToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(touristUser, null));

        otherTouristUser = createTestUser("different_" + uid + "@test.com", RoleType.ROLE_TOURIST);
        otherTouristToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(otherTouristUser, null));

        partnerOwner = createTestUser("partner_" + uid + "@test.com", RoleType.ROLE_PARTNER_OWNER);
        partnerToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(partnerOwner, null));
        partnerBusiness = new Business();
        partnerBusiness.setOwnerUser(partnerOwner);
        partnerBusiness.setLegalName("Andaman Island Ventures Private Limited " + uid);
        partnerBusiness.setTradeName("Island Rentals " + uid);
        partnerBusiness.setVerificationStatus(VerificationStatus.UNDER_REVIEW);
        partnerBusiness.setCommissionRate(new BigDecimal("4.00"));
        partnerBusiness = businessRepository.save(partnerBusiness);

        Island island = islandRepository.findByCode("PORT_BLAIR").orElseGet(() -> islandRepository.findAll().getFirst());
        Location hub = locationRepository.findByIslandIdAndActiveTrue(island.getId()).getFirst();
        VehicleCategory cat = categoryRepository.findAll().getFirst();

        testVehicle = new Vehicle();
        testVehicle.setBusiness(partnerBusiness);
        testVehicle.setCategory(cat);
        testVehicle.setIsland(island);
        testVehicle.setPickupLocation(hub);
        testVehicle.setReturnLocation(hub);
        testVehicle.setPublicId("veh_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        testVehicle.setTitle("Honda Activa 6G Premium " + uid);
        testVehicle.setMake("Honda");
        testVehicle.setModel("Activa 6G");
        testVehicle.setRegistrationNumber("AN01-" + uid.substring(0, 4).toUpperCase());
        testVehicle.setStatus(VehicleStatus.PENDING_REVIEW);
        testVehicle.setDailyRate(new BigDecimal("700.00"));
        testVehicle = vehicleRepository.save(testVehicle);

        testBooking = new Booking();
        testBooking.setBookingReference("IR-ADM-" + uid.toUpperCase());
        testBooking.setUser(touristUser);
        testBooking.setBusiness(partnerBusiness);
        testBooking.setVehicle(testVehicle);
        testBooking.setPickupLocation(hub);
        testBooking.setReturnLocation(hub);
        testBooking.setStartTime(Instant.now().plus(2, ChronoUnit.DAYS));
        testBooking.setEndTime(Instant.now().plus(4, ChronoUnit.DAYS));
        testBooking.setTotalDays(2);
        testBooking.setStatus(BookingStatus.CONFIRMED);
        testBooking.setBookingMode(BookingMode.INSTANT);
        testBooking.setBaseRentalAmount(new BigDecimal("1400.00"));
        testBooking.setDailyRate(new BigDecimal("700.00"));
        testBooking.setSecurityDepositAmount(new BigDecimal("2000.00"));
        testBooking.setTaxAmount(new BigDecimal("252.00"));
        testBooking.setTotalPayableAmount(new BigDecimal("1652.00"));
        testBooking.setCommissionRateSnapshot(new BigDecimal("4.00"));
        testBooking = bookingRepository.save(testBooking);

        Commission commission = new Commission();
        commission.setBooking(testBooking);
        commission.setBusiness(partnerBusiness);
        commission.setGrossBookingAmount(new BigDecimal("1652.00"));
        commission.setTaxExcludedAmount(new BigDecimal("252.00"));
        commission.setDepositExcludedAmount(new BigDecimal("2000.00"));
        commission.setCommissionPercentage(new BigDecimal("4.00"));
        commission.setCommissionAmount(new BigDecimal("56.00"));
        commission.setPartnerPayoutAmount(new BigDecimal("1344.00"));
        commission.setOnlineCollectedAmount(new BigDecimal("1652.00"));
        commission.setStatus(CommissionStatus.ACCRUED);
        commissionRepository.save(commission);
    }

    @AfterEach
    void tearDown() {
        try {
            if (testBooking != null && testBooking.getId() != null) {
                commissionRepository.findByBookingId(testBooking.getId()).ifPresent(commissionRepository::delete);
                bookingRepository.deleteById(testBooking.getId());
            }
            if (testVehicle != null && testVehicle.getId() != null) {
                vehicleRepository.deleteById(testVehicle.getId());
            }
            if (partnerBusiness != null && partnerBusiness.getId() != null) {
                businessRepository.deleteById(partnerBusiness.getId());
            }
        } catch (Exception ignored) {
        }
    }

    @Test
    @DisplayName("Admin Dashboard: Aggregated real-time platform metrics, trends, and distributions")
    void testPlatformDashboardMetricsAggregation() throws Exception {
        mockMvc.perform(get("/api/v1/admin/dashboard/metrics")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customers.total", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.partners.total", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.vehicles.total", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.bookings.total", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.financials.totalPlatformCommission", notNullValue()))
                .andExpect(jsonPath("$.bookingStatusDistribution", notNullValue()))
                .andExpect(jsonPath("$.vehicleCategoryDistribution", notNullValue()))
                .andExpect(jsonPath("$.partnerStatusDistribution", notNullValue()))
                .andExpect(jsonPath("$.recentRevenueTrends", notNullValue()));
    }

    @Test
    @DisplayName("Customer Management: List, search, detail, and account status update with audit log")
    void testCustomerManagementSearchAndStatusEnforcement() throws Exception {
        // 1. Search customer by email
        mockMvc.perform(get("/api/v1/admin/customers")
                        .header("Authorization", "Bearer " + opsAdminToken)
                        .param("search", touristUser.getEmail()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value(touristUser.getEmail()))
                .andExpect(jsonPath("$.content[0].totalBookings", greaterThanOrEqualTo(1)));

        // 2. View customer detail
        mockMvc.perform(get("/api/v1/admin/customers/" + touristUser.getId())
                        .header("Authorization", "Bearer " + opsAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(touristUser.getEmail()))
                .andExpect(jsonPath("$.totalBookings", greaterThanOrEqualTo(1)));

        // 3. Update customer status to SUSPENDED with mandatory reason
        UpdateCustomerStatusRequest req = new UpdateCustomerStatusRequest(UserStatus.SUSPENDED, "Suspicious payment activity reported");
        mockMvc.perform(patch("/api/v1/admin/customers/" + touristUser.getId() + "/status")
                        .with(csrf())
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        // 4. Verify user status persisted
        User updated = userRepository.findById(touristUser.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(UserStatus.SUSPENDED);

        // 5. Verify audit log entry created
        List<AuditLog> logs = auditLogRepository.findByEntityNameAndEntityIdOrderByCreatedAtDesc("User", touristUser.getPublicId());
        assertThat(logs).isNotEmpty();
        assertThat(logs.get(0).getAction()).isEqualTo("UPDATE_CUSTOMER_STATUS");
    }

    @Test
    @DisplayName("Partner Governance: KYC approval, suspension, and reactivation lifecycle with audit logs")
    void testPartnerKycApprovalAndSuspensionLifecycle() throws Exception {
        // 1. Approve partner business
        mockMvc.perform(post("/api/v1/admin/partners/" + partnerBusiness.getId() + "/verify")
                        .with(csrf())
                        .header("Authorization", "Bearer " + opsAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("APPROVED"));

        Business approved = businessRepository.findById(partnerBusiness.getId()).orElseThrow();
        assertThat(approved.getVerificationStatus()).isEqualTo(VerificationStatus.APPROVED);

        // 2. Suspend partner business with reason
        mockMvc.perform(post("/api/v1/admin/partners/" + partnerBusiness.getId() + "/suspend")
                        .with(csrf())
                        .header("Authorization", "Bearer " + opsAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Document compliance expiration audit pending\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("SUSPENDED"));

        Business suspended = businessRepository.findById(partnerBusiness.getId()).orElseThrow();
        assertThat(suspended.getVerificationStatus()).isEqualTo(VerificationStatus.SUSPENDED);

        // 3. Reactivate partner business
        mockMvc.perform(post("/api/v1/admin/partners/" + partnerBusiness.getId() + "/reactivate")
                        .with(csrf())
                        .header("Authorization", "Bearer " + opsAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("APPROVED"));

        // 4. Verify audit trail recorded
        List<AuditLog> partnerAudit = auditLogRepository.findByEntityNameAndEntityIdOrderByCreatedAtDesc("Business", partnerBusiness.getPublicId());
        assertThat(partnerAudit).isNotEmpty();
    }

    @Test
    @DisplayName("Disputes & Complaints: Customer ticket submission, internal notes isolation, status resolution")
    void testDisputeAndComplaintLifecycle() throws Exception {
        // 1. Tourist creates a support ticket linked to a booking
        CreateTicketRequest createReq = new CreateTicketRequest(
                "Ferry Delay - Request Reschedule Assistance",
                TicketCategory.BOOKING,
                TicketPriority.HIGH,
                "Our morning ferry from Port Blair to Havelock was delayed due to choppy sea conditions.",
                testBooking.getPublicId()
        );

        String createResp = mockMvc.perform(post("/api/v1/tourist/support/tickets")
                        .with(csrf())
                        .header("Authorization", "Bearer " + touristToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ticketNumber", startsWith("TKT-")))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn().getResponse().getContentAsString();

        String ticketPublicId = objectMapper.readTree(createResp).get("publicId").asText();

        // 2. Admin adds an internal note (staff-only)
        TicketMessageRequest internalNote = new TicketMessageRequest(
                "Internal: Contacted Havelock hub partner; ferry arrival confirmed at 14:30 IST.",
                null,
                true // isInternal = true
        );

        mockMvc.perform(post("/api/v1/admin/support/tickets/" + ticketPublicId + "/messages")
                        .with(csrf())
                        .header("Authorization", "Bearer " + supportAgentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(internalNote)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages", hasSize(2))); // Original message + internal note

        // 3. Security check: Tourist views ticket; internal note MUST be filtered out!
        mockMvc.perform(get("/api/v1/tourist/support/tickets/" + ticketPublicId)
                        .header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages", hasSize(1))) // ONLY customer message!
                .andExpect(jsonPath("$.messages[0].isInternal").value(false));

        // 4. Admin resolves the ticket
        TicketStatusUpdateRequest resolveReq = new TicketStatusUpdateRequest(
                TicketStatus.RESOLVED,
                "Partner has adjusted pickup window to 15:00 IST at Havelock Jetty Hub."
        );

        mockMvc.perform(patch("/api/v1/admin/support/tickets/" + ticketPublicId + "/status")
                        .with(csrf())
                        .header("Authorization", "Bearer " + supportAgentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resolveReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt", notNullValue()));

        // 5. Verify audit log entry
        List<AuditLog> ticketAudit = auditLogRepository.findByEntityNameAndEntityIdOrderByCreatedAtDesc("SupportTicket", ticketPublicId);
        assertThat(ticketAudit).isNotEmpty();
        assertThat(ticketAudit.get(0).getAction()).isEqualTo("UPDATE_SUPPORT_TICKET_STATUS");
    }

    @Test
    @DisplayName("Platform Settings: Read access by operations, mutation strictly restricted to SUPER_ADMIN")
    void testPlatformSettingsReadAndSuperAdminMutation() throws Exception {
        // 1. Operations admin CAN read settings
        mockMvc.perform(get("/api/v1/admin/settings")
                        .header("Authorization", "Bearer " + opsAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())));

        // 2. Operations admin CANNOT update settings (403 Forbidden)
        UpdateSettingRequest updateReq = new UpdateSettingRequest("120.00");
        mockMvc.perform(put("/api/v1/admin/settings/convenience.fee.flat")
                        .with(csrf())
                        .header("Authorization", "Bearer " + opsAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden());

        // 3. Super admin attempts invalid numeric value (throws 422 BusinessRuleException)
        UpdateSettingRequest invalidReq = new UpdateSettingRequest("INVALID_NUMBER");
        mockMvc.perform(put("/api/v1/admin/settings/convenience.fee.flat")
                        .with(csrf())
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isUnprocessableEntity());

        // 4. Super admin updates setting successfully
        mockMvc.perform(put("/api/v1/admin/settings/convenience.fee.flat")
                        .with(csrf())
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settingValue").value("120.00"));

        SystemSetting updated = systemSettingRepository.findBySettingKey("convenience.fee.flat").orElseThrow();
        assertThat(updated.getSettingValue()).isEqualTo("120.00");

        // 5. Verify audit log recorded
        List<AuditLog> settingLogs = auditLogRepository.findByEntityNameAndEntityIdOrderByCreatedAtDesc("SystemSetting", "convenience.fee.flat");
        assertThat(settingLogs).isNotEmpty();
        assertThat(settingLogs.get(0).getAction()).isEqualTo("UPDATE_SYSTEM_SETTING");
    }

    @Test
    @DisplayName("Financial Oversight: Commissions ledger and partner summary aggregation")
    void testFinancialCommissionsAndPartnerSummary() throws Exception {
        // 1. Finance admin views paginated commissions
        mockMvc.perform(get("/api/v1/admin/finance/commissions")
                        .header("Authorization", "Bearer " + financeAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", not(empty())))
                .andExpect(jsonPath("$.content[0].commissionAmount", notNullValue()));

        // 2. Finance admin views partner-wise commission summaries
        mockMvc.perform(get("/api/v1/admin/finance/commissions/partner-summary")
                        .header("Authorization", "Bearer " + financeAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())))
                .andExpect(jsonPath("$[0].businessTradeName", notNullValue()))
                .andExpect(jsonPath("$[0].totalCommission", notNullValue()));
    }

    @Test
    @DisplayName("Role Lockdown & Privilege Escalation: Tourists, partners, and unauthorized roles strictly rejected")
    void testAdminRbacAndPrivilegeEscalationProtection() throws Exception {
        // 1. Unauthenticated access returns 401 across all admin endpoints
        mockMvc.perform(get("/api/v1/admin/dashboard/metrics"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/customers"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/partners/paginated"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/finance/commissions"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/settings"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/audit-logs"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/support/tickets"))
                .andExpect(status().isUnauthorized());

        // 2. Tourist cannot access admin endpoints (403 Forbidden)
        mockMvc.perform(get("/api/v1/admin/dashboard/metrics")
                        .header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/customers")
                        .header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/partners/paginated")
                        .header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/finance/commissions")
                        .header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/settings")
                        .header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/support/tickets")
                        .header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isForbidden());

        // 3. Partner cannot access admin endpoints (403 Forbidden)
        mockMvc.perform(get("/api/v1/admin/dashboard/metrics")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/customers")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/partners/paginated")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/finance/commissions")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/settings")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isForbidden());

        // 4. Role isolation: Support agent cannot access finance overview or mutate settings (403)
        mockMvc.perform(get("/api/v1/admin/finance/overview")
                        .header("Authorization", "Bearer " + supportAgentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/finance/commissions")
                        .header("Authorization", "Bearer " + supportAgentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/admin/settings/convenience.fee.flat")
                        .with(csrf())
                        .header("Authorization", "Bearer " + supportAgentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"settingValue\":\"150.00\"}"))
                .andExpect(status().isForbidden());

        // 5. Role isolation: Operations admin cannot access finance ledger (403)
        mockMvc.perform(get("/api/v1/admin/finance/overview")
                        .header("Authorization", "Bearer " + opsAdminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/finance/commissions")
                        .header("Authorization", "Bearer " + opsAdminToken))
                .andExpect(status().isForbidden());

        // 6. Role isolation: Finance admin cannot verify partners (403)
        mockMvc.perform(post("/api/v1/admin/partners/" + partnerBusiness.getId() + "/verify")
                        .with(csrf())
                        .header("Authorization", "Bearer " + financeAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isForbidden());

        // 7. Tenant Isolation: Tourist B cannot view or reply to Tourist A's support ticket (403)
        CreateTicketRequest ticketReq = new CreateTicketRequest(
                "Private Tourist Issue",
                TicketCategory.GENERAL,
                TicketPriority.LOW,
                "Inquiry regarding Port Blair luggage storage facilities.",
                null
        );
        String ticketResp = mockMvc.perform(post("/api/v1/tourist/support/tickets")
                        .with(csrf())
                        .header("Authorization", "Bearer " + touristToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ticketReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String ticketPubId = objectMapper.readTree(ticketResp).get("publicId").asText();

        // Tourist B attempts to view Tourist A's ticket -> 403 Forbidden
        mockMvc.perform(get("/api/v1/tourist/support/tickets/" + ticketPubId)
                        .header("Authorization", "Bearer " + otherTouristToken))
                .andExpect(status().isForbidden());

        // Tourist B attempts to post reply to Tourist A's ticket -> 403 Forbidden
        mockMvc.perform(post("/api/v1/tourist/support/tickets/" + ticketPubId + "/messages")
                        .with(csrf())
                        .header("Authorization", "Bearer " + otherTouristToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messageText\":\"Unauthorized reply attempt\"}"))
                .andExpect(status().isForbidden());
    }

    private User createTestUser(String email, RoleType roleType) {
        Role role = roleRepository.findByName(roleType.name()).orElseThrow();
        User user = new User();
        user.setEmail(email.toLowerCase());
        user.setPasswordHash("hashed_dummy_pw");
        user.setFirstName("AdminTest");
        user.setLastName("User");
        long phoneNum = Math.abs(UUID.randomUUID().getMostSignificantBits()) % 100000000L;
        user.setPhone(String.format("+9197%08d", phoneNum));
        user.setStatus(UserStatus.ACTIVE);
        user.addRole(role);
        return userRepository.save(user);
    }
}
