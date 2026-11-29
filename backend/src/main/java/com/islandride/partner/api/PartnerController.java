package com.islandride.partner.api;

import com.islandride.core.security.ClientIpResolver;
import com.islandride.core.security.RateLimitService;
import com.islandride.core.security.UserPrincipal;
import com.islandride.partner.dto.BusinessDocumentDto;
import com.islandride.partner.dto.BusinessDto;
import com.islandride.partner.dto.PartnerDashboardDtos;
import com.islandride.partner.dto.PartnerRegisterRequest;
import com.islandride.partner.service.PartnerDashboardService;
import com.islandride.partner.service.PartnerDocumentService;
import com.islandride.partner.service.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api/v1/partners")
@Tag(name = "Partner Management", description = "Endpoints for vendor onboarding and business profile management")
public class PartnerController {

    private final PartnerService partnerService;
    private final PartnerDocumentService partnerDocumentService;
    private final PartnerDashboardService partnerDashboardService;
    private final ClientIpResolver clientIpResolver;
    private final RateLimitService rateLimitService;

    public PartnerController(PartnerService partnerService,
                             PartnerDocumentService partnerDocumentService,
                             PartnerDashboardService partnerDashboardService,
                             ClientIpResolver clientIpResolver,
                             RateLimitService rateLimitService) {
        this.partnerService = partnerService;
        this.partnerDocumentService = partnerDocumentService;
        this.partnerDashboardService = partnerDashboardService;
        this.clientIpResolver = clientIpResolver;
        this.rateLimitService = rateLimitService;
    }

    @PostMapping("/register")
    @Operation(summary = "Public Partner onboarding registration (creates Owner user + DRAFT business entity)")
    public ResponseEntity<BusinessDto> registerPartner(@Valid @RequestBody PartnerRegisterRequest request,
                                                       HttpServletRequest httpRequest) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        rateLimitService.checkLimit("auth:partner-register:ip:" + clientIp, 10, Duration.ofMinutes(15));
        BusinessDto registered = partnerService.registerPartner(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(registered);
    }

    @PostMapping("/apply")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Apply to become a partner using existing authenticated user account")
    public ResponseEntity<BusinessDto> applyPartner(@AuthenticationPrincipal UserPrincipal principal,
                                                    @Valid @RequestBody com.islandride.partner.dto.PartnerApplyRequest request) {
        BusinessDto business = partnerService.applyPartner(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(business);
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('PARTNER_OWNER', 'PARTNER_MANAGER', 'PARTNER_STAFF')")
    @Operation(summary = "Retrieve current partner business profile and verification status")
    public ResponseEntity<BusinessDto> getMyBusiness(@AuthenticationPrincipal UserPrincipal principal) {
        BusinessDto business = partnerService.getMyBusiness(principal);
        return ResponseEntity.ok(business);
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('PARTNER_OWNER', 'PARTNER_MANAGER', 'PARTNER_STAFF')")
    @Operation(summary = "Get aggregated real-time dashboard data for partner fleet operations")
    public ResponseEntity<PartnerDashboardDtos.PartnerDashboardSummaryDto> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(partnerDashboardService.getDashboardSummary(principal));
    }

    @PatchMapping("/me")
    @PreAuthorize("hasRole('PARTNER_OWNER')")
    @Operation(summary = "Update partner business profile information")
    public ResponseEntity<BusinessDto> updateMyBusiness(@AuthenticationPrincipal UserPrincipal principal,
                                                        @RequestBody BusinessDto updateRequest) {
        BusinessDto updated = partnerService.updateMyBusiness(principal, updateRequest);
        return ResponseEntity.ok(updated);
    }

    @PutMapping("/profile")
    @PreAuthorize("hasRole('PARTNER_OWNER')")
    @Operation(summary = "Update partner business profile (legal name, trade name, GST, PAN, storefront)")
    public ResponseEntity<BusinessDto> updateProfile(@AuthenticationPrincipal UserPrincipal principal,
                                                     @RequestBody BusinessDto updateRequest) {
        BusinessDto updated = partnerService.updateMyBusiness(principal, updateRequest);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/services/{serviceType}")
    @PreAuthorize("hasRole('PARTNER_OWNER')")
    @Operation(summary = "Request or enable an additional service capability (e.g. CAB, BUS, GUIDE, EVENT_VENUE)")
    public ResponseEntity<BusinessDto> requestServiceCapability(@AuthenticationPrincipal UserPrincipal principal,
                                                                @PathVariable com.islandride.partner.domain.ServiceType serviceType) {
        return ResponseEntity.ok(partnerService.requestServiceCapability(principal, serviceType));
    }

    @PostMapping("/submit")
    @PreAuthorize("hasRole('PARTNER_OWNER')")
    @Operation(summary = "Submit partner business application for platform admin verification")
    public ResponseEntity<BusinessDto> submitForReview(@AuthenticationPrincipal UserPrincipal principal) {
        BusinessDto submitted = partnerDocumentService.submitForReview(principal);
        return ResponseEntity.ok(submitted);
    }

    @GetMapping("/documents")
    @PreAuthorize("hasAnyRole('PARTNER_OWNER', 'PARTNER_MANAGER', 'PARTNER_STAFF')")
    @Operation(summary = "List business verification and compliance documents")
    public ResponseEntity<List<BusinessDocumentDto>> listDocuments(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(partnerDocumentService.listDocuments(principal));
    }

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('PARTNER_OWNER', 'PARTNER_MANAGER')")
    @Operation(summary = "Upload a business verification compliance document (PAN, GST, Trade License, ID)")
    public ResponseEntity<BusinessDocumentDto> uploadDocument(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("documentType") String documentType,
            @RequestParam(value = "documentNumber", required = false) String documentNumber,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(partnerDocumentService.uploadDocument(principal, documentType, documentNumber, file));
    }

    @DeleteMapping("/documents/{documentPublicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('PARTNER_OWNER', 'PARTNER_MANAGER')")
    @Operation(summary = "Delete an unverified or rejected business compliance document")
    public void deleteDocument(@AuthenticationPrincipal UserPrincipal principal,
                               @PathVariable String documentPublicId) {
        partnerDocumentService.deleteDocument(principal, documentPublicId);
    }

    @GetMapping("/documents/{documentPublicId}/download")
    @PreAuthorize("hasAnyRole('PARTNER_OWNER', 'PARTNER_MANAGER', 'PARTNER_STAFF')")
    @Operation(summary = "Download business compliance document binary")
    public ResponseEntity<byte[]> downloadDocument(@AuthenticationPrincipal UserPrincipal principal,
                                                   @PathVariable String documentPublicId) {
        byte[] bytes = partnerDocumentService.loadDocumentContent(principal, documentPublicId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDisposition(ContentDisposition.attachment().filename("doc-" + documentPublicId).build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}

