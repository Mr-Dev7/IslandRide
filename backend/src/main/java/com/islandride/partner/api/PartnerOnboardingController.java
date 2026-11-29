package com.islandride.partner.api;

import com.islandride.core.security.UserPrincipal;
import com.islandride.partner.onboarding.dto.OnboardingDtos.*;
import com.islandride.partner.onboarding.service.PartnerOnboardingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/partners/onboarding")
@Tag(name = "Partner Dynamic Onboarding", description = "Partner registration, service expansion and document replacement")
public class PartnerOnboardingController {

    private final PartnerOnboardingService onboardingService;

    public PartnerOnboardingController(PartnerOnboardingService onboardingService) {
        this.onboardingService = onboardingService;
    }

    @PostMapping("/apply")
    @Operation(summary = "Submit new partner onboarding application with dynamic fields and documents")
    public ResponseEntity<PartnerOnboardingApplicationDetailDto> apply(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SubmitApplicationRequest request) {
        return ResponseEntity.ok(onboardingService.submitApplication(principal.getId(), request));
    }

    @PostMapping("/add-service")
    @Operation(summary = "Apply for an additional tourism service capability for an existing business")
    public ResponseEntity<PartnerOnboardingApplicationDetailDto> addService(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AddAdditionalServiceRequest request) {
        return ResponseEntity.ok(onboardingService.submitAdditionalService(principal.getId(), request));
    }

    @GetMapping("/my-applications")
    @Operation(summary = "List current partner's onboarding applications")
    public ResponseEntity<Page<PartnerOnboardingApplicationSummaryDto>> getMyApplications(
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(onboardingService.getMyApplications(principal.getId(), pageable));
    }

    @GetMapping("/applications/{publicId}")
    @Operation(summary = "Get detailed onboarding application by public id")
    public ResponseEntity<PartnerOnboardingApplicationDetailDto> getApplicationDetail(
            @PathVariable String publicId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(onboardingService.getApplicationDetail(publicId, principal.getId(), false));
    }

    @PostMapping("/documents/{docPublicId}/replace")
    @Operation(summary = "Re-upload or replace an onboarding document")
    public ResponseEntity<PartnerOnboardingDocumentDto> replaceDocument(
            @PathVariable String docPublicId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ReplaceDocumentRequest request) {
        return ResponseEntity.ok(onboardingService.replaceDocument(docPublicId, principal.getId(), request));
    }
}

