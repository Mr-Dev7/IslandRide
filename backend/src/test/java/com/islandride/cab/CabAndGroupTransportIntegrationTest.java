package com.islandride.cab;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.cab.domain.CabBooking;
import com.islandride.cab.domain.CabCategory;
import com.islandride.cab.domain.CabDriver;
import com.islandride.cab.domain.CabVehicle;
import com.islandride.cab.dto.CabDtos;
import com.islandride.cab.repository.CabBookingRepository;
import com.islandride.cab.repository.CabCategoryRepository;
import com.islandride.cab.repository.CabDriverRepository;
import com.islandride.cab.repository.CabVehicleRepository;
import com.islandride.cab.service.CabBookingService;
import com.islandride.cab.service.CabCatalogService;
import com.islandride.cab.service.PartnerCabService;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
@TestPropertySource(properties = "islandride.storage.local-root=target/test-storage")
class CabAndGroupTransportIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Autowired
    private CabCategoryRepository categoryRepository;

    @Autowired
    private CabVehicleRepository vehicleRepository;

    @Autowired
    private CabDriverRepository driverRepository;

    @Autowired
    private CabBookingRepository bookingRepository;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private IslandRepository islandRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private CabCatalogService catalogService;

    @Autowired
    private CabBookingService bookingService;

    @Autowired
    private PartnerCabService partnerCabService;

    private Island testIsland;
    private Business testBusiness;
    private User touristUser;
    private CabCategory sedanCat;
    private CabCategory tempoCat;

    @BeforeEach
    void setUp() {
        testIsland = islandRepository.findByCode("PORT_BLAIR")
                .orElseGet(() -> islandRepository.findAll().stream().findFirst().orElseThrow());

        Role touristRole = roleRepository.findByName(RoleType.ROLE_TOURIST.name()).orElse(null);
        touristUser = new User();
        touristUser.setEmail("cabtourist_" + UUID.randomUUID() + "@example.com");
        touristUser.setFirstName("Rajesh");
        touristUser.setLastName("Kumar");
        touristUser.setPhone("+919876543210");
        touristUser.setStatus(UserStatus.ACTIVE);
        touristUser.setPasswordHash("hashed_pass");
        if (touristRole != null) touristUser.getRoles().add(touristRole);
        touristUser = userRepository.save(touristUser);

        testBusiness = new Business();
        testBusiness.setLegalName("Andaman Cab Express Pvt Ltd");
        testBusiness.setTradeName("Andaman Cabs & Coaches");
        testBusiness.setOwnerUser(touristUser);
        testBusiness.setPrimaryIsland(testIsland);
        testBusiness.setVerificationStatus(VerificationStatus.APPROVED);
        testBusiness = businessRepository.save(testBusiness);

        sedanCat = categoryRepository.findByCode("SEDAN")
                .orElseGet(() -> {
                    CabCategory c = new CabCategory();
                    c.setCode("SEDAN");
                    c.setName("Sedan");
                    c.setMinSeatingCapacity(1);
                    c.setMaxSeatingCapacity(4);
                    c.setLuggageCapacity(3);
                    return categoryRepository.save(c);
                });

        tempoCat = categoryRepository.findByCode("TEMPO_TRAVELLER")
                .orElseGet(() -> {
                    CabCategory c = new CabCategory();
                    c.setCode("TEMPO_TRAVELLER");
                    c.setName("Tempo Traveller");
                    c.setMinSeatingCapacity(8);
                    c.setMaxSeatingCapacity(17);
                    c.setLuggageCapacity(12);
                    return categoryRepository.save(c);
                });
    }

    @Test
    void testCabCategoriesIncludeGroupTransportBusesAndTempoTravellers() throws Exception {
        mockMvc.perform(get("/api/v1/cabs/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$[*].code", hasItems("SEDAN", "TEMPO_TRAVELLER")));
    }

    @Test
    void testAuthoritativePricingQuote() throws Exception {
        Instant pickup = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant drop = pickup.plus(8, ChronoUnit.HOURS);

        CabDtos.CabQuoteRequest quoteReq = new CabDtos.CabQuoteRequest(
                testIsland.getId(),
                "SEDAN",
                "FULL_DAY_DISPOSAL",
                "FULL_DAY",
                pickup,
                drop,
                3,
                20
        );

        mockMvc.perform(post("/api/v1/cabs/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quoteReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryCode").value("SEDAN"))
                .andExpect(jsonPath("$.baseHireAmount").value(3500.00))
                .andExpect(jsonPath("$.estimatedExtraKm").value(20))
                .andExpect(jsonPath("$.extraKmAmount").value(400.00))
                .andExpect(jsonPath("$.applicableTaxes").isNumber())
                .andExpect(jsonPath("$.totalAmount").isNumber());
    }

    @Test
    void testCreateCabBookingWithHumanReadableReference() {
        Instant pickup = Instant.now().plus(2, ChronoUnit.DAYS);
        Instant drop = pickup.plus(4, ChronoUnit.HOURS);

        CabDtos.CreateCabBookingRequest req = new CabDtos.CreateCabBookingRequest(
                testBusiness.getPublicId(),
                null,
                "TEMPO_TRAVELLER",
                testIsland.getId(),
                "AIRPORT_TRANSFER",
                "POINT_TO_POINT",
                pickup,
                drop,
                "Veer Savarkar Airport Port Blair",
                "Lamba Line, Port Blair",
                "Symphony Palms Beach Resort",
                "Havelock Island Ferry Jetty",
                "Family tour with senior citizens and 10 large luggage bags",
                12,
                10,
                "Rajesh Kumar",
                "+919876543210",
                "cabtourist@example.com"
        );

        CabDtos.CabBookingDto booking = bookingService.createBooking(touristUser.getId(), req);

        assertThat(booking).isNotNull();
        assertThat(booking.bookingReference()).matches("^IR-CAB-\\d{4}-\\d{5}$");
        assertThat(booking.categoryCode()).isEqualTo("TEMPO_TRAVELLER");
        assertThat(booking.passengerCount()).isEqualTo(12);
        assertThat(booking.totalAmount()).isGreaterThan(BigDecimal.ZERO);
    }

    @Test
    void testConcurrencyOverlapConflictRejection() {
        Instant t1 = Instant.now().plus(3, ChronoUnit.DAYS);
        Instant t2 = t1.plus(6, ChronoUnit.HOURS);

        // Register a cab vehicle and driver
        CabDtos.CabVehicleDto vehDto = partnerCabService.registerVehicle(testBusiness.getId(), new CabDtos.CreateCabVehicleRequest(
                testIsland.getId(),
                "SEDAN",
                "Maruti Dzire Tour AC",
                "Maruti Suzuki",
                "Dzire",
                2024,
                "AN01X" + (1000 + (int)(Math.random() * 8000)),
                "Silver",
                "DIESEL",
                "AC",
                4,
                3,
                BigDecimal.valueOf(3200),
                BigDecimal.valueOf(500),
                100,
                15,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(200),
                BigDecimal.valueOf(500),
                null
        ));

        CabDtos.CabDriverDto drvDto = partnerCabService.registerDriver(testBusiness.getId(), new CabDtos.CreateCabDriverRequest(
                "Suresh",
                "Rao",
                "+919876540001",
                "DL-AN-" + (10000 + (int)(Math.random() * 80000)),
                LocalDate.now().plusYears(3),
                "PB-BADGE-101",
                "English, Hindi, Tamil"
        ));

        // Create booking 1
        CabDtos.CabBookingDto bkg1 = bookingService.createBooking(touristUser.getId(), new CabDtos.CreateCabBookingRequest(
                testBusiness.getPublicId(),
                vehDto.publicId(),
                "SEDAN",
                testIsland.getId(),
                "SIGHTSEEING",
                "HALF_DAY",
                t1,
                t2,
                "Aberdeen Bazaar",
                null,
                "Corbyn's Cove Beach",
                null,
                null,
                3,
                2,
                "Rajesh",
                "+919876543210",
                "cabtourist@example.com"
        ));

        // Assign vehicle & driver to booking 1
        bookingService.assignVehicleAndDriver(bkg1.publicId(), testBusiness.getId(), vehDto.publicId(), drvDto.publicId());

        // Create booking 2 with overlapping time window: (t1 + 2 hours to t2 + 2 hours)
        Instant overlapStart = t1.plus(2, ChronoUnit.HOURS);
        Instant overlapEnd = t2.plus(2, ChronoUnit.HOURS);

        CabDtos.CabBookingDto bkg2 = bookingService.createBooking(touristUser.getId(), new CabDtos.CreateCabBookingRequest(
                testBusiness.getPublicId(),
                null,
                "SEDAN",
                testIsland.getId(),
                "JETTY_TRANSFER",
                "POINT_TO_POINT",
                overlapStart,
                overlapEnd,
                "Haddo Wharf",
                null,
                "Phoenix Bay Jetty",
                null,
                null,
                2,
                1,
                "Priya Sharma",
                "+919876543211",
                "priya@example.com"
        ));

        // Attempting to assign the SAME vehicle to booking 2 must throw an IllegalStateException with clear conflict explanation
        assertThatThrownBy(() ->
                bookingService.assignVehicleAndDriver(bkg2.publicId(), testBusiness.getId(), vehDto.publicId(), drvDto.publicId())
        ).isInstanceOf(IllegalStateException.class)
         .hasMessageContaining("already assigned to trip");
    }
}
