package com.islandride.administration.api;

import com.islandride.administration.service.AdminManagementService;
import com.islandride.core.security.UserPrincipal;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.dto.UserDto;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.dto.BusinessDocumentDto;
import com.islandride.partner.dto.BusinessDto;
import com.islandride.partner.service.PartnerDocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Administration Governance", description = "Endpoints for platform administration, user lifecycle, and partner verification")
public class AdminManagementController {

    private final AdminManagementService adminManagementService;
    private final PartnerDocumentService partnerDocumentService;

    public AdminManagementController(AdminManagementService adminManagementService,
                                     PartnerDocumentService partnerDocumentService) {
        this.adminManagementService = adminManagementService;
        this.partnerDocumentService = partnerDocumentService;
    }

    @GetMapping("/users")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN', 'SUPPORT_AGENT')")
    @Operation(summary = "List all platform users")
    public ResponseEntity<List<UserDto>> listUsers() {
        return ResponseEntity.ok(adminManagementService.listAllUsers());
    }

    @PatchMapping("/users/{userId}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "Update user account status (ACTIVE, LOCKED, SUSPENDED, DISABLED)")
    public ResponseEntity<UserDto> updateUserStatus(@PathVariable Long userId,
                                                    @RequestBody Map<String, String> body) {
        String statusStr = body.get("status");
        UserStatus status = UserStatus.valueOf(statusStr.toUpperCase());
        return ResponseEntity.ok(adminManagementService.updateUserStatus(userId, status));
    }

    @GetMapping("/partners")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "List partner businesses optionally filtered by verification status")
    public ResponseEntity<List<BusinessDto>> listPartners(@RequestParam(required = false) VerificationStatus status) {
        return ResponseEntity.ok(adminManagementService.listBusinessesByStatus(status));
    }

    @PostMapping("/partners")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "Manually create and onboard a new partner business and owner account")
    public ResponseEntity<BusinessDto> createPartnerManually(
            @AuthenticationPrincipal UserPrincipal principal,
            @jakarta.validation.Valid @RequestBody com.islandride.administration.dto.AdminPartnerDtos.AdminCreatePartnerRequest request) {
        Long adminUserId = principal != null ? principal.getId() : null;
        BusinessDto created = adminManagementService.createPartnerBusinessManually(adminUserId, request);
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED).body(created);
    }

    @GetMapping("/partners/paginated")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "List paginated partner businesses with search and status filters")
    public ResponseEntity<org.springframework.data.domain.Page<com.islandride.administration.dto.AdminPartnerDtos.AdminPartnerSummaryDto>> listPartnersPaginated(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) VerificationStatus status,
            @org.springframework.data.web.PageableDefault(size = 20, sort = "createdAt", direction = org.springframework.data.domain.Sort.Direction.DESC) org.springframework.data.domain.Pageable pageable) {
        return ResponseEntity.ok(adminManagementService.listPartnersPaginated(search, status, pageable));
    }

    @GetMapping("/partners/{businessId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "Get detailed partner business profile including fleet and booking operational metrics")
    public ResponseEntity<com.islandride.administration.dto.AdminPartnerDtos.AdminPartnerSummaryDto> getPartnerDetail(@PathVariable Long businessId) {
        return ResponseEntity.ok(adminManagementService.getPartnerDetail(businessId));
    }

    @PostMapping("/partners/{businessId}/verify")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "Approve or reject a partner business KYC and onboarding")
    public ResponseEntity<BusinessDto> verifyPartner(@AuthenticationPrincipal UserPrincipal principal,
                                                     @PathVariable Long businessId,
                                                     @RequestBody Map<String, String> body) {
        String statusStr = body.get("status");
        String rejectionReason = body.get("rejectionReason");
        VerificationStatus status = VerificationStatus.valueOf(statusStr.toUpperCase());
        Long adminUserId = principal != null ? principal.getId() : null;
        return ResponseEntity.ok(adminManagementService.verifyPartnerBusiness(adminUserId, businessId, status, rejectionReason));
    }

    @PostMapping("/partners/{businessId}/suspend")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "Suspend a partner business and prevent vehicle discovery")
    public ResponseEntity<BusinessDto> suspendPartner(@AuthenticationPrincipal UserPrincipal principal,
                                                      @PathVariable Long businessId,
                                                      @RequestBody Map<String, String> body) {
        String reason = body.get("reason");
        return ResponseEntity.ok(adminManagementService.suspendPartnerBusiness(principal.getId(), businessId, reason));
    }

    @PostMapping("/partners/{businessId}/reactivate")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "Reactivate a suspended partner business")
    public ResponseEntity<BusinessDto> reactivatePartner(@AuthenticationPrincipal UserPrincipal principal,
                                                        @PathVariable Long businessId,
                                                        @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(adminManagementService.reactivatePartnerBusiness(principal.getId(), businessId, reason));
    }

    @GetMapping("/partners/{businessId}/documents")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "List partner compliance documents for verification review")
    public ResponseEntity<List<BusinessDocumentDto>> listPartnerDocuments(@PathVariable Long businessId) {
        return ResponseEntity.ok(partnerDocumentService.listDocumentsForAdmin(businessId));
    }

    @GetMapping("/partners/{businessId}/documents/{docPublicId}/download")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "Download a partner compliance document for review")
    public ResponseEntity<byte[]> downloadPartnerDocument(@PathVariable Long businessId,
                                                          @PathVariable String docPublicId) {
        byte[] bytes = partnerDocumentService.loadDocumentContentForAdmin(businessId, docPublicId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDisposition(ContentDisposition.attachment().filename("partner-doc-" + docPublicId).build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    @PostMapping("/partners/{businessId}/documents/{docPublicId}/verify")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "Verify or reject a partner business document")
    public ResponseEntity<BusinessDocumentDto> verifyPartnerDocument(@AuthenticationPrincipal UserPrincipal principal,
                                                                    @PathVariable Long businessId,
                                                                    @PathVariable String docPublicId,
                                                                    @RequestBody Map<String, String> body) {
        String status = body.get("status");
        String rejectionReason = body.get("rejectionReason");
        return ResponseEntity.ok(partnerDocumentService.verifyDocumentByAdmin(
                principal.getId(), businessId, docPublicId, status, rejectionReason
        ));
    }
}

