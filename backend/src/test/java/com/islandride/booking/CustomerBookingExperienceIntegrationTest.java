package com.islandride.booking;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.availability.domain.HoldPurpose;
import com.islandride.booking.domain.Booking;
import com.islandride.booking.domain.BookingStatus;
import com.islandride.booking.domain.PaymentMode;
import com.islandride.booking.dto.BookingDtos;
import com.islandride.booking.dto.BookingExtensionDtos;
import com.islandride.booking.repository.*;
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
import com.islandride.notifications.domain.Notification;
import com.islandride.notifications.repository.NotificationRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.PartnerStaff;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.PartnerStaffRepository;
import com.islandride.paymentfinance.dto.PaymentDtos;
import com.islandride.paymentfinance.gateway.PaymentGatewayProperties;
import com.islandride.pricing.domain.PartnerPolicy;
import com.islandride.pricing.repository.PartnerPolicyRepository;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class CustomerBookingExperienceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private PartnerStaffRepository partnerStaffRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private VehicleCategoryRepository categoryRepository;

    @Autowired
    private IslandRepository islandRepository;

    @Autowired
    private LocationRepository locationRepository;

    @Autowired
    private PartnerPolicyRepository partnerPolicyRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private BookingStatusHistoryRepository statusHistoryRepository;

    @Autowired
    private BookingModificationRepository modificationRepository;

    @Autowired
    private BookingExtensionRequestRepository extensionRequestRepository;

    @Autowired
    private HandoverInspectionRepository inspectionRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PaymentGatewayProperties paymentGatewayProperties;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private EntityManager entityManager;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private final List<Long> businessesToClean = new CopyOnWriteArrayList<>();
    private final List<Long> usersToClean = new CopyOnWriteArrayList<>();

    private User touristA;
    private User touristB;
    private User partnerOwner;
    private Business partnerBusiness;
    private Vehicle activeVehicle;

    @BeforeEach
    void setUp() {
        touristA = createTestUser("tourist_a", RoleType.ROLE_TOURIST);
        touristB = createTestUser("tourist_b", RoleType.ROLE_TOURIST);
        partnerOwner = createTestUser("partner_owner", RoleType.ROLE_PARTNER_OWNER);

        partnerBusiness = createTestBusiness(partnerOwner, "Havelock Adventures Fleet", VerificationStatus.APPROVED);
        activeVehicle = createTestVehicle(partnerBusiness, "Honda Activa 6G - Port Blair", VehicleStatus.ACTIVE);
    }

    @AfterEach
    void tearDown() {
        new TransactionTemplate(transactionManager).executeWithoutResult(s -> {
            for (Long bizId : businessesToClean) {
                entityManager.createQuery("DELETE FROM Notification n WHERE n.user.id IN (SELECT ps.user.id FROM PartnerStaff ps WHERE ps.business.id = :bid)")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM HandoverInspection hi WHERE hi.booking.vehicle.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM BookingExtensionRequest e WHERE e.booking.vehicle.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM BookingModification bm WHERE bm.booking.vehicle.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM Commission c WHERE c.booking.vehicle.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM Refund r WHERE r.booking.vehicle.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM Payment p WHERE p.booking.vehicle.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM SecurityDepositRecord sd WHERE sd.booking.vehicle.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM BookingStatusHistory bsh WHERE bsh.booking.vehicle.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createNativeQuery("UPDATE partner_ledger_entries SET reversal_of_id = NULL WHERE business_id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createNativeQuery("DELETE FROM partner_ledger_entries WHERE business_id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createNativeQuery("DELETE FROM payout_requests WHERE business_id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createNativeQuery("DELETE FROM partner_bank_accounts WHERE business_id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM Booking b WHERE b.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM InventoryHold ih WHERE ih.vehicle.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM VehicleUnavailability vu WHERE vu.vehicle.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM PartnerPolicy pp WHERE pp.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM Vehicle v WHERE v.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM PartnerStaff ps WHERE ps.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM Business b WHERE b.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
            }
            for (Long uid : usersToClean) {
                entityManager.createQuery("DELETE FROM Notification n WHERE n.user.id = :uid")
                        .setParameter("uid", uid).executeUpdate();
                entityManager.createQuery("DELETE FROM User u WHERE u.id = :uid")
                        .setParameter("uid", uid).executeUpdate();
            }
        });
        businessesToClean.clear();
        usersToClean.clear();
    }

    private String calculateHmac(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    private User createTestUser(String emailPrefix, RoleType roleType) {
        Role role = roleRepository.findByName(roleType.name()).orElseThrow();
        User user = new User();
        user.setEmail((emailPrefix + "_" + UUID.randomUUID() + "@islandride.test").toLowerCase(Locale.ROOT));
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setFirstName("Tourist");
        user.setLastName("Tester");
        user.setPhone("+9198" + String.format("%08d", Math.abs(UUID.randomUUID().hashCode()) % 100000000));
        user.setStatus(UserStatus.ACTIVE);
        user.addRole(role);
        user = userRepository.save(user);
        usersToClean.add(user.getId());
        return user;
    }

    private Business createTestBusiness(User owner, String tradeName, VerificationStatus status) {
        Business biz = new Business();
        biz.setOwnerUser(owner);
        biz.setTradeName(tradeName);
        biz.setLegalName(tradeName + " PVT LTD");
        biz.setGstin("35AABCT1234F1Z5");
        biz.setPanNumber("AABCT1234F");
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

        PartnerPolicy policy = new PartnerPolicy();
        policy.setBusiness(biz);
        policy.setTurnaroundBufferMinutes(60);
        policy.setAdvancePaymentPercentage(new BigDecimal("100.00"));
        policy.setFreeCancellationAllowed(true);
        policy.setCancellationDeadlineHours(24);
        policy.setCancellationFeePercentage(new BigDecimal("20.00"));
        partnerPolicyRepository.save(policy);

        return biz;
    }

    private Vehicle createTestVehicle(Business biz, String title, VehicleStatus status) {
        Island island = islandRepository.findByCode("PORT_BLAIR").orElseGet(() -> islandRepository.findAll().getFirst());
        Location loc = locationRepository.findByIslandIdAndActiveTrue(island.getId()).getFirst();
        VehicleCategory cat = categoryRepository.findAll().getFirst();

        Vehicle v = new Vehicle();
        v.setBusiness(biz);
        v.setIsland(island);
        v.setCategory(cat);
        v.setPickupLocation(loc);
        v.setReturnLocation(loc);
        v.setPublicId("veh_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        v.setRegistrationNumber("AN01-C-" + String.format("%04d", Math.abs(UUID.randomUUID().hashCode()) % 10000));
        v.setMake("Honda");
        v.setModel("Activa 6G");
        v.setModelYear(2025);
        v.setTitle(title);
        v.setDescription("Automatic transmission scooter ideal for coastal roads.");
        v.setDailyRate(new BigDecimal("600.00"));
        v.setSecurityDeposit(new BigDecimal("1500.00"));
        v.setStatus(status);
        v.setBookingMode(BookingMode.INSTANT);
        return vehicleRepository.save(v);
    }

    private String touristToken(User tourist) {
        return jwtTokenProvider.generateAccessToken(UserPrincipal.create(tourist, null));
    }

    private String partnerToken(User staff, Business biz) {
        return jwtTokenProvider.generateAccessToken(UserPrincipal.create(staff, biz.getId()));
    }

    private Instant testTime(long daysAhead, int hourOfDay) {
        return java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"))
                .plusDays(daysAhead)
                .atTime(hourOfDay, 0)
                .atZone(java.time.ZoneId.of("Asia/Kolkata"))
                .toInstant();
    }

    @Test
    @DisplayName("Public Quote Preview: Returns authoritative price quote, breakdown, and cancellation terms")
    void publicBookingQuote_returnsAuthoritativePricing() throws Exception {
        Instant startTime = testTime(5, 10);
        Instant endTime = testTime(7, 16);

        mockMvc.perform(get("/api/v1/public/bookings/quote/{vehiclePublicId}", activeVehicle.getPublicId())
                        .param("startTime", startTime.toString())
                        .param("endTime", endTime.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehiclePublicId").value(activeVehicle.getPublicId()))
                .andExpect(jsonPath("$.baseRentalAmount", greaterThan(0.0)))
                .andExpect(jsonPath("$.taxAmount", greaterThan(0.0)))
                .andExpect(jsonPath("$.totalPayableAmount", greaterThan(0.0)))
                .andExpect(jsonPath("$.securityDepositAmount").value(1500.0))
                .andExpect(jsonPath("$.depositCollectionMethod").value("AT_PICKUP"));
    }

    @Test
    @DisplayName("End-to-End Tourist Booking Lifecycle: Hold -> Create -> Pay -> Confirm -> In-App Notification")
    void touristBookingWorkflow_fullLifecycle_holdCreatePayConfirmAndNotify() throws Exception {
        String tokenA = touristToken(touristA);
        Instant startTime = testTime(8, 10);
        Instant endTime = testTime(10, 16);

        // 1. Acquire Inventory Hold
        BookingDtos.AcquireHoldRequest holdReq = new BookingDtos.AcquireHoldRequest(
                activeVehicle.getPublicId(),
                startTime,
                endTime,
                null,
                null,
                HoldPurpose.CHECKOUT,
                "idemp_hold_" + UUID.randomUUID()
        );

        MvcResult holdResult = mockMvc.perform(post("/api/v1/tourist/holds")
                        .with(csrf())
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.publicId", notNullValue()))
                .andReturn();

        String holdPublicId = objectMapper.readTree(holdResult.getResponse().getContentAsString())
                .get("publicId").asText();

        // 2. Create Booking from Hold
        BookingDtos.CreateBookingRequest createReq = new BookingDtos.CreateBookingRequest(
                holdPublicId,
                PaymentMode.FULL,
                false,
                "DL-AN-2026-000123",
                "+919876543210",
                true,
                "idemp_bkg_" + UUID.randomUUID()
        );

        MvcResult bkgResult = mockMvc.perform(post("/api/v1/tourist/bookings")
                        .with(csrf())
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.booking.summary.publicId", notNullValue()))
                .andExpect(jsonPath("$.booking.summary.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.checkoutOrder.gatewayOrderId", notNullValue()))
                .andReturn();

        var bkgJson = objectMapper.readTree(bkgResult.getResponse().getContentAsString());
        String bookingPublicId = bkgJson.get("booking").get("summary").get("publicId").asText();
        String gatewayOrderId = bkgJson.get("checkoutOrder").get("gatewayOrderId").asText();

        // 3. Verify Payment
        String mockPaymentId = "pay_mock_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String mockSignature = calculateHmac(gatewayOrderId + "|" + mockPaymentId, paymentGatewayProperties.getMock().getKeySecret());

        PaymentDtos.VerifyPaymentRequest verifyReq = new PaymentDtos.VerifyPaymentRequest(
                bookingPublicId,
                gatewayOrderId,
                mockPaymentId,
                mockSignature
        );

        mockMvc.perform(post("/api/v1/tourist/payments/verify")
                        .with(csrf())
                        .header("Authorization", "Bearer " + tokenA)
                        .header("Idempotency-Key", "idemp_ver_" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentSummaryStatus").value("PAID_IN_FULL"));

        // 4. Assert In-App Notification dispatched to Tourist
        mockMvc.perform(get("/api/v1/tourist/notifications")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].title", containsString("Booking Confirmed")))
                .andExpect(jsonPath("$[0].referenceId").value(bookingPublicId));

        // 5. Assert Unread Count is >= 1
        mockMvc.perform(get("/api/v1/tourist/notifications/unread-count")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount", greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("Status Group Filtering: UPCOMING vs ACTIVE vs CANCELLED")
    void touristBookingListing_filtersByStatusGroupsCorrectly() throws Exception {
        String tokenA = touristToken(touristA);
        Instant startTime = testTime(12, 10);
        Instant endTime = testTime(14, 16);

        // Create and confirm a booking
        BookingDtos.AcquireHoldRequest holdReq = new BookingDtos.AcquireHoldRequest(
                activeVehicle.getPublicId(), startTime, endTime, null, null, HoldPurpose.CHECKOUT, "hld_stat_" + UUID.randomUUID());

        MvcResult holdRes = mockMvc.perform(post("/api/v1/tourist/holds")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isCreated()).andReturn();
        String holdPublicId = objectMapper.readTree(holdRes.getResponse().getContentAsString()).get("publicId").asText();

        BookingDtos.CreateBookingRequest createReq = new BookingDtos.CreateBookingRequest(
                holdPublicId, PaymentMode.FULL, false, "DL-AN-2026-999999", "+919876543210", true, "bkg_stat_" + UUID.randomUUID());
        MvcResult bkgRes = mockMvc.perform(post("/api/v1/tourist/bookings")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated()).andReturn();
        var bkgJson = objectMapper.readTree(bkgRes.getResponse().getContentAsString());
        String bookingPublicId = bkgJson.get("booking").get("summary").get("publicId").asText();
        String gatewayOrderId = bkgJson.get("checkoutOrder").get("gatewayOrderId").asText();

        String mockPaymentId = "pay_mock_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String mockSignature = calculateHmac(gatewayOrderId + "|" + mockPaymentId, paymentGatewayProperties.getMock().getKeySecret());

        mockMvc.perform(post("/api/v1/tourist/payments/verify")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentDtos.VerifyPaymentRequest(bookingPublicId, gatewayOrderId, mockPaymentId, mockSignature))))
                .andExpect(status().isOk());

        // Test UPCOMING filter
        mockMvc.perform(get("/api/v1/tourist/bookings")
                        .param("statusGroup", "UPCOMING")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.content[0].publicId").value(bookingPublicId))
                .andExpect(jsonPath("$.content[0].status").value("CONFIRMED"));

        // Test ACTIVE filter (empty since rental has not started)
        mockMvc.perform(get("/api/v1/tourist/bookings")
                        .param("statusGroup", "ACTIVE")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        // Test CANCELLED filter (empty)
        mockMvc.perform(get("/api/v1/tourist/bookings")
                        .param("statusGroup", "CANCELLED")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    @DisplayName("Rental Extension Flow: Preview quote and submit extension request")
    void touristRentalExtension_previewsAvailabilityAndSubmitsRequest() throws Exception {
        String tokenA = touristToken(touristA);
        Instant startTime = testTime(16, 10);
        Instant endTime = testTime(18, 10);

        // Create and confirm booking
        BookingDtos.AcquireHoldRequest holdReq = new BookingDtos.AcquireHoldRequest(
                activeVehicle.getPublicId(), startTime, endTime, null, null, HoldPurpose.CHECKOUT, "hld_ext_" + UUID.randomUUID());
        MvcResult holdRes = mockMvc.perform(post("/api/v1/tourist/holds")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isCreated()).andReturn();
        String holdPublicId = objectMapper.readTree(holdRes.getResponse().getContentAsString()).get("publicId").asText();

        BookingDtos.CreateBookingRequest createReq = new BookingDtos.CreateBookingRequest(
                holdPublicId, PaymentMode.FULL, false, "DL-AN-2026-888888", "+919876543210", true, "bkg_ext_" + UUID.randomUUID());
        MvcResult bkgRes = mockMvc.perform(post("/api/v1/tourist/bookings")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated()).andReturn();
        var bkgJson = objectMapper.readTree(bkgRes.getResponse().getContentAsString());
        String bookingPublicId = bkgJson.get("booking").get("summary").get("publicId").asText();
        String gatewayOrderId = bkgJson.get("checkoutOrder").get("gatewayOrderId").asText();

        String mockPaymentId = "pay_mock_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String mockSignature = calculateHmac(gatewayOrderId + "|" + mockPaymentId, paymentGatewayProperties.getMock().getKeySecret());

        mockMvc.perform(post("/api/v1/tourist/payments/verify")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentDtos.VerifyPaymentRequest(bookingPublicId, gatewayOrderId, mockPaymentId, mockSignature))))
                .andExpect(status().isOk());

        // 1. Preview Extension (+8 hours to 18:00, crosses into 3rd billing day)
        Instant requestedEndTime = testTime(18, 18);
        mockMvc.perform(get("/api/v1/tourist/bookings/{bookingPublicId}/extension-preview", bookingPublicId)
                        .param("requestedEndTime", requestedEndTime.toString())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.additionalHours").value(8))
                .andExpect(jsonPath("$.additionalPrice", greaterThan(0.0)));

        // 2. Submit Extension Request
        BookingExtensionDtos.CreateExtensionRequest extReq = new BookingExtensionDtos.CreateExtensionRequest(
                requestedEndTime,
                "Flight timing delayed, extending island exploration"
        );

        mockMvc.perform(post("/api/v1/tourist/bookings/{bookingPublicId}/extend", bookingPublicId)
                        .with(csrf())
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(extReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.additionalHours").value(8));

        // 3. List Extensions
        mockMvc.perform(get("/api/v1/tourist/bookings/{bookingPublicId}/extensions", bookingPublicId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    @DisplayName("Booking Cancellation: Previews refund, executes cancellation, and notifies tourist & partner staff")
    void touristBookingCancellation_previewsPenaltyAndExecutesCancellation() throws Exception {
        String tokenA = touristToken(touristA);
        Instant startTime = testTime(20, 10);
        Instant endTime = testTime(22, 16);

        // Create and confirm booking
        BookingDtos.AcquireHoldRequest holdReq = new BookingDtos.AcquireHoldRequest(
                activeVehicle.getPublicId(), startTime, endTime, null, null, HoldPurpose.CHECKOUT, "hld_cnc_" + UUID.randomUUID());
        MvcResult holdRes = mockMvc.perform(post("/api/v1/tourist/holds")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isCreated()).andReturn();
        String holdPublicId = objectMapper.readTree(holdRes.getResponse().getContentAsString()).get("publicId").asText();

        BookingDtos.CreateBookingRequest createReq = new BookingDtos.CreateBookingRequest(
                holdPublicId, PaymentMode.FULL, false, "DL-AN-2026-777777", "+919876543210", true, "bkg_cnc_" + UUID.randomUUID());
        MvcResult bkgRes = mockMvc.perform(post("/api/v1/tourist/bookings")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated()).andReturn();
        var bkgJson = objectMapper.readTree(bkgRes.getResponse().getContentAsString());
        String bookingPublicId = bkgJson.get("booking").get("summary").get("publicId").asText();
        String gatewayOrderId = bkgJson.get("checkoutOrder").get("gatewayOrderId").asText();

        String mockPaymentId = "pay_mock_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String mockSignature = calculateHmac(gatewayOrderId + "|" + mockPaymentId, paymentGatewayProperties.getMock().getKeySecret());

        mockMvc.perform(post("/api/v1/tourist/payments/verify")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentDtos.VerifyPaymentRequest(bookingPublicId, gatewayOrderId, mockPaymentId, mockSignature))))
                .andExpect(status().isOk());

        // 1. Preview Cancellation
        mockMvc.perform(get("/api/v1/tourist/bookings/{bookingPublicId}/cancellation-preview", bookingPublicId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.depositProtected").value(true))
                .andExpect(jsonPath("$.totalRefundAmount", greaterThan(0.0)));

        // 2. Execute Cancellation
        mockMvc.perform(post("/api/v1/tourist/bookings/{bookingPublicId}/cancel", bookingPublicId)
                        .with(csrf())
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookingDtos.CancelBookingRequest("Ferry cancelled due to weather"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.status").value("CANCELLED"));

        // 3. Verify notification received by Tourist
        mockMvc.perform(get("/api/v1/tourist/notifications")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem(containsString("Booking Cancelled"))));

        // 4. Verify notification received by Partner Staff
        List<Notification> partnerNotifs = notificationRepository.findByUserIdOrderByCreatedAtDesc(partnerOwner.getId());
        assertThat(partnerNotifs).anyMatch(n -> n.getTitle().contains("Booking Cancelled"));
    }

    @Test
    @DisplayName("Handover Operations: Partner pickup & return handover dispatch real-time notifications to tourist")
    void partnerHandoverOperations_triggerRealtimeTouristStatusNotifications() throws Exception {
        String tokenA = touristToken(touristA);
        String pToken = partnerToken(partnerOwner, partnerBusiness);
        Instant startTime = testTime(24, 10);
        Instant endTime = testTime(26, 16);

        // Create and confirm booking
        BookingDtos.AcquireHoldRequest holdReq = new BookingDtos.AcquireHoldRequest(
                activeVehicle.getPublicId(), startTime, endTime, null, null, HoldPurpose.CHECKOUT, "hld_ho_" + UUID.randomUUID());
        MvcResult holdRes = mockMvc.perform(post("/api/v1/tourist/holds")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isCreated()).andReturn();
        String holdPublicId = objectMapper.readTree(holdRes.getResponse().getContentAsString()).get("publicId").asText();

        BookingDtos.CreateBookingRequest createReq = new BookingDtos.CreateBookingRequest(
                holdPublicId, PaymentMode.FULL, false, "DL-AN-2026-666666", "+919876543210", true, "bkg_ho_" + UUID.randomUUID());
        MvcResult bkgRes = mockMvc.perform(post("/api/v1/tourist/bookings")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated()).andReturn();
        var bkgJson = objectMapper.readTree(bkgRes.getResponse().getContentAsString());
        String bookingPublicId = bkgJson.get("booking").get("summary").get("publicId").asText();
        String gatewayOrderId = bkgJson.get("checkoutOrder").get("gatewayOrderId").asText();

        String mockPaymentId = "pay_mock_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String mockSignature = calculateHmac(gatewayOrderId + "|" + mockPaymentId, paymentGatewayProperties.getMock().getKeySecret());

        mockMvc.perform(post("/api/v1/tourist/payments/verify")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentDtos.VerifyPaymentRequest(bookingPublicId, gatewayOrderId, mockPaymentId, mockSignature))))
                .andExpect(status().isOk());

        // 1. Partner records Pickup Handover
        BookingDtos.PickupHandoverRequest pickupReq = new BookingDtos.PickupHandoverRequest(
                12500,
                100,
                null,
                "Vehicle handed over in pristine condition. Helmets provided.",
                BigDecimal.ZERO,
                null,
                null,
                BigDecimal.ZERO,
                null,
                null,
                true,
                List.of()
        );

        mockMvc.perform(post("/api/v1/partners/bookings/{bookingPublicId}/handover/pickup", bookingPublicId)
                        .with(csrf())
                        .header("Authorization", "Bearer " + pToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pickupReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.status").value("ACTIVE"));

        // Verify Tourist received "Rental Started" notification
        mockMvc.perform(get("/api/v1/tourist/notifications")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem(containsString("Rental Started"))));

        // 2. Partner records Return Completion
        BookingDtos.ReturnCompleteRequest returnReq = new BookingDtos.ReturnCompleteRequest(
                12720,
                100,
                null,
                "Vehicle returned clean, full fuel tank.",
                false,
                BigDecimal.ZERO,
                true,
                List.of()
        );

        mockMvc.perform(post("/api/v1/partners/bookings/{bookingPublicId}/handover/return", bookingPublicId)
                        .with(csrf())
                        .header("Authorization", "Bearer " + pToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(returnReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.status").value("COMPLETED"));

        // Verify Tourist received "Rental Completed" notification
        mockMvc.perform(get("/api/v1/tourist/notifications")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem(containsString("Rental Completed"))));
    }

    @Test
    @DisplayName("Tourist Notification Management: Mark as read and mark all as read")
    void touristNotifications_listUnreadCountAndMarkRead() throws Exception {
        String tokenA = touristToken(touristA);

        // Manually persist test notifications for Tourist A using default auto-generated publicId
        Notification n1 = new Notification();
        n1.setUser(touristA);
        n1.setTitle("Test Alert 1");
        n1.setBody("Body 1");
        n1.setCategory("BOOKING");
        n1.setReadAt(null);
        n1 = notificationRepository.save(n1);

        Notification n2 = new Notification();
        n2.setUser(touristA);
        n2.setTitle("Test Alert 2");
        n2.setBody("Body 2");
        n2.setCategory("PAYMENT");
        n2.setReadAt(null);
        n2 = notificationRepository.save(n2);

        // Check unread count
        mockMvc.perform(get("/api/v1/tourist/notifications/unread-count")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(2));

        // Mark n1 as read
        mockMvc.perform(patch("/api/v1/tourist/notifications/{id}/read", n1.getPublicId())
                        .with(csrf())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isRead").value(true));

        mockMvc.perform(get("/api/v1/tourist/notifications/unread-count")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));

        // Mark all as read
        mockMvc.perform(post("/api/v1/tourist/notifications/read-all")
                        .with(csrf())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.markedReadCount").value(1));

        mockMvc.perform(get("/api/v1/tourist/notifications/unread-count")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(0));
    }

    @Test
    @DisplayName("Security & BOLA/IDOR Enforcement: Tourist B cannot view, extend or cancel Tourist A's booking")
    void bolaProtection_touristBCannotAccessOrModifyTouristABooking() throws Exception {
        String tokenA = touristToken(touristA);
        String tokenB = touristToken(touristB);
        Instant startTime = testTime(28, 10);
        Instant endTime = testTime(30, 16);

        // Create booking for Tourist A
        BookingDtos.AcquireHoldRequest holdReq = new BookingDtos.AcquireHoldRequest(
                activeVehicle.getPublicId(), startTime, endTime, null, null, HoldPurpose.CHECKOUT, "hld_bola_" + UUID.randomUUID());
        MvcResult holdRes = mockMvc.perform(post("/api/v1/tourist/holds")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isCreated()).andReturn();
        String holdPublicId = objectMapper.readTree(holdRes.getResponse().getContentAsString()).get("publicId").asText();

        BookingDtos.CreateBookingRequest createReq = new BookingDtos.CreateBookingRequest(
                holdPublicId, PaymentMode.FULL, false, "DL-AN-2026-555555", "+919876543210", true, "bkg_bola_" + UUID.randomUUID());
        MvcResult bkgRes = mockMvc.perform(post("/api/v1/tourist/bookings")
                        .with(csrf()).header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated()).andReturn();
        var bkgJson = objectMapper.readTree(bkgRes.getResponse().getContentAsString());
        String bookingPublicId = bkgJson.get("booking").get("summary").get("publicId").asText();

        // Tourist B attempts to GET Tourist A's booking (404 Not Found to prevent resource enumeration)
        mockMvc.perform(get("/api/v1/tourist/bookings/{bookingPublicId}", bookingPublicId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Tourist B attempts to CANCEL Tourist A's booking (404 Not Found)
        mockMvc.perform(post("/api/v1/tourist/bookings/{bookingPublicId}/cancel", bookingPublicId)
                        .with(csrf())
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookingDtos.CancelBookingRequest("Malicious cancel"))))
                .andExpect(status().isNotFound());

        // Tourist B attempts to EXTEND Tourist A's booking (404 Not Found to prevent enumeration)
        mockMvc.perform(post("/api/v1/tourist/bookings/{bookingPublicId}/extend", bookingPublicId)
                        .with(csrf())
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookingExtensionDtos.CreateExtensionRequest(endTime.plus(Duration.ofHours(5)), "Unauthorized"))))
                .andExpect(status().isNotFound());
    }
}
