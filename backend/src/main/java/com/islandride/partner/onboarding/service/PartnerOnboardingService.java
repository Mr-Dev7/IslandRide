package com.islandride.partner.onboarding.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.islandride.administration.service.AuditLogService;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.geography.domain.Island;
import com.islandride.geography.repository.IslandRepository;
import com.islandride.identityaccess.domain.Role;
import com.islandride.identityaccess.domain.RoleType;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.repository.RoleRepository;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.notifications.service.NotificationDispatchService;
import com.islandride.partner.domain.*;
import com.islandride.partner.onboarding.domain.*;
import com.islandride.partner.onboarding.dto.OnboardingDtos.*;
import com.islandride.partner.onboarding.repository.*;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.PartnerStaffRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class PartnerOnboardingService {

    private static final Logger log = LoggerFactory.getLogger(PartnerOnboardingService.class);

    private final DynamicRegistrationFormRepository formRepository;
    private final DynamicFormFieldRepository fieldRepository;
    private final DynamicDocumentRequirementRepository documentRequirementRepository;
    private final PartnerOnboardingApplicationRepository applicationRepository;
    private final PartnerOnboardingDocumentRepository onboardingDocumentRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final BusinessRepository businessRepository;
    private final PartnerStaffRepository partnerStaffRepository;
    private final IslandRepository islandRepository;
    private final AuditLogService auditLogService;
    private final NotificationDispatchService notificationDispatchService;
    private final DynamicFormBuilderService formBuilderService;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    public PartnerOnboardingService(DynamicRegistrationFormRepository formRepository,
                                    DynamicFormFieldRepository fieldRepository,
                                    DynamicDocumentRequirementRepository documentRequirementRepository,
                                    PartnerOnboardingApplicationRepository applicationRepository,
                                    PartnerOnboardingDocumentRepository onboardingDocumentRepository,
                                    UserRepository userRepository,
                                    RoleRepository roleRepository,
                                    BusinessRepository businessRepository,
                                    PartnerStaffRepository partnerStaffRepository,
                                    IslandRepository islandRepository,
                                    AuditLogService auditLogService,
                                    NotificationDispatchService notificationDispatchService,
                                    DynamicFormBuilderService formBuilderService) {
        this.formRepository = formRepository;
        this.fieldRepository = fieldRepository;
        this.documentRequirementRepository = documentRequirementRepository;
        this.applicationRepository = applicationRepository;
        this.onboardingDocumentRepository = onboardingDocumentRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.businessRepository = businessRepository;
        this.partnerStaffRepository = partnerStaffRepository;
        this.islandRepository = islandRepository;
        this.auditLogService = auditLogService;
        this.notificationDispatchService = notificationDispatchService;
        this.formBuilderService = formBuilderService;
    }

    @Transactional
    public PartnerOnboardingApplicationDetailDto submitApplication(Long userId, SubmitApplicationRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        // 1. Resolve Form Version
        DynamicRegistrationForm form;
        if (request.formPublicId() != null && !request.formPublicId().isBlank()) {
            form = formRepository.findByPublicId(request.formPublicId().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Registration form not found: " + request.formPublicId()));
        } else {
            form = formRepository.findFirstByServiceTypeAndIsPublishedTrueOrderByVersionDesc(request.serviceType())
                    .orElseThrow(() -> new BusinessRuleException("No published registration form available for service: " + request.serviceType()));
        }

        if (!form.isPublished()) {
            throw new BusinessRuleException("The requested registration form is not active or published.");
        }

        // 2. Validate Dynamic Fields
        Map<String, Object> fieldValues = request.fieldValues() != null ? request.fieldValues() : Collections.emptyMap();
        validateSubmittedFields(form, fieldValues);

        // 3. Validate Documents
        List<SubmittedDocumentRequest> documents = request.documents() != null ? request.documents() : Collections.emptyList();
        validateSubmittedDocuments(form, documents);

        // 4. Resolve or Create Business Entity
        Business business = businessRepository.findByOwnerUserId(user.getId()).orElse(null);
        if (business == null) {
            business = createNewBusiness(user, request);
        }

        // Ensure user has ROLE_PARTNER_OWNER
        assignPartnerRoleIfMissing(user);

        // 5. Create Onboarding Application Record
        PartnerOnboardingApplication application = new PartnerOnboardingApplication();
        String appRef = generateApplicationReference(request.serviceType());
        application.setApplicationReference(appRef);
        application.setApplicantUser(user);
        application.setBusiness(business);
        application.setServiceType(request.serviceType());
        application.setFormVersion(form);
        application.setFormVersionNumber(form.getVersion());
        application.setStatus(OnboardingApplicationStatus.SUBMITTED);
        application.setSubmittedFieldsJson(serializeFields(fieldValues));
        application.setSubmittedAt(Instant.now());

        PartnerOnboardingApplication savedApp = applicationRepository.save(application);

        // 6. Save Uploaded Documents
        Map<String, DynamicDocumentRequirement> reqMap = new HashMap<>();
        form.getDocumentRequirements().forEach(r -> reqMap.put(r.getDocumentCode().toLowerCase(), r));

        List<PartnerOnboardingDocument> savedDocs = new ArrayList<>();
        for (SubmittedDocumentRequest docReq : documents) {
            PartnerOnboardingDocument doc = new PartnerOnboardingDocument();
            doc.setApplication(savedApp);
            doc.setDocumentCode(docReq.documentCode().trim());
            doc.setDocumentTitle(docReq.documentTitle().trim());
            doc.setFileUrl(docReq.fileUrl().trim());
            doc.setFileName(docReq.fileName());
            doc.setFileSizeBytes(docReq.fileSizeBytes());
            doc.setContentType(docReq.contentType());
            doc.setIssueDate(docReq.issueDate());
            doc.setExpiryDate(docReq.expiryDate());
            doc.setVerificationStatus(DocumentVerificationStatus.PENDING);

            DynamicDocumentRequirement matchedReq = reqMap.get(docReq.documentCode().trim().toLowerCase());
            if (matchedReq != null) {
                doc.setDocumentRequirement(matchedReq);
            }

            savedDocs.add(onboardingDocumentRepository.save(doc));
        }
        savedApp.getDocuments().addAll(savedDocs);

        // 7. Audit & In-App Notification
        auditLogService.record(
                user.getId(),
                "SUBMIT_ONBOARDING_APPLICATION",
                "PartnerOnboardingApplication",
                savedApp.getPublicId(),
                null,
                Map.of(
                        "reference", savedApp.getApplicationReference(),
                        "serviceType", savedApp.getServiceType().name(),
                        "formVersion", savedApp.getFormVersionNumber(),
                        "documentsCount", savedDocs.size()
                )
        );

        notificationDispatchService.sendInAppNotification(
                user.getId(),
                "Application Received: " + savedApp.getApplicationReference(),
                "Your registration application for " + savedApp.getServiceType().name() + " has been submitted for verification.",
                "ONBOARDING",
                savedApp.getPublicId(),
                "/partner/verification"
        );

        log.info("Partner onboarding application {} submitted by user {} for service {}",
                savedApp.getApplicationReference(), user.getId(), savedApp.getServiceType());

        return toDetailDto(savedApp);
    }

    @Transactional
    public PartnerOnboardingApplicationDetailDto submitAdditionalService(Long userId, AddAdditionalServiceRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        Business business = businessRepository.findByPublicId(request.businessPublicId())
                .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + request.businessPublicId()));

        if (!business.getOwnerUser().getId().equals(user.getId())) {
            throw new BusinessRuleException("You do not have permission to add services to this business.");
        }

        // Check if application already exists for this service in active or pending states
        boolean exists = applicationRepository.existsByBusinessIdAndServiceTypeAndStatusIn(
                business.getId(),
                request.serviceType(),
                List.of(
                        OnboardingApplicationStatus.SUBMITTED,
                        OnboardingApplicationStatus.UNDER_REVIEW,
                        OnboardingApplicationStatus.PARTIALLY_VERIFIED,
                        OnboardingApplicationStatus.APPROVED
                )
        );
        if (exists) {
            throw new BusinessRuleException("An application or active registration already exists for service: " + request.serviceType());
        }

        // Resolve Form
        DynamicRegistrationForm form;
        if (request.formPublicId() != null && !request.formPublicId().isBlank()) {
            form = formRepository.findByPublicId(request.formPublicId().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Registration form not found: " + request.formPublicId()));
        } else {
            form = formRepository.findFirstByServiceTypeAndIsPublishedTrueOrderByVersionDesc(request.serviceType())
                    .orElseThrow(() -> new BusinessRuleException("No published form available for service: " + request.serviceType()));
        }

        Map<String, Object> fieldValues = request.fieldValues() != null ? request.fieldValues() : Collections.emptyMap();
        validateSubmittedFields(form, fieldValues);

        List<SubmittedDocumentRequest> documents = request.documents() != null ? request.documents() : Collections.emptyList();
        validateSubmittedDocuments(form, documents);

        PartnerOnboardingApplication application = new PartnerOnboardingApplication();
        String appRef = generateApplicationReference(request.serviceType());
        application.setApplicationReference(appRef);
        application.setApplicantUser(user);
        application.setBusiness(business);
        application.setServiceType(request.serviceType());
        application.setFormVersion(form);
        application.setFormVersionNumber(form.getVersion());
        application.setStatus(OnboardingApplicationStatus.SUBMITTED);
        application.setSubmittedFieldsJson(serializeFields(fieldValues));
        application.setSubmittedAt(Instant.now());

        PartnerOnboardingApplication savedApp = applicationRepository.save(application);

        Map<String, DynamicDocumentRequirement> reqMap = new HashMap<>();
        form.getDocumentRequirements().forEach(r -> reqMap.put(r.getDocumentCode().toLowerCase(), r));

        List<PartnerOnboardingDocument> savedDocs = new ArrayList<>();
        for (SubmittedDocumentRequest docReq : documents) {
            PartnerOnboardingDocument doc = new PartnerOnboardingDocument();
            doc.setApplication(savedApp);
            doc.setDocumentCode(docReq.documentCode().trim());
            doc.setDocumentTitle(docReq.documentTitle().trim());
            doc.setFileUrl(docReq.fileUrl().trim());
            doc.setFileName(docReq.fileName());
            doc.setFileSizeBytes(docReq.fileSizeBytes());
            doc.setContentType(docReq.contentType());
            doc.setIssueDate(docReq.issueDate());
            doc.setExpiryDate(docReq.expiryDate());
            doc.setVerificationStatus(DocumentVerificationStatus.PENDING);

            DynamicDocumentRequirement matchedReq = reqMap.get(docReq.documentCode().trim().toLowerCase());
            if (matchedReq != null) {
                doc.setDocumentRequirement(matchedReq);
            }

            savedDocs.add(onboardingDocumentRepository.save(doc));
        }
        savedApp.getDocuments().addAll(savedDocs);

        auditLogService.record(
                user.getId(),
                "ADD_SERVICE_APPLICATION",
                "PartnerOnboardingApplication",
                savedApp.getPublicId(),
                null,
                Map.of(
                        "reference", savedApp.getApplicationReference(),
                        "businessPublicId", business.getPublicId(),
                        "serviceType", savedApp.getServiceType().name()
                )
        );

        notificationDispatchService.sendInAppNotification(
                user.getId(),
                "Service Expansion Application: " + savedApp.getApplicationReference(),
                "Your application to expand into " + savedApp.getServiceType().name() + " has been submitted.",
                "ONBOARDING",
                savedApp.getPublicId(),
                "/partner/verification"
        );

        return toDetailDto(savedApp);
    }

    @Transactional
    public PartnerOnboardingDocumentDto replaceDocument(String docPublicId, Long userId, ReplaceDocumentRequest request) {
        PartnerOnboardingDocument doc = onboardingDocumentRepository.findByPublicId(docPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + docPublicId));

        if (!doc.getApplication().getApplicantUser().getId().equals(userId)) {
            throw new BusinessRuleException("You do not have permission to modify this document.");
        }

        doc.setFileUrl(request.fileUrl().trim());
        doc.setFileName(request.fileName());
        doc.setFileSizeBytes(request.fileSizeBytes());
        doc.setContentType(request.contentType());
        doc.setIssueDate(request.issueDate());
        doc.setExpiryDate(request.expiryDate());
        doc.setVerificationStatus(DocumentVerificationStatus.PENDING);
        doc.setRejectionReason(null);
        doc.setReplacementInstructions(null);

        PartnerOnboardingDocument updated = onboardingDocumentRepository.save(doc);

        PartnerOnboardingApplication app = doc.getApplication();
        if (app.getStatus() == OnboardingApplicationStatus.ADDITIONAL_INFO_REQUIRED) {
            app.setStatus(OnboardingApplicationStatus.UNDER_REVIEW);
            applicationRepository.save(app);
        }

        auditLogService.record(
                userId,
                "REPLACE_ONBOARDING_DOCUMENT",
                "PartnerOnboardingDocument",
                docPublicId,
                null,
                Map.of("documentCode", doc.getDocumentCode(), "fileUrl", doc.getFileUrl())
        );

        return toDocumentDto(updated);
    }

    @Transactional(readOnly = true)
    public Page<PartnerOnboardingApplicationSummaryDto> getMyApplications(Long userId, Pageable pageable) {
        return applicationRepository.findByApplicantUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(this::toSummaryDto);
    }

    @Transactional(readOnly = true)
    public PartnerOnboardingApplicationDetailDto getApplicationDetail(String publicId, Long userId, boolean isAdmin) {
        PartnerOnboardingApplication app = applicationRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + publicId));

        if (!isAdmin && !app.getApplicantUser().getId().equals(userId)) {
            throw new BusinessRuleException("You are not authorized to view this application.");
        }

        return toDetailDto(app);
    }

    // -------------------------------------------------------------------------
    // Helper validations
    // -------------------------------------------------------------------------

    private void validateSubmittedFields(DynamicRegistrationForm form, Map<String, Object> fieldValues) {
        for (DynamicFormField field : form.getFields()) {
            Object val = fieldValues.get(field.getFieldKey());
            if (field.isMandatory()) {
                if (val == null || (val instanceof String s && s.trim().isEmpty())) {
                    throw new BusinessRuleException("Mandatory field missing: " + field.getLabel() + " (" + field.getFieldKey() + ")");
                }
            }

            if (val != null && field.getValidationRegex() != null && !field.getValidationRegex().isBlank()) {
                String strVal = String.valueOf(val).trim();
                if (!Pattern.matches(field.getValidationRegex(), strVal)) {
                    throw new BusinessRuleException("Field '" + field.getLabel() + "' does not match required format.");
                }
            }
        }
    }

    private void validateSubmittedDocuments(DynamicRegistrationForm form, List<SubmittedDocumentRequest> documents) {
        Map<String, SubmittedDocumentRequest> submittedMap = new HashMap<>();
        documents.forEach(d -> submittedMap.put(d.documentCode().toLowerCase(), d));

        for (DynamicDocumentRequirement req : form.getDocumentRequirements()) {
            SubmittedDocumentRequest submitted = submittedMap.get(req.getDocumentCode().toLowerCase());
            if (req.isMandatory() && submitted == null) {
                throw new BusinessRuleException("Mandatory document missing: " + req.getTitle() + " (" + req.getDocumentCode() + ")");
            }

            if (submitted != null && req.isRequiresExpiryDate()) {
                if (submitted.expiryDate() == null) {
                    throw new BusinessRuleException("Expiry date is required for document: " + req.getTitle());
                }
                if (submitted.expiryDate().isBefore(LocalDate.now())) {
                    throw new BusinessRuleException("Document " + req.getTitle() + " has already expired on " + submitted.expiryDate());
                }
            }
        }
    }

    private Business createNewBusiness(User user, SubmitApplicationRequest request) {
        Business b = new Business();
        b.setOwnerUser(user);
        String trade = request.businessName() != null && !request.businessName().isBlank()
                ? request.businessName().trim()
                : (request.legalName() != null ? request.legalName().trim() : user.getFullName());
        String legal = request.legalName() != null && !request.legalName().isBlank()
                ? request.legalName().trim()
                : trade;

        b.setTradeName(trade);
        b.setLegalName(legal);
        b.setVerificationStatus(VerificationStatus.DRAFT);
        b.setCommissionRate(new BigDecimal("4.00"));

        if (request.registrationNumber() != null && !request.registrationNumber().isBlank()) {
            b.setPanNumber(request.registrationNumber().trim());
        }
        if (request.taxNumber() != null && !request.taxNumber().isBlank()) {
            b.setGstin(request.taxNumber().trim());
        }

        // Island resolution
        Island island = null;
        if (request.islandCode() != null && !request.islandCode().isBlank()) {
            island = islandRepository.findByCode(request.islandCode().trim()).orElse(null);
        }
        if (island == null) {
            island = islandRepository.findByCode("PORT_BLAIR").orElseGet(() -> islandRepository.findAll().stream().findFirst().orElse(null));
        }
        b.setPrimaryIsland(island);

        Business saved = businessRepository.save(b);

        // Staff record for owner
        PartnerStaff staff = new PartnerStaff();
        staff.setBusiness(saved);
        staff.setUser(user);
        staff.setRoleInBusiness("OWNER");
        staff.setActive(true);
        staff.setCanRecordHandover(true);
        staff.setCanCollectOfflinePayments(true);
        staff.setCanMarkNoShow(true);
        partnerStaffRepository.save(staff);

        return saved;
    }

    private void assignPartnerRoleIfMissing(User user) {
        Role partnerOwnerRole = roleRepository.findByName(RoleType.ROLE_PARTNER_OWNER.name()).orElse(null);
        if (partnerOwnerRole != null && !user.getRoles().contains(partnerOwnerRole)) {
            user.addRole(partnerOwnerRole);
            userRepository.save(user);
        }
    }

    private String generateApplicationReference(ServiceType serviceType) {
        int rand = (int) (Math.random() * 9000 + 1000);
        return "APP-" + serviceType.name() + "-" + (System.currentTimeMillis() % 1000000) + "-" + rand;
    }

    private String serializeFields(Map<String, Object> fields) {
        if (fields == null || fields.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(fields);
        } catch (Exception e) {
            log.warn("Failed to serialize submitted fields: {}", e.getMessage());
            return "{}";
        }
    }

    private Map<String, Object> deserializeFields(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("Failed to deserialize submitted fields: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    public PartnerOnboardingApplicationSummaryDto toSummaryDto(PartnerOnboardingApplication app) {
        int total = app.getDocuments().size();
        int pending = (int) app.getDocuments().stream().filter(d -> d.getVerificationStatus() == DocumentVerificationStatus.PENDING).count();
        int approved = (int) app.getDocuments().stream().filter(d -> d.getVerificationStatus() == DocumentVerificationStatus.APPROVED).count();
        int rejected = (int) app.getDocuments().stream().filter(d -> d.getVerificationStatus() == DocumentVerificationStatus.REJECTED || d.getVerificationStatus() == DocumentVerificationStatus.REPLACEMENT_REQUESTED).count();

        return new PartnerOnboardingApplicationSummaryDto(
                app.getPublicId(),
                app.getApplicationReference(),
                app.getApplicantUser().getId(),
                app.getApplicantUser().getFullName(),
                app.getApplicantUser().getEmail(),
                app.getBusiness() != null ? app.getBusiness().getPublicId() : null,
                app.getBusiness() != null ? app.getBusiness().getTradeName() : null,
                app.getServiceType(),
                app.getFormVersionNumber(),
                app.getStatus(),
                total,
                pending,
                approved,
                rejected,
                app.getSubmittedAt(),
                app.getReviewedAt()
        );
    }

    public PartnerOnboardingApplicationDetailDto toDetailDto(PartnerOnboardingApplication app) {
        Map<String, Object> fields = deserializeFields(app.getSubmittedFieldsJson());
        List<PartnerOnboardingDocumentDto> docs = app.getDocuments().stream()
                .map(this::toDocumentDto)
                .toList();

        DynamicRegistrationFormDto formDto = formBuilderService.toFormDto(app.getFormVersion());

        String reviewerName = app.getReviewedByUser() != null
                ? app.getReviewedByUser().getFullName()
                : null;

        return new PartnerOnboardingApplicationDetailDto(
                app.getPublicId(),
                app.getApplicationReference(),
                app.getApplicantUser().getId(),
                app.getApplicantUser().getFullName(),
                app.getApplicantUser().getEmail(),
                app.getBusiness() != null ? app.getBusiness().getPublicId() : null,
                app.getBusiness() != null ? app.getBusiness().getTradeName() : null,
                app.getServiceType(),
                app.getFormVersionNumber(),
                app.getFormVersion().getTitle(),
                app.getStatus(),
                fields,
                app.getRejectionReason(),
                app.getReviewerNotes(),
                reviewerName,
                app.getSubmittedAt(),
                app.getReviewedAt(),
                docs,
                formDto
        );
    }

    public PartnerOnboardingDocumentDto toDocumentDto(PartnerOnboardingDocument doc) {
        String reviewer = doc.getReviewedByUser() != null ? doc.getReviewedByUser().getFullName() : null;
        return new PartnerOnboardingDocumentDto(
                doc.getPublicId(),
                doc.getDocumentCode(),
                doc.getDocumentTitle(),
                doc.getFileUrl(),
                doc.getFileName(),
                doc.getFileSizeBytes(),
                doc.getContentType(),
                doc.getIssueDate(),
                doc.getExpiryDate(),
                doc.getVerificationStatus(),
                doc.getRejectionReason(),
                doc.getReplacementInstructions(),
                doc.getReviewedAt(),
                reviewer,
                doc.getCreatedAt()
        );
    }
}
