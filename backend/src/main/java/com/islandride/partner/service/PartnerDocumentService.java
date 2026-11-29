package com.islandride.partner.service;

import com.islandride.administration.service.AuditLogService;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.core.security.UserPrincipal;
import com.islandride.core.storage.AntivirusScanningService;
import com.islandride.core.storage.MediaStorageService;
import com.islandride.core.storage.MediaValidationUtil;
import com.islandride.core.storage.MediaVisibility;
import com.islandride.core.storage.ScanStatus;
import com.islandride.core.storage.StoredMediaObject;
import com.islandride.notifications.service.NotificationDispatchService;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.BusinessDocument;
import com.islandride.partner.domain.PartnerStaff;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.dto.BusinessDocumentDto;
import com.islandride.partner.dto.BusinessDto;
import com.islandride.partner.repository.BusinessDocumentRepository;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.PartnerStaffRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class PartnerDocumentService {

    private static final Logger log = LoggerFactory.getLogger(PartnerDocumentService.class);
    private static final long MAX_DOCUMENT_SIZE = 10 * 1024 * 1024L; // 10 MB

    private final BusinessRepository businessRepository;
    private final BusinessDocumentRepository businessDocumentRepository;
    private final PartnerStaffRepository partnerStaffRepository;
    private final MediaStorageService mediaStorageService;
    private final AntivirusScanningService antivirusScanningService;
    private final NotificationDispatchService notificationDispatchService;
    private final PartnerService partnerService;
    private final AuditLogService auditLogService;

    public PartnerDocumentService(BusinessRepository businessRepository,
                                  BusinessDocumentRepository businessDocumentRepository,
                                  PartnerStaffRepository partnerStaffRepository,
                                  MediaStorageService mediaStorageService,
                                  AntivirusScanningService antivirusScanningService,
                                  NotificationDispatchService notificationDispatchService,
                                  PartnerService partnerService,
                                  AuditLogService auditLogService) {
        this.businessRepository = businessRepository;
        this.businessDocumentRepository = businessDocumentRepository;
        this.partnerStaffRepository = partnerStaffRepository;
        this.mediaStorageService = mediaStorageService;
        this.antivirusScanningService = antivirusScanningService;
        this.notificationDispatchService = notificationDispatchService;
        this.partnerService = partnerService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public BusinessDocumentDto uploadDocument(UserPrincipal principal,
                                              String documentType,
                                              String documentNumber,
                                              MultipartFile file) {
        Business business = resolveBusiness(principal);

        if (documentType == null || documentType.isBlank()) {
            throw new BusinessRuleException("Document type must be specified");
        }
        String normalizedType = documentType.trim().toUpperCase(Locale.ROOT);

        MediaValidationUtil.ValidatedFile validated = MediaValidationUtil.validateDocument(file, MAX_DOCUMENT_SIZE);
        StoredMediaObject stored = mediaStorageService.storeQuarantined("business-docs/" + business.getPublicId(), file);

        try {
            // Check if a document of this type already exists for this business; update or replace it
            List<BusinessDocument> existingList = businessDocumentRepository.findByBusinessIdOrderByCreatedAtDesc(business.getId());
            BusinessDocument doc = existingList.stream()
                    .filter(d -> d.getDocumentType().equalsIgnoreCase(normalizedType))
                    .findFirst()
                    .orElseGet(BusinessDocument::new);

            if (doc.getId() != null && doc.getDocumentUrl() != null && !doc.getDocumentUrl().isBlank()) {
                // Remove old underlying file if storage key stored
                mediaStorageService.deleteQuietly(MediaVisibility.PRIVATE, doc.getDocumentUrl());
            }

            doc.setBusiness(business);
            doc.setDocumentType(normalizedType);
            doc.setDocumentNumber(documentNumber != null && !documentNumber.isBlank() ? documentNumber.trim() : null);
            doc.setQuarantineKey(stored.storageKey());
            doc.setDocumentUrl(stored.storageKey());
            doc.setFileName(validated.sanitizedFilename());
            doc.setMimeType(validated.contentType());
            doc.setFileSizeBytes(validated.sizeBytes());
            doc.setVerificationStatus("PENDING");
            doc.setScanStatus(ScanStatus.PENDING);
            doc.setRejectionReason(null);
            doc.setVerifiedBy(null);
            doc.setVerifiedAt(null);

            BusinessDocument saved = businessDocumentRepository.save(doc);
            log.info("Uploaded business document {} type {} for business {}", saved.getPublicId(), normalizedType, business.getPublicId());

            // Run scan
            antivirusScanningService.scanBusinessDocument(saved.getPublicId());
            BusinessDocument reloaded = businessDocumentRepository.findById(saved.getId()).orElse(saved);
            return toDto(reloaded);
        } catch (RuntimeException ex) {
            mediaStorageService.deleteQuietly(MediaVisibility.QUARANTINE, stored.storageKey());
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public List<BusinessDocumentDto> listDocuments(UserPrincipal principal) {
        Business business = resolveBusiness(principal);
        return businessDocumentRepository.findByBusinessIdOrderByCreatedAtDesc(business.getId())
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public void deleteDocument(UserPrincipal principal, String documentPublicId) {
        Business business = resolveBusiness(principal);
        BusinessDocument doc = businessDocumentRepository.findByPublicId(documentPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + documentPublicId));

        if (!doc.getBusiness().getId().equals(business.getId())) {
            throw new ResourceNotFoundException("Document not found: " + documentPublicId);
        }

        if ("VERIFIED".equalsIgnoreCase(doc.getVerificationStatus())) {
            throw new BusinessRuleException("Cannot delete an already verified business compliance document.");
        }

        mediaStorageService.deleteQuietly(MediaVisibility.PRIVATE, doc.getDocumentUrl());
        businessDocumentRepository.delete(doc);
        log.info("Deleted business document {} for business {}", documentPublicId, business.getPublicId());
    }

    @Transactional(readOnly = true)
    public byte[] loadDocumentContent(UserPrincipal principal, String documentPublicId) {
        Business business = resolveBusiness(principal);
        BusinessDocument doc = businessDocumentRepository.findByPublicId(documentPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + documentPublicId));

        if (!doc.getBusiness().getId().equals(business.getId())) {
            throw new ResourceNotFoundException("Document not found: " + documentPublicId);
        }

        if (doc.getScanStatus() != ScanStatus.CLEAN) {
            throw new BusinessRuleException("Document cannot be downloaded until security scanning completes. Current status: " + doc.getScanStatus());
        }

        return mediaStorageService.loadBytes(MediaVisibility.PRIVATE, doc.getDocumentUrl());
    }

    @Transactional(readOnly = true)
    public byte[] loadDocumentContentForAdmin(Long businessId, String documentPublicId) {
        BusinessDocument doc = businessDocumentRepository.findByPublicId(documentPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + documentPublicId));

        if (!doc.getBusiness().getId().equals(businessId)) {
            throw new ResourceNotFoundException("Document not found: " + documentPublicId);
        }

        if (doc.getScanStatus() != ScanStatus.CLEAN) {
            throw new BusinessRuleException("Document cannot be downloaded for review until security scanning completes. Current status: " + doc.getScanStatus());
        }

        return mediaStorageService.loadBytes(MediaVisibility.PRIVATE, doc.getDocumentUrl());
    }

    @Transactional
    public BusinessDto submitForReview(UserPrincipal principal) {
        Business business = resolveBusiness(principal);

        if (business.getVerificationStatus() == VerificationStatus.APPROVED) {
            throw new BusinessRuleException("Business is already approved and active.");
        }
        if (business.getVerificationStatus() == VerificationStatus.UNDER_REVIEW) {
            throw new BusinessRuleException("Business verification is already under review.");
        }

        List<BusinessDocument> docs = businessDocumentRepository.findByBusinessIdOrderByCreatedAtDesc(business.getId());
        if (docs.isEmpty()) {
            throw new BusinessRuleException("Please upload at least one compliance document (e.g. PAN or Trade License) before submitting for review.");
        }

        business.setVerificationStatus(VerificationStatus.UNDER_REVIEW);
        business.setRejectionReason(null);
        Business saved = businessRepository.save(business);

        notificationDispatchService.sendInAppNotification(
                business.getOwnerUser().getId(),
                "Business Verification Submitted",
                "Your business profile has been submitted for admin verification. We will review your documents shortly.",
                "BUSINESS_KYC",
                business.getPublicId(),
                "/partner/profile"
        );

        log.info("Partner business {} submitted for review", business.getPublicId());
        return partnerService.toBusinessDto(saved);
    }

    @Transactional(readOnly = true)
    public List<BusinessDocumentDto> listDocumentsForAdmin(Long businessId) {
        return businessDocumentRepository.findByBusinessIdOrderByCreatedAtDesc(businessId)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public BusinessDocumentDto verifyDocumentByAdmin(Long adminUserId,
                                                     Long businessId,
                                                     String documentPublicId,
                                                     String status,
                                                     String rejectionReason) {
        BusinessDocument doc = businessDocumentRepository.findByPublicId(documentPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + documentPublicId));

        if (!doc.getBusiness().getId().equals(businessId)) {
            throw new ResourceNotFoundException("Document not found: " + documentPublicId);
        }

        String normalizedStatus = status.trim().toUpperCase(Locale.ROOT);
        if (!"VERIFIED".equals(normalizedStatus) && !"REJECTED".equals(normalizedStatus)) {
            throw new BusinessRuleException("Document status must be VERIFIED or REJECTED");
        }

        doc.setVerificationStatus(normalizedStatus);
        doc.setVerifiedBy(adminUserId);
        doc.setVerifiedAt(Instant.now());

        if ("REJECTED".equals(normalizedStatus)) {
            if (rejectionReason == null || rejectionReason.isBlank()) {
                throw new BusinessRuleException("Rejection reason must be provided when rejecting a document.");
            }
            doc.setRejectionReason(rejectionReason.trim());

            notificationDispatchService.sendInAppNotification(
                    doc.getBusiness().getOwnerUser().getId(),
                    "Document Verification Failed",
                    "Your " + doc.getDocumentType() + " document was rejected: " + rejectionReason.trim(),
                    "BUSINESS_KYC",
                    doc.getPublicId(),
                    "/partner/profile"
            );
        } else {
            doc.setRejectionReason(null);
        }

        BusinessDocument saved = businessDocumentRepository.save(doc);

        if (adminUserId != null && auditLogService != null) {
            auditLogService.record(
                    adminUserId,
                    "VERIFY_PARTNER_DOCUMENT",
                    "BusinessDocument",
                    saved.getPublicId(),
                    java.util.Map.of("documentType", saved.getDocumentType()),
                    java.util.Map.of("status", normalizedStatus, "rejectionReason", rejectionReason != null ? rejectionReason : "")
            );
        }

        return toDto(saved);
    }

    public Business resolveBusiness(UserPrincipal principal) {
        if (principal == null) {
            throw new ResourceNotFoundException("Authentication principal is missing");
        }
        return businessRepository.findByOwnerUserId(principal.getId())
                .or(() -> partnerStaffRepository.findFirstByUserIdAndActiveTrueOrderByIdAsc(principal.getId()).map(PartnerStaff::getBusiness))
                .orElseThrow(() -> new ResourceNotFoundException("No active business associated with current account"));
    }

    public BusinessDocumentDto toDto(BusinessDocument d) {
        return new BusinessDocumentDto(
                d.getPublicId(),
                d.getBusiness().getPublicId(),
                d.getDocumentType(),
                d.getDocumentNumber(),
                "/api/v1/partners/documents/" + d.getPublicId() + "/download",
                d.getFileName(),
                d.getMimeType(),
                d.getFileSizeBytes(),
                d.getVerificationStatus(),
                d.getRejectionReason(),
                d.getCreatedAt(),
                d.getVerifiedAt(),
                d.getScanStatus() != null ? d.getScanStatus().name() : "CLEAN",
                d.getScanResult(),
                d.getScannedAt()
        );
    }
}
