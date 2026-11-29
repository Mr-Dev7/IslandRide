package com.islandride.shop;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.geography.domain.Island;
import com.islandride.geography.domain.Location;
import com.islandride.geography.repository.IslandRepository;
import com.islandride.geography.repository.LocationRepository;
import com.islandride.identityaccess.domain.Role;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.repository.RoleRepository;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.inventory.domain.*;
import com.islandride.inventory.repository.VehicleCategoryRepository;
import com.islandride.inventory.repository.VehicleRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.BusinessLocation;
import com.islandride.partner.domain.BusinessLocationId;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.repository.BusinessLocationRepository;
import com.islandride.partner.repository.BusinessRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
@TestPropertySource(properties = "islandride.storage.local-root=target/test-storage")
class PublicShopCatalogIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private BusinessLocationRepository businessLocationRepository;

    @Autowired
    private IslandRepository islandRepository;

    @Autowired
    private LocationRepository locationRepository;

    @Autowired
    private VehicleCategoryRepository categoryRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Island havelockIsland;
    private Location havelockHub;
    private VehicleCategory scooterCategory;
    private Business approvedShop;
    private Business unapprovedShop;

    @BeforeEach
    void setUp() {
        havelockIsland = islandRepository.findByCode("SWARAJ")
                .or(() -> islandRepository.findByCode("HAVELOCK"))
                .orElseGet(() -> {
                    Island is = new Island();
                    is.setCode("SWARAJ");
                    is.setName("Havelock Island");
                    is.setDisplayOrder(2);
                    is.setActive(true);
                    return islandRepository.save(is);
                });

        havelockHub = locationRepository.findByIslandIdAndActiveTrue(havelockIsland.getId()).stream().findFirst()
                .orElseGet(() -> {
                    Location loc = new Location();
                    loc.setIsland(havelockIsland);
                    loc.setName("Havelock Jetty Hub");
                    loc.setCode("HVL_JETTY");
                    loc.setAddress("Havelock Jetty, Swaraj Dweep");
                    loc.setActive(true);
                    return locationRepository.save(loc);
                });

        scooterCategory = categoryRepository.findByCode("SCOOTER")
                .orElseGet(() -> {
                    VehicleCategory cat = new VehicleCategory();
                    cat.setCode("SCOOTER");
                    cat.setName("Scooters & Gearless");
                    cat.setVehicleType(VehicleType.TWO_WHEELER);
                    cat.setActive(true);
                    return categoryRepository.save(cat);
                });

        User owner = new User();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        owner.setEmail("shop_owner_" + tag + "@test.com");
        owner.setFirstName("Rajesh");
        owner.setLastName("Sharma");
        owner.setPasswordHash(passwordEncoder.encode("Pass1234!"));
        owner.setStatus(UserStatus.ACTIVE);
        Role ownerRole = roleRepository.findByName("ROLE_PARTNER_OWNER").orElseThrow();
        owner.addRole(ownerRole);
        owner = userRepository.save(owner);

        // 1. Approved Shop on Havelock
        approvedShop = new Business();
        approvedShop.setOwnerUser(owner);
        approvedShop.setLegalName("Havelock Island Rentals Pvt Ltd");
        approvedShop.setTradeName("Ocean Breeze Rentals");
        approvedShop.setPrimaryIsland(havelockIsland);
        approvedShop.setAddress("Beach Road No. 3, Havelock");
        approvedShop.setContactPhone("+919876543210");
        approvedShop.setDescription("Top scooter and bike rental provider in Havelock.");
        approvedShop.setVerificationStatus(VerificationStatus.APPROVED);
        approvedShop.setActive(true);
        approvedShop = businessRepository.save(approvedShop);

        // Link operating hub
        BusinessLocation bl = new BusinessLocation();
        bl.setId(new BusinessLocationId(approvedShop.getId(), havelockHub.getId()));
        bl.setBusiness(approvedShop);
        bl.setLocation(havelockHub);
        bl.setPrimary(true);
        bl.setPickupAvailable(true);
        bl.setReturnAvailable(true);
        businessLocationRepository.save(bl);

        // Add 1 active vehicle to Ocean Breeze Rentals
        Vehicle v1 = new Vehicle();
        v1.setBusiness(approvedShop);
        v1.setCategory(scooterCategory);
        v1.setIsland(havelockIsland);
        v1.setPickupLocation(havelockHub);
        v1.setTitle("Honda Activa 6G Scooter");
        v1.setMake("Honda");
        v1.setModel("Activa 6G");
        v1.setModelYear(2023);
        v1.setRegistrationNumber("AN01AB" + (int)(Math.random() * 9000 + 1000));
        v1.setDailyRate(new BigDecimal("500.00"));
        v1.setStatus(VehicleStatus.ACTIVE);
        v1.setFuelType(FuelType.PETROL);
        v1.setTransmissionType(TransmissionType.AUTOMATIC);
        v1.setSeatingCapacity(2);
        vehicleRepository.save(v1);

        // 2. Unapproved Shop (DRAFT)
        unapprovedShop = new Business();
        unapprovedShop.setOwnerUser(owner);
        unapprovedShop.setLegalName("Unverified Rentals");
        unapprovedShop.setTradeName("Sneaky Rentals");
        unapprovedShop.setPrimaryIsland(havelockIsland);
        unapprovedShop.setVerificationStatus(VerificationStatus.DRAFT);
        unapprovedShop.setActive(true);
        businessRepository.save(unapprovedShop);
    }

    @Test
    void listShops_enforcesDirectoryStability_andHidesUnapproved() throws Exception {
        mockMvc.perform(get("/api/v1/shops")
                        .param("islandId", havelockIsland.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.content[*].tradeName", hasItem("Ocean Breeze Rentals")))
                .andExpect(jsonPath("$.content[*].tradeName", not(hasItem("Sneaky Rentals"))));
    }

    @Test
    void getShopDetail_returnsStorefrontAndHubs() throws Exception {
        mockMvc.perform(get("/api/v1/shops/{publicId}", approvedShop.getPublicId())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicId").value(approvedShop.getPublicId()))
                .andExpect(jsonPath("$.tradeName").value("Ocean Breeze Rentals"))
                .andExpect(jsonPath("$.islandName").value(havelockIsland.getName()))
                .andExpect(jsonPath("$.vehicleCount").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.operatingHubs", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.availableCategories", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    void getShopVehicles_returnsOnlyVehiclesOfThatShop() throws Exception {
        mockMvc.perform(get("/api/v1/shops/{publicId}/vehicles", approvedShop.getPublicId())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.content[0].partnerPublicId").value(approvedShop.getPublicId()))
                .andExpect(jsonPath("$.content[0].make").value("Honda"))
                .andExpect(jsonPath("$.content[0].model").value("Activa 6G"));
    }

    @Test
    void getMarketplaceHomeOverview_returnsAggregatedPayload() throws Exception {
        mockMvc.perform(get("/api/v1/marketplace/home")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.islands", not(empty())))
                .andExpect(jsonPath("$.serviceCounts.rentalShops").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.featuredShops", not(empty())))
                .andExpect(jsonPath("$.featuredVehicles", not(empty())));
    }
}
