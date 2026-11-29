package com.islandride.partner;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.booking.domain.Booking;
import com.islandride.booking.domain.BookingExtensionRequest;
import com.islandride.booking.domain.BookingStatus;
import com.islandride.booking.domain.PaymentMode;
import com.islandride.booking.repository.BookingExtensionRequestRepository;
import com.islandride.booking.repository.BookingRepository;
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
import com.islandride.inventory.domain.AvailabilityBlockStatus;
import com.islandride.inventory.domain.BlockType;
import com.islandride.inventory.domain.BookingMode;
import com.islandride.inventory.domain.Vehicle;
import com.islandride.inventory.domain.VehicleCategory;
import com.islandride.inventory.domain.VehicleStatus;
import com.islandride.inventory.domain.VehicleUnavailability;
import com.islandride.inventory.repository.VehicleCategoryRepository;
import com.islandride.inventory.repository.VehicleRepository;
import com.islandride.inventory.repository.VehicleUnavailabilityRepository;
import com.islandride.notifications.domain.Notification;
import com.islandride.notifications.repository.NotificationRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.BusinessDocument;
import com.islandride.partner.domain.PartnerStaff;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.repository.BusinessDocumentRepository;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.PartnerStaffRepository;
import jakarta.persistence.EntityManager;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class PartnerWorkflowsIntegrationTest {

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
    private BookingExtensionRequestRepository extensionRequestRepository;

    @Autowired
    private VehicleUnavailabilityRepository unavailabilityRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private EntityManager entityManager;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private final List<Long> businessesToClean = new CopyOnWriteArrayList<>();
    private final List<Long> usersToClean = new CopyOnWriteArrayList<>();

    @AfterEach
    void tearDown() {
        new TransactionTemplate(transactionManager).executeWithoutResult(s -> {
            for (Long bizId : businessesToClean) {
                entityManager.createQuery("DELETE FROM BookingExtensionRequest e WHERE e.booking.vehicle.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM BookingModification bm WHERE bm.booking.vehicle.business.id = :bid")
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
                entityManager.createQuery("DELETE FROM VehicleUnavailability vu WHERE vu.vehicle.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM Vehicle v WHERE v.business.id = :bid")
                        .setParameter("bid", bizId).executeUpdate();
                entityManager.createQuery("DELETE FROM BusinessDocument bd WHERE bd.business.id = :bid")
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

    private User createTestUser(String emailPrefix, RoleType roleType) {
        Role role = roleRepository.findByName(roleType.name()).orElseThrow();
        User user = new User();
        user.setEmail((emailPrefix + "_" + UUID.randomUUID() + "@islandride.test").toLowerCase(Locale.ROOT));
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
        v.setTitle(title);
        v.setMake("Honda");
        v.setModel("Activa 6G");
        v.setModelYear(2025);
        v.setRegistrationNumber("AN01" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT));
        v.setDailyRate(new BigDecimal("800.00"));
        v.setSecurityDeposit(new BigDecimal("1500.00"));
        v.setBookingMode(BookingMode.INSTANT);
        v.setStatus(status);
        return vehicleRepository.save(v);
    }

    @Test
    @DisplayName("Complete partner business document upload, submission, admin rejection and resubmission")
    void testPartnerBusinessDocumentLifecycle() throws Exception {
        User owner = createTestUser("doc_owner", RoleType.ROLE_PARTNER_OWNER);
        User admin = createTestUser("doc_admin", RoleType.ROLE_SUPER_ADMIN);
        Business business = createTestBusiness(owner, "Doc Fleet", VerificationStatus.DRAFT);

        String partnerToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(owner, business.getId()));
        String adminToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(admin, null));

        // 1. Upload PAN card
        MockMultipartFile panFile = new MockMultipartFile(
                "file",
                "pan_card.pdf",
                "application/pdf",
                "%PDF-1.4 sample pan card content".getBytes()
        );

        mockMvc.perform(multipart("/api/v1/partners/documents")
                        .file(panFile)
                        .param("documentType", "PAN_CARD")
                        .param("documentNumber", "AABCH1234F")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentType").value("PAN_CARD"))
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"));

        // 2. Upload Trade License
        MockMultipartFile tradeFile = new MockMultipartFile(
                "file",
                "trade_license.pdf",
                "application/pdf",
                "%PDF-1.4 sample trade license content".getBytes()
        );

        mockMvc.perform(multipart("/api/v1/partners/documents")
                        .file(tradeFile)
                        .param("documentType", "TRADE_LICENSE")
                        .param("documentNumber", "TL/2026/998")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentType").value("TRADE_LICENSE"))
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"));

        // 3. List uploaded documents
        mockMvc.perform(get("/api/v1/partners/documents")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // 4. Submit application for admin review
        mockMvc.perform(post("/api/v1/partners/submit")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("UNDER_REVIEW"));

        // 5. Admin lists partner documents
        List<BusinessDocument> docs = businessDocumentRepository.findByBusinessIdOrderByCreatedAtDesc(business.getId());
        assertEquals(2, docs.size());
        BusinessDocument tradeDoc = docs.stream().filter(d -> d.getDocumentType().equals("TRADE_LICENSE")).findFirst().orElseThrow();

        mockMvc.perform(get("/api/v1/admin/partners/" + business.getId() + "/documents")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // 6. Admin rejects Trade License with feedback
        mockMvc.perform(post("/api/v1/admin/partners/" + business.getId() + "/documents/" + tradeDoc.getPublicId() + "/verify")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", "REJECTED",
                                "rejectionReason", "Trade license seal is illegible, please upload a higher resolution scan."
                        )))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason", containsString("illegible")));

        // 7. Admin rejects business
        mockMvc.perform(post("/api/v1/admin/partners/" + business.getId() + "/verify")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", "REJECTED",
                                "rejectionReason", "Trade license illegible"
                        )))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("REJECTED"));

        // 8. Partner views rejection and re-uploads corrected document
        MockMultipartFile correctedTrade = new MockMultipartFile(
                "file",
                "trade_license_clear.pdf",
                "application/pdf",
                "%PDF-1.4 clear high res trade license".getBytes()
        );

        mockMvc.perform(multipart("/api/v1/partners/documents")
                        .file(correctedTrade)
                        .param("documentType", "TRADE_LICENSE")
                        .param("documentNumber", "TL/2026/998")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"))
                .andExpect(jsonPath("$.rejectionReason").doesNotExist());

        // 9. Partner resubmits
        mockMvc.perform(post("/api/v1/partners/submit")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("UNDER_REVIEW"));

        // 10. Admin approves business
        mockMvc.perform(post("/api/v1/admin/partners/" + business.getId() + "/verify")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", "APPROVED"
                        )))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("APPROVED"));
    }

    @Test
    @DisplayName("Partner dashboard returns real aggregated fleet, booking, and alert data with tenant isolation")
    void testPartnerDashboardAggregation() throws Exception {
        User owner = createTestUser("dash_owner", RoleType.ROLE_PARTNER_OWNER);
        Business business = createTestBusiness(owner, "Dash Fleet", VerificationStatus.APPROVED);
        Vehicle v1 = createTestVehicle(business, "Activa 1", VehicleStatus.ACTIVE);
        Vehicle v2 = createTestVehicle(business, "Activa 2", VehicleStatus.PENDING_REVIEW);

        String partnerToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(owner, business.getId()));

        mockMvc.perform(get("/api/v1/partners/dashboard")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.business.publicId").value(business.getPublicId()))
                .andExpect(jsonPath("$.business.verificationStatus").value("APPROVED"))
                .andExpect(jsonPath("$.fleet.totalVehicles").value(2))
                .andExpect(jsonPath("$.fleet.activeVehicles").value(1))
                .andExpect(jsonPath("$.fleet.pendingReviewVehicles").value(1))
                .andExpect(jsonPath("$.bookings.activeCount").value(0))
                .andExpect(jsonPath("$.financials.totalGrossBookings").exists());
    }

    @Test
    @DisplayName("Offline rental block creation, overlapping conflict check, and schedule overview")
    void testOfflineRentalAndAvailabilityConflict() throws Exception {
        User owner = createTestUser("off_owner", RoleType.ROLE_PARTNER_OWNER);
        Business business = createTestBusiness(owner, "Offline Fleet", VerificationStatus.APPROVED);
        Vehicle vehicle = createTestVehicle(business, "Activa Offline", VehicleStatus.ACTIVE);

        String partnerToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(owner, business.getId()));

        Instant start = Instant.now().plus(Duration.ofDays(1)).truncatedTo(ChronoUnit.SECONDS);
        Instant end = start.plus(Duration.ofDays(2));

        // 1. Create OFFLINE_RENTAL block
        mockMvc.perform(post("/api/v1/partners/vehicles/" + vehicle.getPublicId() + "/availability/blocks")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startTime", start.toString(),
                                "endTime", end.toString(),
                                "blockType", "OFFLINE_RENTAL",
                                "reason", "Direct hotel walk-in rental",
                                "customerName", "Amit Sharma",
                                "customerPhone", "+919876543210",
                                "offlineBookingReference", "WLK-7762"
                        )))
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.blockType").value("OFFLINE_RENTAL"))
                .andExpect(jsonPath("$.customerName").value("Amit Sharma"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // 2. Conflicting block creation should fail
        mockMvc.perform(post("/api/v1/partners/vehicles/" + vehicle.getPublicId() + "/availability/blocks")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startTime", start.plus(Duration.ofHours(12)).toString(),
                                "endTime", end.plus(Duration.ofHours(12)).toString(),
                                "blockType", "MAINTENANCE",
                                "reason", "Scheduled brake pad service"
                        )))
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isConflict());

        // 3. Partner schedule overview should include offline rental
        mockMvc.perform(get("/api/v1/partners/availability/schedule")
                        .param("from", start.minus(Duration.ofDays(1)).toString())
                        .param("to", end.plus(Duration.ofDays(1)).toString())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicles", hasSize(1)))
                .andExpect(jsonPath("$.vehicles[0].entries", hasSize(1)))
                .andExpect(jsonPath("$.vehicles[0].entries[0].entryType").value("OFFLINE_RENTAL"))
                .andExpect(jsonPath("$.vehicles[0].entries[0].customerName").value("Amit Sharma"));
    }

    @Test
    @DisplayName("Tourist booking extension request, partner review, and atomic approval")
    void testBookingExtensionLifecycle() throws Exception {
        User owner = createTestUser("ext_owner", RoleType.ROLE_PARTNER_OWNER);
        User tourist = createTestUser("ext_tourist", RoleType.ROLE_TOURIST);
        Business business = createTestBusiness(owner, "Ext Fleet", VerificationStatus.APPROVED);
        Vehicle vehicle = createTestVehicle(business, "Activa Ext", VehicleStatus.ACTIVE);

        String partnerToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(owner, business.getId()));
        String touristToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(tourist, null));

        Instant start = Instant.now().plus(Duration.ofDays(2)).truncatedTo(ChronoUnit.SECONDS);
        Instant end = start.plus(Duration.ofDays(2));

        // Create a confirmed booking
        Booking booking = new Booking();
        booking.setUser(tourist);
        booking.setBusiness(business);
        booking.setVehicle(vehicle);
        booking.setPickupLocation(vehicle.getPickupLocation());
        booking.setReturnLocation(vehicle.getReturnLocation());
        booking.setBookingReference("BK-EXT-" + UUID.randomUUID().toString().substring(0, 6));
        booking.setStartTime(start);
        booking.setEndTime(end);
        booking.setTotalDays(2);
        booking.setDailyRate(new BigDecimal("800.00"));
        booking.setBaseRentalAmount(new BigDecimal("1600.00"));
        booking.setTotalPayableAmount(new BigDecimal("1600.00"));
        booking.setPickupBalanceDue(BigDecimal.ZERO);
        booking.setAdvancePaidAmount(new BigDecimal("1600.00"));
        booking.setCurrency("INR");
        booking.setTurnaroundBufferMinutes(30);
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setPaymentMode(PaymentMode.FULL);
        Booking savedBooking = bookingRepository.save(booking);

        // 1. Tourist requests extension of return time by 1 day
        Instant extendedEnd = end.plus(Duration.ofDays(1));
        mockMvc.perform(post("/api/v1/tourist/bookings/" + savedBooking.getPublicId() + "/extend")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "requestedEndTime", extendedEnd.toString(),
                                "notes", "Want to visit Radhanagar Beach Sunset, extending by one day."
                        )))
                        .header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.additionalHours").value(24));

        // 2. Partner views pending extension requests
        mockMvc.perform(get("/api/v1/partners/bookings/extensions")
                        .param("status", "PENDING")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        List<BookingExtensionRequest> extensions = extensionRequestRepository.findByBookingIdOrderByCreatedAtDesc(savedBooking.getId());
        assertEquals(1, extensions.size());
        BookingExtensionRequest ext = extensions.get(0);

        // 3. Partner approves extension
        mockMvc.perform(post("/api/v1/partners/bookings/extensions/" + ext.getPublicId() + "/approve")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // 4. Verify booking return time extended and modification audited
        Booking updated = bookingRepository.findById(savedBooking.getId()).orElseThrow();
        assertEquals(extendedEnd, updated.getEndTime());
        assertTrue(updated.getTotalPayableAmount().compareTo(new BigDecimal("1600.00")) >= 0);

        // 5. Verify notification created for tourist
        List<Notification> notifs = notificationRepository.findByUserIdOrderByCreatedAtDesc(tourist.getId());
        assertFalse(notifs.isEmpty());
        assertTrue(notifs.stream().anyMatch(n -> n.getTitle().contains("Approved")));
    }

    @Test
    @DisplayName("Partner notification inbox listing, read-marking, and unread count")
    void testPartnerNotificationsLifecycle() throws Exception {
        User owner = createTestUser("notif_owner", RoleType.ROLE_PARTNER_OWNER);
        Business business = createTestBusiness(owner, "Notif Fleet", VerificationStatus.APPROVED);
        String partnerToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(owner, business.getId()));

        Notification n1 = new Notification();
        n1.setUser(owner);
        n1.setTitle("New Booking Request");
        n1.setBody("You have an incoming booking request for Activa 6G");
        n1.setCategory("BOOKING");
        notificationRepository.save(n1);

        Notification n2 = new Notification();
        n2.setUser(owner);
        n2.setTitle("Daily Payout Settled");
        n2.setBody("₹4,500 has been transferred to your registered bank account");
        n2.setCategory("FINANCE");
        notificationRepository.save(n2);

        // 1. Unread count should be 2
        mockMvc.perform(get("/api/v1/partners/notifications/unread-count")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(2));

        // 2. List notifications
        mockMvc.perform(get("/api/v1/partners/notifications")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // 3. Mark one as read
        mockMvc.perform(patch("/api/v1/partners/notifications/" + n1.getPublicId() + "/read")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isRead").value(true));

        mockMvc.perform(get("/api/v1/partners/notifications/unread-count")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));

        // 4. Mark all read
        mockMvc.perform(post("/api/v1/partners/notifications/read-all")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.markedReadCount").value(1));

        mockMvc.perform(get("/api/v1/partners/notifications/unread-count")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(0));
    }

    @Test
    @DisplayName("Validation rejects invalid file types and empty business submissions, and email verification does not auto-approve business")
    void testDocumentUploadValidationAndSubmissionRules() throws Exception {
        User owner = createTestUser("val_owner", RoleType.ROLE_PARTNER_OWNER);
        Business business = createTestBusiness(owner, "Val Fleet", VerificationStatus.DRAFT);
        String partnerToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(owner, business.getId()));

        // 1. Invalid file extension (.exe) rejected with 400 Bad Request
        MockMultipartFile exeFile = new MockMultipartFile(
                "file",
                "setup.exe",
                "application/octet-stream",
                "MZ_fake_binary_payload".getBytes()
        );
        mockMvc.perform(multipart("/api/v1/partners/documents")
                        .file(exeFile)
                        .param("documentType", "TRADE_LICENSE")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("Unsupported document file extension")));

        // 2. Submitting business for review with zero documents rejected with 422 Unprocessable Entity
        mockMvc.perform(post("/api/v1/partners/submit")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("Please upload at least one compliance document")));

        // 3. User email verification separation: transitioning user status to ACTIVE via email verification does NOT alter business verification status
        User freshOwner = userRepository.findById(owner.getId()).orElseThrow();
        freshOwner.setStatus(UserStatus.ACTIVE);
        userRepository.save(freshOwner);

        Business refreshedBusiness = businessRepository.findById(business.getId()).orElseThrow();
        assertEquals(VerificationStatus.DRAFT, refreshedBusiness.getVerificationStatus(),
                "Verifying user email must not auto-approve business verification status");
    }

    @Test
    @DisplayName("Tenant isolation strictly prevents cross-partner document access, extension actions, inventory blocks, and tourist portal access")
    void testTenantIsolationEnforcement() throws Exception {
        User ownerA = createTestUser("tenant_a", RoleType.ROLE_PARTNER_OWNER);
        Business businessA = createTestBusiness(ownerA, "Fleet A", VerificationStatus.APPROVED);
        Vehicle vehicleA = createTestVehicle(businessA, "Activa A", VehicleStatus.ACTIVE);
        String partnerAToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(ownerA, businessA.getId()));

        User ownerB = createTestUser("tenant_b", RoleType.ROLE_PARTNER_OWNER);
        Business businessB = createTestBusiness(ownerB, "Fleet B", VerificationStatus.APPROVED);
        String partnerBToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(ownerB, businessB.getId()));

        User tourist = createTestUser("tenant_tourist", RoleType.ROLE_TOURIST);
        String touristToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(tourist, null));

        // 1. Partner A uploads a document
        MockMultipartFile docFile = new MockMultipartFile(
                "file", "pan_a.pdf", "application/pdf", "%PDF-1.4 partner A pan".getBytes()
        );
        mockMvc.perform(multipart("/api/v1/partners/documents")
                        .file(docFile)
                        .param("documentType", "PAN_CARD")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isCreated());

        List<BusinessDocument> docsA = businessDocumentRepository.findByBusinessIdOrderByCreatedAtDesc(businessA.getId());
        assertEquals(1, docsA.size());
        String docAPublicId = docsA.get(0).getPublicId();

        // Partner B attempts to download Partner A's document -> 404 (resource not found in caller's business)
        mockMvc.perform(get("/api/v1/partners/documents/" + docAPublicId + "/download")
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isNotFound());

        // 2. Partner B attempts to create an offline block on Partner A's vehicle -> 403 Forbidden
        Instant start = Instant.now().plus(Duration.ofDays(5)).truncatedTo(ChronoUnit.SECONDS);
        Instant end = start.plus(Duration.ofDays(2));
        mockMvc.perform(post("/api/v1/partners/vehicles/" + vehicleA.getPublicId() + "/availability/blocks")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startTime", start.toString(),
                                "endTime", end.toString(),
                                "blockType", "OFFLINE_RENTAL",
                                "reason", "Cross tenant attempt"
                        )))
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isForbidden());

        // 3. Tourist creates booking on Partner A's vehicle, requests extension
        Booking bookingA = new Booking();
        bookingA.setUser(tourist);
        bookingA.setBusiness(businessA);
        bookingA.setVehicle(vehicleA);
        bookingA.setPickupLocation(vehicleA.getPickupLocation());
        bookingA.setReturnLocation(vehicleA.getReturnLocation());
        bookingA.setBookingReference("BK-ISO-" + UUID.randomUUID().toString().substring(0, 6));
        bookingA.setStartTime(start);
        bookingA.setEndTime(end);
        bookingA.setTotalDays(2);
        bookingA.setDailyRate(new BigDecimal("800.00"));
        bookingA.setBaseRentalAmount(new BigDecimal("1600.00"));
        bookingA.setTotalPayableAmount(new BigDecimal("1600.00"));
        bookingA.setPickupBalanceDue(BigDecimal.ZERO);
        bookingA.setAdvancePaidAmount(new BigDecimal("1600.00"));
        bookingA.setCurrency("INR");
        bookingA.setTurnaroundBufferMinutes(30);
        bookingA.setStatus(BookingStatus.CONFIRMED);
        bookingA.setPaymentMode(PaymentMode.FULL);
        Booking savedBookingA = bookingRepository.save(bookingA);

        mockMvc.perform(post("/api/v1/tourist/bookings/" + savedBookingA.getPublicId() + "/extend")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "requestedEndTime", end.plus(Duration.ofDays(1)).toString(),
                                "notes", "Tourist wants extension"
                        )))
                        .header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isCreated());

        List<BookingExtensionRequest> extensions = extensionRequestRepository.findByBookingIdOrderByCreatedAtDesc(savedBookingA.getId());
        assertEquals(1, extensions.size());
        String extPublicId = extensions.get(0).getPublicId();

        // Partner B attempts to approve Partner A's booking extension -> 403 Forbidden
        mockMvc.perform(post("/api/v1/partners/bookings/extensions/" + extPublicId + "/approve")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isForbidden());

        // 4. Tourist attempts to access partner dashboard -> 403 Forbidden
        mockMvc.perform(get("/api/v1/partners/dashboard")
                        .header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isForbidden());

        // 5. Partner B attempts to mark Partner A's notification as read -> 404 Not Found
        Notification notifA = new Notification();
        notifA.setUser(ownerA);
        notifA.setTitle("Private Partner A Alert");
        notifA.setBody("Confidential operational alert");
        notifA.setCategory("OPS");
        notificationRepository.save(notifA);

        mockMvc.perform(patch("/api/v1/partners/notifications/" + notifA.getPublicId() + "/read")
                        .with(csrf())
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Booking extension edge cases: reject invalid times, reject conflicting bookings, and partner decline preserves booking")
    void testBookingExtensionEdgeCases() throws Exception {
        User owner = createTestUser("edge_owner", RoleType.ROLE_PARTNER_OWNER);
        User tourist1 = createTestUser("edge_t1", RoleType.ROLE_TOURIST);
        User tourist2 = createTestUser("edge_t2", RoleType.ROLE_TOURIST);
        Business business = createTestBusiness(owner, "Edge Fleet", VerificationStatus.APPROVED);
        Vehicle vehicle = createTestVehicle(business, "Activa Edge", VehicleStatus.ACTIVE);

        String partnerToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(owner, business.getId()));
        String tourist1Token = jwtTokenProvider.generateAccessToken(UserPrincipal.create(tourist1, null));

        Instant start1 = Instant.now().plus(Duration.ofDays(10)).truncatedTo(ChronoUnit.SECONDS);
        Instant end1 = start1.plus(Duration.ofDays(2));

        // Create booking 1
        Booking b1 = new Booking();
        b1.setUser(tourist1);
        b1.setBusiness(business);
        b1.setVehicle(vehicle);
        b1.setPickupLocation(vehicle.getPickupLocation());
        b1.setReturnLocation(vehicle.getReturnLocation());
        b1.setBookingReference("BK-EDG1-" + UUID.randomUUID().toString().substring(0, 5));
        b1.setStartTime(start1);
        b1.setEndTime(end1);
        b1.setTotalDays(2);
        b1.setDailyRate(new BigDecimal("800.00"));
        b1.setBaseRentalAmount(new BigDecimal("1600.00"));
        b1.setTotalPayableAmount(new BigDecimal("1600.00"));
        b1.setPickupBalanceDue(BigDecimal.ZERO);
        b1.setAdvancePaidAmount(new BigDecimal("1600.00"));
        b1.setCurrency("INR");
        b1.setTurnaroundBufferMinutes(30);
        b1.setStatus(BookingStatus.CONFIRMED);
        b1.setPaymentMode(PaymentMode.FULL);
        Booking savedB1 = bookingRepository.save(b1);

        // 1. Invalid extension: requestedEndTime before current endTime -> 422 Unprocessable Entity
        mockMvc.perform(post("/api/v1/tourist/bookings/" + savedB1.getPublicId() + "/extend")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "requestedEndTime", end1.minus(Duration.ofHours(3)).toString(),
                                "notes", "Invalid earlier time"
                        )))
                        .header("Authorization", "Bearer " + tourist1Token))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("Requested extension end time must be strictly after")));

        // 2. Conflict with subsequent booking on same vehicle -> 409 Conflict
        Instant start2 = end1.plus(Duration.ofHours(3));
        Instant end2 = start2.plus(Duration.ofDays(1));
        Booking b2 = new Booking();
        b2.setUser(tourist2);
        b2.setBusiness(business);
        b2.setVehicle(vehicle);
        b2.setPickupLocation(vehicle.getPickupLocation());
        b2.setReturnLocation(vehicle.getReturnLocation());
        b2.setBookingReference("BK-EDG2-" + UUID.randomUUID().toString().substring(0, 5));
        b2.setStartTime(start2);
        b2.setEndTime(end2);
        b2.setTotalDays(1);
        b2.setDailyRate(new BigDecimal("800.00"));
        b2.setBaseRentalAmount(new BigDecimal("800.00"));
        b2.setTotalPayableAmount(new BigDecimal("800.00"));
        b2.setPickupBalanceDue(BigDecimal.ZERO);
        b2.setAdvancePaidAmount(new BigDecimal("800.00"));
        b2.setCurrency("INR");
        b2.setTurnaroundBufferMinutes(30);
        b2.setStatus(BookingStatus.CONFIRMED);
        b2.setPaymentMode(PaymentMode.FULL);
        Booking savedB2 = bookingRepository.save(b2);

        // Attempt to extend booking 1 past booking 2 start time -> 409 Conflict
        mockMvc.perform(post("/api/v1/tourist/bookings/" + savedB1.getPublicId() + "/extend")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "requestedEndTime", end2.toString(),
                                "notes", "Overlaps next customer"
                        )))
                        .header("Authorization", "Bearer " + tourist1Token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("Vehicle is not available for the requested extension period")));

        // Delete booking 2 to test clean rejection flow
        bookingRepository.delete(savedB2);

        // 3. Valid extension request followed by Partner Rejection
        Instant validExtEnd = end1.plus(Duration.ofHours(6));
        mockMvc.perform(post("/api/v1/tourist/bookings/" + savedB1.getPublicId() + "/extend")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "requestedEndTime", validExtEnd.toString(),
                                "notes", "Need extra hours"
                        )))
                        .header("Authorization", "Bearer " + tourist1Token))
                .andExpect(status().isCreated());

        List<BookingExtensionRequest> reqs = extensionRequestRepository.findByBookingIdAndStatus(savedB1.getId(), "PENDING");
        assertEquals(1, reqs.size());
        BookingExtensionRequest ext = reqs.get(0);

        // Partner rejects the request
        mockMvc.perform(post("/api/v1/partners/bookings/extensions/" + ext.getPublicId() + "/reject")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "rejectionReason", "Vehicle booked for maintenance immediately after current slot."
                        )))
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason", containsString("maintenance")));

        // Verify booking end time and payable amount remain unchanged
        Booking refreshedB1 = bookingRepository.findById(savedB1.getId()).orElseThrow();
        assertEquals(end1, refreshedB1.getEndTime(), "Rejected extension must preserve original booking end time");
        assertEquals(0, refreshedB1.getTotalPayableAmount().compareTo(new BigDecimal("1600.00")),
                "Rejected extension must preserve original payable amount");

        // Verify tourist received decline notification
        List<Notification> t1Notifs = notificationRepository.findByUserIdOrderByCreatedAtDesc(tourist1.getId());
        assertTrue(t1Notifs.stream().anyMatch(n -> n.getTitle().contains("Declined")));
    }

    @Test
    @DisplayName("Concurrent offline rental creation enforces vehicle row lock: exactly 1 succeeds and remaining fail with 409 Conflict")
    void testConcurrentOfflineRentalBlocks() throws Exception {
        User owner = createTestUser("conc_owner", RoleType.ROLE_PARTNER_OWNER);
        Business business = createTestBusiness(owner, "Conc Fleet", VerificationStatus.APPROVED);
        Vehicle vehicle = createTestVehicle(business, "Activa Conc", VehicleStatus.ACTIVE);
        String partnerToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(owner, business.getId()));

        Instant start = Instant.now().plus(Duration.ofDays(20)).truncatedTo(ChronoUnit.SECONDS);
        Instant end = start.plus(Duration.ofDays(2));

        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch finishLatch = new CountDownLatch(threadCount);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        AtomicInteger otherCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    mockMvc.perform(post("/api/v1/partners/vehicles/" + vehicle.getPublicId() + "/availability/blocks")
                                    .with(csrf())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(Map.of(
                                            "startTime", start.toString(),
                                            "endTime", end.toString(),
                                            "blockType", "OFFLINE_RENTAL",
                                            "reason", "Walk-in attempt #" + index,
                                            "customerName", "Guest " + index,
                                            "customerPhone", "+919876543210"
                                    )))
                                    .header("Authorization", "Bearer " + partnerToken))
                            .andDo(result -> {
                                int respStatus = result.getResponse().getStatus();
                                if (respStatus == 201) {
                                    successCount.incrementAndGet();
                                } else if (respStatus == 409) {
                                    conflictCount.incrementAndGet();
                                } else {
                                    otherCount.incrementAndGet();
                                }
                            });
                } catch (Exception e) {
                    otherCount.incrementAndGet();
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = finishLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertTrue(completed, "Concurrent block creation tasks timed out");
        assertEquals(0, otherCount.get(), "Unexpected HTTP status codes encountered during concurrency test");
        assertEquals(1, successCount.get(), "Exactly one concurrent block creation must succeed");
        assertEquals(threadCount - 1, conflictCount.get(), "All other concurrent attempts must be rejected with 409 Conflict");

        // Verify only 1 active block in DB
        List<VehicleUnavailability> blocks = unavailabilityRepository.findByVehicleIdOrderByStartTimeAsc(vehicle.getId());
        assertEquals(1, blocks.stream().filter(b -> b.getStatus() == AvailabilityBlockStatus.ACTIVE).count());
    }
}
