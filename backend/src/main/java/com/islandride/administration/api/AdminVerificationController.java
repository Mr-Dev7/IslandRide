package com.islandride.administration.api;

import com.islandride.administration.dto.AdminVerificationDtos;
import com.islandride.administration.service.AdminVerificationService;
import com.islandride.core.security.UserPrincipal;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.partner.domain.ServiceType;
import com.islandride.partner.onboarding.domain.OnboardingApplicationStatus;
import com.islandride.partner.onboarding.dto.OnboardingDtos.*;
import com.islandride.partner.onboarding.service.AdminDocumentReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/verification")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
@Tag(name = "Admin Verification Queue", description = "Central review and approval for partner KYC, vehicles, drivers and compliance")
public class AdminVerificationController {

    private final AdminVerificationService verificationService;
    private final AdminDocumentReviewService documentReviewService;
    private final UserRepository userRepository;

    public AdminVerificationController(AdminVerificationService verificationService,
                                       AdminDocumentReviewService documentReviewService,
                                       UserRepository userRepository) {
        this.verificationService = verificationService;
        this.documentReviewService = documentReviewService;
        this.userRepository = userRepository;
    }

    @GetMapping("/cases")
    @Operation(summary = "List partner verification cases filtered by status")
    public ResponseEntity<Page<AdminVerificationDtos.VerificationCaseDto>> listCases(
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(verificationService.listVerificationCases(status, pageable));
    }

    @PostMapping("/cases/{casePublicId}/review")
    @Operation(summary = "Review and make a compliance decision on a verification case")
    public ResponseEntity<AdminVerificationDtos.VerificationCaseDto> reviewCase(
            @PathVariable String casePublicId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AdminVerificationDtos.ReviewVerificationCaseRequest request) {
        return ResponseEntity.ok(verificationService.reviewCase(casePublicId, request, principal));
    }

    // -------------------------------------------------------------------------
    // Dynamic Partner Onboarding Applications Review
    // -------------------------------------------------------------------------

    @GetMapping("/applications")
    @Operation(summary = "List partner onboarding applications with filtering")
    public ResponseEntity<Page<PartnerOnboardingApplicationSummaryDto>> listApplications(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String serviceType,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        OnboardingApplicationStatus appStatus = status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)
                ? OnboardingApplicationStatus.valueOf(status.toUpperCase().trim())
                : null;
        ServiceType sType = serviceType != null && !serviceType.isBlank() && !"ALL".equalsIgnoreCase(serviceType)
                ? ServiceType.valueOf(serviceType.toUpperCase().trim())
                : null;

        return ResponseEntity.ok(documentReviewService.listApplications(appStatus, sType, pageable));
    }

    @GetMapping("/applications/{applicationPublicId}")
    @Operation(summary = "Get full onboarding application details including dynamic fields and documents")
    public ResponseEntity<PartnerOnboardingApplicationDetailDto> getApplicationDetail(
            @PathVariable String applicationPublicId) {
        return ResponseEntity.ok(documentReviewService.getApplicationDetail(applicationPublicId));
    }

    @PostMapping("/applications/{applicationPublicId}/review")
    @Operation(summary = "Review and make a decision on an onboarding application")
    public ResponseEntity<PartnerOnboardingApplicationDetailDto> reviewApplication(
            @PathVariable String applicationPublicId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ReviewApplicationRequest request) {
        User adminUser = resolveAdmin(principal);
        return ResponseEntity.ok(documentReviewService.reviewApplication(applicationPublicId, request, adminUser));
    }

    @PostMapping("/documents/{docPublicId}/review")
    @Operation(summary = "Review, approve, reject or request replacement for an onboarding document")
    public ResponseEntity<PartnerOnboardingDocumentDto> reviewDocument(
            @PathVariable String docPublicId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ReviewDocumentRequest request) {
        User adminUser = resolveAdmin(principal);
        return ResponseEntity.ok(documentReviewService.reviewDocument(docPublicId, request, adminUser));
    }

    @GetMapping("/documents/{docPublicId}/view")
    @Operation(summary = "View and download partner onboarding document file")
    public ResponseEntity<byte[]> viewDocument(@PathVariable String docPublicId) {
        AdminDocumentReviewService.DocumentFileContent content = documentReviewService.getDocumentContent(docPublicId);
        return ResponseEntity.ok()
                .contentType(org.springframework.http.MediaType.parseMediaType(content.contentType()))
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + content.fileName() + "\"")
                .body(content.bytes());
    }

    private User resolveAdmin(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            return null;
        }
        return userRepository.findById(principal.getId()).orElse(null);
    }
}
