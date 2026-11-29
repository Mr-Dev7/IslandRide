package com.islandride.partner.onboarding.service;

import com.islandride.administration.service.AuditLogService;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.core.storage.MediaStorageService;
import com.islandride.core.storage.MediaVisibility;
import com.islandride.identityaccess.domain.User;
import com.islandride.notifications.service.NotificationDispatchService;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.BusinessService;
import com.islandride.partner.domain.ServiceType;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.onboarding.domain.DocumentVerificationStatus;
import com.islandride.partner.onboarding.domain.OnboardingApplicationStatus;
import com.islandride.partner.onboarding.domain.PartnerOnboardingApplication;
import com.islandride.partner.onboarding.domain.PartnerOnboardingDocument;
import com.islandride.partner.onboarding.dto.OnboardingDtos.*;
import com.islandride.partner.onboarding.repository.PartnerOnboardingApplicationRepository;
import com.islandride.partner.onboarding.repository.PartnerOnboardingDocumentRepository;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.BusinessServiceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

@Service
public class AdminDocumentReviewService {

    private static final Logger log = LoggerFactory.getLogger(AdminDocumentReviewService.class);

    private final PartnerOnboardingApplicationRepository applicationRepository;
    private final PartnerOnboardingDocumentRepository documentRepository;
    private final BusinessRepository businessRepository;
    private final BusinessServiceRepository businessServiceRepository;
    private final PartnerOnboardingService onboardingService;
    private final AuditLogService auditLogService;
    private final NotificationDispatchService notificationDispatchService;
    private final MediaStorageService mediaStorageService;

    public AdminDocumentReviewService(PartnerOnboardingApplicationRepository applicationRepository,
                                      PartnerOnboardingDocumentRepository documentRepository,
                                      BusinessRepository businessRepository,
                                      BusinessServiceRepository businessServiceRepository,
                                      PartnerOnboardingService onboardingService,
                                      AuditLogService auditLogService,
                                      NotificationDispatchService notificationDispatchService,
                                      MediaStorageService mediaStorageService) {
        this.applicationRepository = applicationRepository;
        this.documentRepository = documentRepository;
        this.businessRepository = businessRepository;
        this.businessServiceRepository = businessServiceRepository;
        this.onboardingService = onboardingService;
        this.auditLogService = auditLogService;
        this.notificationDispatchService = notificationDispatchService;
        this.mediaStorageService = mediaStorageService;
    }

    @Transactional(readOnly = true)
    public Page<PartnerOnboardingApplicationSummaryDto> listApplications(OnboardingApplicationStatus status,
                                                                        ServiceType serviceType,
                                                                        Pageable pageable) {
        if (status != null && serviceType != null) {
            return applicationRepository.findByStatusAndServiceTypeOrderByCreatedAtDesc(status, serviceType, pageable)
                    .map(onboardingService::toSummaryDto);
        } else if (status != null) {
            return applicationRepository.findByStatusOrderByCreatedAtDesc(status, pageable)
                    .map(onboardingService::toSummaryDto);
        } else if (serviceType != null) {
            return applicationRepository.findByServiceTypeOrderByCreatedAtDesc(serviceType, pageable)
                    .map(onboardingService::toSummaryDto);
        } else {
            return applicationRepository.findAllByOrderByCreatedAtDesc(pageable)
                    .map(onboardingService::toSummaryDto);
        }
    }

    @Transactional(readOnly = true)
    public PartnerOnboardingApplicationDetailDto getApplicationDetail(String applicationPublicId) {
        PartnerOnboardingApplication app = applicationRepository.findByPublicId(applicationPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + applicationPublicId));
        return onboardingService.toDetailDto(app);
    }

    @Transactional
    public PartnerOnboardingDocumentDto reviewDocument(String docPublicId, ReviewDocumentRequest request, User adminUser) {
        PartnerOnboardingDocument doc = documentRepository.findByPublicId(docPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + docPublicId));

        if (request.status() == DocumentVerificationStatus.REJECTED) {
            if (request.rejectionReason() == null || request.rejectionReason().isBlank()) {
                throw new BusinessRuleException("A clear rejection explanation is mandatory when rejecting a document.");
            }
        } else if (request.status() == DocumentVerificationStatus.REPLACEMENT_REQUESTED) {
            if (request.replacementInstructions() == null || request.replacementInstructions().isBlank()) {
                throw new BusinessRuleException("Replacement instructions are mandatory when requesting document re-upload.");
            }
        }

        DocumentVerificationStatus oldStatus = doc.getVerificationStatus();
        doc.setVerificationStatus(request.status());
        doc.setRejectionReason(request.rejectionReason() != null ? request.rejectionReason().trim() : null);
        doc.setReplacementInstructions(request.replacementInstructions() != null ? request.replacementInstructions().trim() : null);
        doc.setReviewedByUser(adminUser);
        doc.setReviewedAt(Instant.now());

        PartnerOnboardingDocument saved = documentRepository.save(doc);
        PartnerOnboardingApplication app = doc.getApplication();

        // Adjust application overall status
        if (request.status() == DocumentVerificationStatus.REPLACEMENT_REQUESTED) {
            app.setStatus(OnboardingApplicationStatus.ADDITIONAL_INFO_REQUIRED);
            applicationRepository.save(app);

            notificationDispatchService.sendInAppNotification(
                    app.getApplicantUser().getId(),
                    "Document Replacement Requested",
                    "Replacement requested for document '" + doc.getDocumentTitle() + "': " + request.replacementInstructions(),
                    "ONBOARDING",
                    app.getPublicId(),
                    "/partner/verification"
            );
        } else if (request.status() == DocumentVerificationStatus.REJECTED) {
            boolean hasApproved = app.getDocuments().stream().anyMatch(d -> d.getVerificationStatus() == DocumentVerificationStatus.APPROVED);
            app.setStatus(hasApproved ? OnboardingApplicationStatus.PARTIALLY_VERIFIED : OnboardingApplicationStatus.ADDITIONAL_INFO_REQUIRED);
            applicationRepository.save(app);
        } else if (request.status() == DocumentVerificationStatus.APPROVED) {
            boolean allApproved = app.getDocuments().stream().allMatch(d -> d.getVerificationStatus() == DocumentVerificationStatus.APPROVED);
            if (allApproved) {
                app.setStatus(OnboardingApplicationStatus.UNDER_REVIEW);
                applicationRepository.save(app);
            }
        }

        auditLogService.record(
                adminUser != null ? adminUser.getId() : null,
                "REVIEW_ONBOARDING_DOCUMENT",
                "PartnerOnboardingDocument",
                doc.getPublicId(),
                Map.of("oldStatus", oldStatus.name()),
                Map.of("newStatus", doc.getVerificationStatus().name(), "reason", doc.getRejectionReason() != null ? doc.getRejectionReason() : "")
        );

        log.info("Admin {} reviewed document {} to status {}",
                adminUser != null ? adminUser.getEmail() : "system", doc.getPublicId(), doc.getVerificationStatus());

        return onboardingService.toDocumentDto(saved);
    }

    @Transactional
    public PartnerOnboardingApplicationDetailDto reviewApplication(String applicationPublicId, ReviewApplicationRequest request, User adminUser) {
        PartnerOnboardingApplication app = applicationRepository.findByPublicId(applicationPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + applicationPublicId));

        if (request.status() == OnboardingApplicationStatus.REJECTED) {
            if (request.rejectionReason() == null || request.rejectionReason().isBlank()) {
                throw new BusinessRuleException("A rejection reason is mandatory when rejecting an application.");
            }
        }

        if (request.status() == OnboardingApplicationStatus.APPROVED) {
            // Check that all documents are approved
            boolean unapprovedDocs = app.getDocuments().stream()
                    .anyMatch(d -> d.getVerificationStatus() != DocumentVerificationStatus.APPROVED);
            if (unapprovedDocs) {
                throw new BusinessRuleException("Cannot approve application: All uploaded documents must be verified and approved first.");
            }

            // Approve Application
            app.setStatus(OnboardingApplicationStatus.APPROVED);
            app.setReviewedByUser(adminUser);
            app.setReviewedAt(Instant.now());
            app.setReviewerNotes(request.reviewerNotes());

            // Approve and activate Business
            Business business = app.getBusiness();
            if (business != null) {
                business.setVerificationStatus(VerificationStatus.APPROVED);
                business.setActive(true);
                business.addService(app.getServiceType());
                businessRepository.save(business);

                // Ensure BusinessService row exists and is ACTIVE
                BusinessService bs = businessServiceRepository.findByBusinessIdAndServiceType(business.getId(), app.getServiceType())
                        .orElseGet(() -> {
                            BusinessService newBs = new BusinessService();
                            newBs.setBusiness(business);
                            newBs.setServiceType(app.getServiceType());
                            return newBs;
                        });
                bs.setStatus("ACTIVE");
                businessServiceRepository.save(bs);

                log.info("Activated business {} and service {} following application approval",
                        business.getPublicId(), app.getServiceType());
            }

            notificationDispatchService.sendInAppNotification(
                    app.getApplicantUser().getId(),
                    "Application Approved: " + app.getApplicationReference(),
                    "Congratulations! Your partner application for " + app.getServiceType().name() + " has been approved.",
                    "ONBOARDING",
                    app.getPublicId(),
                    "/partner/dashboard"
            );
        } else if (request.status() == OnboardingApplicationStatus.REJECTED) {
            app.setStatus(OnboardingApplicationStatus.REJECTED);
            app.setRejectionReason(request.rejectionReason().trim());
            app.setReviewerNotes(request.reviewerNotes());
            app.setReviewedByUser(adminUser);
            app.setReviewedAt(Instant.now());

            notificationDispatchService.sendInAppNotification(
                    app.getApplicantUser().getId(),
                    "Application Rejected: " + app.getApplicationReference(),
                    "Your partner application was not approved. Reason: " + request.rejectionReason(),
                    "ONBOARDING",
                    app.getPublicId(),
                    "/partner/verification"
            );
        } else if (request.status() == OnboardingApplicationStatus.ADDITIONAL_INFO_REQUIRED) {
            app.setStatus(OnboardingApplicationStatus.ADDITIONAL_INFO_REQUIRED);
            app.setReviewerNotes(request.reviewerNotes());
            app.setReviewedByUser(adminUser);
            app.setReviewedAt(Instant.now());

            notificationDispatchService.sendInAppNotification(
                    app.getApplicantUser().getId(),
                    "Additional Information Required: " + app.getApplicationReference(),
                    "Additional information or corrected documents are needed for your application. Please review notes: " + request.reviewerNotes(),
                    "ONBOARDING",
                    app.getPublicId(),
                    "/partner/verification"
            );
        } else {
            app.setStatus(request.status());
            app.setReviewerNotes(request.reviewerNotes());
            app.setReviewedByUser(adminUser);
            app.setReviewedAt(Instant.now());
        }

        PartnerOnboardingApplication saved = applicationRepository.save(app);

        auditLogService.record(
                adminUser != null ? adminUser.getId() : null,
                "REVIEW_ONBOARDING_APPLICATION",
                "PartnerOnboardingApplication",
                saved.getPublicId(),
                null,
                Map.of("status", saved.getStatus().name(), "notes", request.reviewerNotes() != null ? request.reviewerNotes() : "")
        );

        return onboardingService.toDetailDto(saved);
    }

    public record DocumentFileContent(byte[] bytes, String contentType, String fileName) {}

    @Transactional(readOnly = true)
    public DocumentFileContent getDocumentContent(String docPublicId) {
        PartnerOnboardingDocument doc = documentRepository.findByPublicId(docPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Onboarding document not found: " + docPublicId));

        byte[] content = null;
        String contentType = (doc.getContentType() != null && !doc.getContentType().isBlank()) ? doc.getContentType() : "application/pdf";
        String fileName = (doc.getFileName() != null && !doc.getFileName().isBlank()) ? doc.getFileName() : "doc_" + docPublicId + ".pdf";

        if (doc.getFileUrl() != null && !doc.getFileUrl().isBlank()) {
            if (mediaStorageService.exists(MediaVisibility.PRIVATE, doc.getFileUrl())) {
                content = mediaStorageService.loadBytes(MediaVisibility.PRIVATE, doc.getFileUrl());
            } else if (mediaStorageService.exists(MediaVisibility.PUBLIC, doc.getFileUrl())) {
                content = mediaStorageService.loadBytes(MediaVisibility.PUBLIC, doc.getFileUrl());
            }
        }

        if (content == null || content.length == 0) {
            content = generateSyntheticDemoPdf(doc.getDocumentTitle(), doc.getDocumentCode());
            contentType = "application/pdf";
            if (!fileName.toLowerCase().endsWith(".pdf")) {
                fileName += ".pdf";
            }
        }

        return new DocumentFileContent(content, contentType, fileName);
    }

    public static byte[] generateSyntheticDemoPdf(String title, String code) {
        String cleanTitle = (title != null) ? title.replaceAll("[^a-zA-Z0-9 \\-_/]", "") : "Compliance Document";
        String cleanCode = (code != null) ? code.replaceAll("[^a-zA-Z0-9 \\-_]", "") : "COMPLIANCE_DOC";

        String pdf = "%PDF-1.4\n" +
                "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n" +
                "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n" +
                "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj\n" +
                "4 0 obj << /Length 320 >> stream\n" +
                "BT\n" +
                "/F1 16 Tf\n" +
                "50 720 Td (ISLANDRIDE VERIFICATION SYSTEM) Tj\n" +
                "/F1 12 Tf\n" +
                "0 -36 Td (DEMO DOCUMENT - NOT VALID FOR OFFICIAL USE) Tj\n" +
                "0 -28 Td (Document: " + cleanTitle + ") Tj\n" +
                "0 -20 Td (Requirement Code: " + cleanCode + ") Tj\n" +
                "0 -20 Td (Status: OFFICIAL COMPLIANCE DEMO EVIDENCE FILE) Tj\n" +
                "0 -20 Td (Authority: Andaman & Nicobar Administration Transport & Tourism) Tj\n" +
                "ET\n" +
                "endstream\n" +
                "endobj\n" +
                "5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n" +
                "xref\n" +
                "0 6\n" +
                "0000000000 65535 f \n" +
                "0000000009 00000 n \n" +
                "0000000058 00000 n \n" +
                "0000000115 00000 n \n" +
                "0000000242 00000 n \n" +
                "0000000614 00000 n \n" +
                "trailer << /Size 6 /Root 1 0 R >>\n" +
                "startxref\n" +
                "685\n" +
                "%%EOF\n";
        return pdf.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }
}

