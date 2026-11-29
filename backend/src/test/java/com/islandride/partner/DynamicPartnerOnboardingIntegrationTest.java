package com.islandride.partner;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.core.security.JwtTokenProvider;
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
import com.islandride.partner.domain.ServiceType;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.onboarding.domain.*;
import com.islandride.partner.onboarding.dto.OnboardingDtos.*;
import com.islandride.partner.onboarding.repository.*;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.BusinessServiceRepository;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class DynamicPartnerOnboardingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private BusinessServiceRepository businessServiceRepository;

    @Autowired
    private IslandRepository islandRepository;

    @Autowired
    private jakarta.persistence.EntityManager entityManager;

    @Autowired
    private DynamicRegistrationFormRepository formRepository;

    @Autowired
    private DynamicFormFieldRepository fieldRepository;

    @Autowired
    private DynamicDocumentRequirementRepository docReqRepository;

    @Autowired
    private PartnerOnboardingApplicationRepository applicationRepository;

    @Autowired
    private PartnerOnboardingDocumentRepository onboardingDocumentRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private User adminUser;
    private User touristUser;
    private User partnerUser;
    private String adminToken;
    private String touristToken;
    private String partnerToken;
    private Island defaultIsland;

    @BeforeEach
    void setUp() {
        new TransactionTemplate(transactionManager).execute(status -> {
            Role adminRole = roleRepository.findByName(RoleType.ROLE_SUPER_ADMIN.name()).orElseGet(() -> {
                Role r = new Role();
                r.setName(RoleType.ROLE_SUPER_ADMIN.name());
                return roleRepository.save(r);
            });
            Role touristRole = roleRepository.findByName(RoleType.ROLE_TOURIST.name()).orElseGet(() -> {
                Role r = new Role();
                r.setName(RoleType.ROLE_TOURIST.name());
                return roleRepository.save(r);
            });
            Role partnerRole = roleRepository.findByName(RoleType.ROLE_PARTNER_OWNER.name()).orElseGet(() -> {
                Role r = new Role();
                r.setName(RoleType.ROLE_PARTNER_OWNER.name());
                return roleRepository.save(r);
            });

            defaultIsland = islandRepository.findByCode("PORT_BLAIR").orElseGet(() -> {
                com.islandride.geography.domain.Country country = new com.islandride.geography.domain.Country();
                country.setName("India");
                country.setIsoCode("IND");
                country.setPhoneCode("+91");
                country.setActive(true);
                entityManager.persist(country);

                com.islandride.geography.domain.State state = new com.islandride.geography.domain.State();
                state.setCountry(country);
                state.setCode("AN");
                state.setName("Andaman and Nicobar Islands");
                state.setActive(true);
                entityManager.persist(state);

                Island is = new Island();
                is.setState(state);
                is.setCode("PORT_BLAIR");
                is.setName("South Andaman");
                is.setActive(true);
                return islandRepository.save(is);
            });

            // Seed published RENTAL form in H2 if absent
            formRepository.findFirstByServiceTypeAndIsPublishedTrueOrderByVersionDesc(ServiceType.RENTAL).orElseGet(() -> {
                DynamicRegistrationForm f = new DynamicRegistrationForm();
                f.setServiceType(ServiceType.RENTAL);
                f.setTitle("Self-Drive Vehicle Rental Partner Registration");
                f.setDescription("Onboarding for rental operators in Andaman.");
                f.setVersion(1);
                f.setPublished(true);
                DynamicRegistrationForm savedF = formRepository.save(f);

                DynamicFormField f1 = new DynamicFormField();
                f1.setForm(savedF);
                f1.setFieldKey("business_years");
                f1.setLabel("Years in Vehicle Rental Business");
                f1.setFieldType(FieldType.NUMBER);
                f1.setSection(FieldSection.BUSINESS_INFO);
                f1.setMandatory(true);
                f1.setDisplayOrder(1);
                fieldRepository.save(f1);

                DynamicFormField f2 = new DynamicFormField();
                f2.setForm(savedF);
                f2.setFieldKey("emergency_phone");
                f2.setLabel("Emergency Roadside Assistance Contact");
                f2.setFieldType(FieldType.TEXT);
                f2.setSection(FieldSection.OPERATIONAL_INFO);
                f2.setMandatory(true);
                f2.setDisplayOrder(2);
                fieldRepository.save(f2);

                DynamicFormField f3 = new DynamicFormField();
                f3.setForm(savedF);
                f3.setFieldKey("operating_hubs");
                f3.setLabel("Primary Island Delivery Hubs");
                f3.setFieldType(FieldType.SELECT);
                f3.setSection(FieldSection.OPERATIONAL_INFO);
                f3.setMandatory(true);
                f3.setDisplayOrder(3);
                fieldRepository.save(f3);

                DynamicDocumentRequirement d1 = new DynamicDocumentRequirement();
                d1.setForm(savedF);
                d1.setDocumentCode("trade_license");
                d1.setTitle("Trade License");
                d1.setScope(DocumentScope.BUSINESS);
                d1.setMandatory(true);
                d1.setRequiresExpiryDate(true);
                docReqRepository.save(d1);

                DynamicDocumentRequirement d2 = new DynamicDocumentRequirement();
                d2.setForm(savedF);
                d2.setDocumentCode("owner_aadhaar");
                d2.setTitle("Owner Aadhaar");
                d2.setScope(DocumentScope.OWNER);
                d2.setMandatory(true);
                d2.setRequiresExpiryDate(false);
                docReqRepository.save(d2);

                return savedF;
            });

            // Seed published CAB form in H2 if absent
            formRepository.findFirstByServiceTypeAndIsPublishedTrueOrderByVersionDesc(ServiceType.CAB).orElseGet(() -> {
                DynamicRegistrationForm f = new DynamicRegistrationForm();
                f.setServiceType(ServiceType.CAB);
                f.setTitle("Cab Operator Registration");
                f.setVersion(1);
                f.setPublished(true);
                DynamicRegistrationForm savedF = formRepository.save(f);

                DynamicDocumentRequirement d1 = new DynamicDocumentRequirement();
                d1.setForm(savedF);
                d1.setDocumentCode("transport_permit");
                d1.setTitle("Commercial Transport Permit");
                d1.setScope(DocumentScope.VEHICLE);
                d1.setMandatory(true);
                d1.setRequiresExpiryDate(true);
                docReqRepository.save(d1);

                return savedF;
            });

            String runId = UUID.randomUUID().toString().substring(0, 8);

            adminUser = new User();
            adminUser.setEmail("admin_onb_" + runId + "@islandride.com");
            adminUser.setPasswordHash(passwordEncoder.encode("AdminPass123!"));
            adminUser.setFirstName("Super");
            adminUser.setLastName("Admin");
            adminUser.setStatus(UserStatus.ACTIVE);
            adminUser.addRole(adminRole);
            adminUser = userRepository.save(adminUser);

            touristUser = new User();
            touristUser.setEmail("tourist_onb_" + runId + "@islandride.com");
            touristUser.setPasswordHash(passwordEncoder.encode("TouristPass123!"));
            touristUser.setFirstName("Tourist");
            touristUser.setLastName("User");
            touristUser.setStatus(UserStatus.ACTIVE);
            touristUser.addRole(touristRole);
            touristUser = userRepository.save(touristUser);

            partnerUser = new User();
            partnerUser.setEmail("partner_onb_" + runId + "@islandride.com");
            partnerUser.setPasswordHash(passwordEncoder.encode("PartnerPass123!"));
            partnerUser.setFirstName("Partner");
            partnerUser.setLastName("Operator");
            partnerUser.setStatus(UserStatus.ACTIVE);
            partnerUser.addRole(partnerRole);
            partnerUser = userRepository.save(partnerUser);

            return null;
        });

        adminToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(adminUser, null));
        touristToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(touristUser, null));
        partnerToken = jwtTokenProvider.generateAccessToken(UserPrincipal.create(partnerUser, null));
    }

    @Test
    @DisplayName("Admin creates, configures and publishes dynamic form version")
    void testAdminCreateAndPublishDynamicForm() throws Exception {
        // 1. Create draft for GUIDE service
        CreateFormDraftRequest draftReq = new CreateFormDraftRequest(
                ServiceType.GUIDE,
                "Certified Island Tour Guide Registration",
                "Official onboarding for certified island guides in Andaman."
        );

        String formResp = mockMvc.perform(post("/api/v1/admin/registration-forms")
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(draftReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceType").value("GUIDE"))
                .andExpect(jsonPath("$.isPublished").value(false))
                .andReturn().getResponse().getContentAsString();

        DynamicRegistrationFormDto formDto = objectMapper.readValue(formResp, DynamicRegistrationFormDto.class);
        String formPublicId = formDto.publicId();

        // 2. Add dynamic field
        CreateFormFieldRequest fieldReq = new CreateFormFieldRequest(
                "languages_spoken",
                "Languages Spoken Fluently",
                FieldType.SELECT,
                FieldSection.OPERATIONAL_INFO,
                true,
                1,
                "Select languages",
                "Languages for guided tours",
                List.of("English", "Hindi", "Bengali", "Tamil"),
                null
        );

        mockMvc.perform(post("/api/v1/admin/registration-forms/" + formPublicId + "/fields")
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(fieldReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fieldKey").value("languages_spoken"))
                .andExpect(jsonPath("$.isMandatory").value(true));

        // 3. Add dynamic document requirement
        CreateDocumentRequirementRequest docReq = new CreateDocumentRequirementRequest(
                "guide_license",
                "Ministry of Tourism Guide License",
                "Valid guide license issued by Tourism Department",
                DocumentScope.GUIDE,
                true,
                true,
                "PDF,JPG",
                5242880L,
                1
        );

        mockMvc.perform(post("/api/v1/admin/registration-forms/" + formPublicId + "/documents")
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(docReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentCode").value("guide_license"))
                .andExpect(jsonPath("$.requiresExpiryDate").value(true));

        // 4. Publish form
        mockMvc.perform(post("/api/v1/admin/registration-forms/" + formPublicId + "/publish")
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isPublished").value(true));

        // 5. Verify public retrieval
        mockMvc.perform(get("/api/v1/registration-forms/published?serviceType=GUIDE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicId").value(formPublicId))
                .andExpect(jsonPath("$.fields[0].fieldKey").value("languages_spoken"))
                .andExpect(jsonPath("$.documentRequirements[0].documentCode").value("guide_license"));
    }

    @Test
    @DisplayName("Validation: mandatory field missing in submission is rejected")
    void testMandatoryFieldValidation() throws Exception {
        // RENTAL has seeded mandatory fields: business_years, emergency_phone, operating_hubs
        SubmitApplicationRequest request = new SubmitApplicationRequest(
                ServiceType.RENTAL,
                null,
                "Island Scooters Hub",
                "Island Scooters Hub LLP",
                "ABCDE1234F",
                "35ABCDE1234F1Z5",
                defaultIsland.getCode(),
                "Aberdeen Bazaar, Port Blair",
                "contact@islandscooters.in",
                "+919876543210",
                "Rajesh Kumar",
                "+919876543210",
                Map.of("emergency_phone", "+919876543210"), // missing business_years and operating_hubs
                List.of(
                        new SubmittedDocumentRequest("trade_license", "Trade License", "/uploads/lic.pdf", "lic.pdf", 1024L, "application/pdf", LocalDate.now(), LocalDate.now().plusYears(1)),
                        new SubmittedDocumentRequest("owner_aadhaar", "Owner Aadhaar", "/uploads/adh.pdf", "adh.pdf", 1024L, "application/pdf", LocalDate.now(), null)
                )
        );

        mockMvc.perform(post("/api/v1/partners/onboarding/apply")
                        .with(csrf())
                        .header("Authorization", "Bearer " + touristToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("Validation: mandatory document missing in submission is rejected")
    void testMandatoryDocumentValidation() throws Exception {
        SubmitApplicationRequest request = new SubmitApplicationRequest(
                ServiceType.RENTAL,
                null,
                "Island Scooters Hub",
                "Island Scooters Hub LLP",
                "ABCDE1234F",
                "35ABCDE1234F1Z5",
                defaultIsland.getCode(),
                "Aberdeen Bazaar, Port Blair",
                "contact@islandscooters.in",
                "+919876543210",
                "Rajesh Kumar",
                "+919876543210",
                Map.of(
                        "business_years", 5,
                        "emergency_phone", "+919876543210",
                        "operating_hubs", "Port Blair Airport & Jetty"
                ),
                List.of(
                        // Missing owner_aadhaar
                        new SubmittedDocumentRequest("trade_license", "Trade License", "/uploads/lic.pdf", "lic.pdf", 1024L, "application/pdf", LocalDate.now(), LocalDate.now().plusYears(1))
                )
        );

        mockMvc.perform(post("/api/v1/partners/onboarding/apply")
                        .with(csrf())
                        .header("Authorization", "Bearer " + touristToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("Validation: expired document in submission is rejected")
    void testExpiredDocumentValidation() throws Exception {
        SubmitApplicationRequest request = new SubmitApplicationRequest(
                ServiceType.RENTAL,
                null,
                "Island Scooters Hub",
                "Island Scooters Hub LLP",
                "ABCDE1234F",
                "35ABCDE1234F1Z5",
                defaultIsland.getCode(),
                "Aberdeen Bazaar, Port Blair",
                "contact@islandscooters.in",
                "+919876543210",
                "Rajesh Kumar",
                "+919876543210",
                Map.of(
                        "business_years", 5,
                        "emergency_phone", "+919876543210",
                        "operating_hubs", "Port Blair Airport & Jetty"
                ),
                List.of(
                        new SubmittedDocumentRequest("trade_license", "Trade License", "/uploads/lic.pdf", "lic.pdf", 1024L, "application/pdf", LocalDate.now(), LocalDate.now().minusDays(5)), // Expired!
                        new SubmittedDocumentRequest("owner_aadhaar", "Owner Aadhaar", "/uploads/adh.pdf", "adh.pdf", 1024L, "application/pdf", LocalDate.now(), null)
                )
        );

        mockMvc.perform(post("/api/v1/partners/onboarding/apply")
                        .with(csrf())
                        .header("Authorization", "Bearer " + touristToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("Full Lifecycle: Submit application, document replacement, admin approval, service activation and multi-service expansion")
    void testFullApplicationLifecycleAndExpansion() throws Exception {
        // 1. Tourist applies for RENTAL
        SubmitApplicationRequest request = new SubmitApplicationRequest(
                ServiceType.RENTAL,
                null,
                "Bay Island Wheels",
                "Bay Island Wheels Private Limited",
                "BAYPAN1234",
                "35BAYPAN12341Z9",
                defaultIsland.getCode(),
                "Marine Hill, Port Blair",
                "info@bayislandwheels.com",
                "+919988776655",
                "Vikram Singh",
                "+919988776655",
                Map.of(
                        "business_years", 3,
                        "emergency_phone", "+919988776655",
                        "operating_hubs", "Port Blair Airport & Jetty"
                ),
                List.of(
                        new SubmittedDocumentRequest("trade_license", "Trade License", "/uploads/bay_lic.pdf", "bay_lic.pdf", 2048L, "application/pdf", LocalDate.now(), LocalDate.now().plusYears(2)),
                        new SubmittedDocumentRequest("owner_aadhaar", "Owner Aadhaar", "/uploads/bay_adh.pdf", "bay_adh.pdf", 1024L, "application/pdf", LocalDate.now(), null)
                )
        );

        String submitResp = mockMvc.perform(post("/api/v1/partners/onboarding/apply")
                        .with(csrf())
                        .header("Authorization", "Bearer " + touristToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.serviceType").value("RENTAL"))
                .andExpect(jsonPath("$.businessPublicId").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        PartnerOnboardingApplicationDetailDto appDto = objectMapper.readValue(submitResp, PartnerOnboardingApplicationDetailDto.class);
        String appPublicId = appDto.publicId();
        String businessPublicId = appDto.businessPublicId();
        String tradeLicenseDocPublicId = appDto.documents().stream()
                .filter(d -> d.documentCode().equals("trade_license"))
                .findFirst().orElseThrow().publicId();

        // 2. Admin inspects application list
        mockMvc.perform(get("/api/v1/admin/verification/applications?serviceType=RENTAL")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].publicId").value(appPublicId));

        // 3. Admin reviews document: Request Replacement
        ReviewDocumentRequest replReq = new ReviewDocumentRequest(
                DocumentVerificationStatus.REPLACEMENT_REQUESTED,
                null,
                "Page 2 of the trade license is blurry. Please re-scan."
        );

        mockMvc.perform(post("/api/v1/admin/verification/documents/" + tradeLicenseDocPublicId + "/review")
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(replReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("REPLACEMENT_REQUESTED"))
                .andExpect(jsonPath("$.replacementInstructions").value("Page 2 of the trade license is blurry. Please re-scan."));

        // Application status should now be ADDITIONAL_INFO_REQUIRED
        mockMvc.perform(get("/api/v1/admin/verification/applications/" + appPublicId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ADDITIONAL_INFO_REQUIRED"));

        // 4. Partner re-uploads / replaces document
        ReplaceDocumentRequest replacePayload = new ReplaceDocumentRequest(
                "/uploads/bay_lic_hd.pdf",
                "bay_lic_hd.pdf",
                4096L,
                "application/pdf",
                LocalDate.now(),
                LocalDate.now().plusYears(2)
        );

        mockMvc.perform(post("/api/v1/partners/onboarding/documents/" + tradeLicenseDocPublicId + "/replace")
                        .with(csrf())
                        .header("Authorization", "Bearer " + touristToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(replacePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"))
                .andExpect(jsonPath("$.fileUrl").value("/uploads/bay_lic_hd.pdf"));

        // Application status transitioned back to UNDER_REVIEW
        mockMvc.perform(get("/api/v1/admin/verification/applications/" + appPublicId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNDER_REVIEW"));

        // 5. Admin approves both documents
        ReviewDocumentRequest approveDoc = new ReviewDocumentRequest(DocumentVerificationStatus.APPROVED, null, null);
        mockMvc.perform(post("/api/v1/admin/verification/documents/" + tradeLicenseDocPublicId + "/review")
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approveDoc)))
                .andExpect(status().isOk());

        String aadhaarDocPublicId = appDto.documents().stream()
                .filter(d -> d.documentCode().equals("owner_aadhaar"))
                .findFirst().orElseThrow().publicId();

        mockMvc.perform(post("/api/v1/admin/verification/documents/" + aadhaarDocPublicId + "/review")
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approveDoc)))
                .andExpect(status().isOk());

        // 6. Admin approves application
        ReviewApplicationRequest approveApp = new ReviewApplicationRequest(
                OnboardingApplicationStatus.APPROVED,
                null,
                "All documents verified. Welcome to IslandRide Rental Marketplace."
        );

        mockMvc.perform(post("/api/v1/admin/verification/applications/" + appPublicId + "/review")
                        .with(csrf())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approveApp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // 7. Verify Business status is now APPROVED and BusinessService is ACTIVE
        new TransactionTemplate(transactionManager).execute(status -> {
            Business business = businessRepository.findByPublicId(businessPublicId).orElseThrow();
            assertThat(business.getVerificationStatus()).isEqualTo(VerificationStatus.APPROVED);
            assertThat(business.isActive()).isTrue();
            assertThat(business.hasService(ServiceType.RENTAL)).isTrue();

            boolean bsActive = businessServiceRepository.existsByBusinessIdAndServiceTypeAndStatus(
                    business.getId(), ServiceType.RENTAL, "ACTIVE"
            );
            assertThat(bsActive).isTrue();
            return null;
        });

        // 8. Partner adds an additional service (CAB)
        AddAdditionalServiceRequest addCabReq = new AddAdditionalServiceRequest(
                businessPublicId,
                ServiceType.CAB,
                null,
                Map.of(
                        "operating_zones", "Port Blair Municipal & South Andaman",
                        "fleet_size_declared", 4
                ),
                List.of(
                        new SubmittedDocumentRequest("transport_permit", "Commercial Transport Permit", "/uploads/cab_permit.pdf", "cab_permit.pdf", 1024L, "application/pdf", LocalDate.now(), LocalDate.now().plusYears(1))
                )
        );

        mockMvc.perform(post("/api/v1/partners/onboarding/add-service")
                        .with(csrf())
                        .header("Authorization", "Bearer " + touristToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addCabReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceType").value("CAB"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.businessPublicId").value(businessPublicId));
    }
}
