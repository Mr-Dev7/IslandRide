package com.islandride.administration.api;

import com.islandride.commission.domain.PayoutStatus;
import com.islandride.commission.dto.PayoutDtos.*;
import com.islandride.commission.dto.SettlementLedgerDtos.*;
import com.islandride.commission.service.AdminPayoutManagementService;
import com.islandride.commission.service.PartnerLedgerService;
import com.islandride.core.security.UserPrincipal;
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
@RequestMapping("/api/v1/admin/payouts")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN', 'FINANCE_ADMIN', 'SUPPORT_AGENT')")
@Tag(name = "Admin Payout & Settlement Management", description = "Backoffice oversight for partner settlement approvals, disbursements, ledger audit and manual adjustments")
public class AdminPayoutController {

    private final AdminPayoutManagementService adminPayoutManagementService;
    private final PartnerLedgerService partnerLedgerService;

    public AdminPayoutController(AdminPayoutManagementService adminPayoutManagementService,
                                 PartnerLedgerService partnerLedgerService) {
        this.adminPayoutManagementService = adminPayoutManagementService;
        this.partnerLedgerService = partnerLedgerService;
    }

    @GetMapping
    @Operation(summary = "List paginated partner payout requests with optional status and business filters")
    public ResponseEntity<Page<PayoutRequestDto>> listPayoutRequests(
            @RequestParam(required = false) PayoutStatus status,
            @RequestParam(required = false) Long businessId,
            @PageableDefault(size = 20, sort = "requestedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(adminPayoutManagementService.listPayoutRequests(status, businessId, pageable));
    }

    @GetMapping("/{publicId}")
    @Operation(summary = "Get detailed payout request including banking details, status and audit logs")
    public ResponseEntity<PayoutRequestDto> getPayoutRequest(@PathVariable String publicId) {
        return ResponseEntity.ok(adminPayoutManagementService.getPayoutRequest(publicId));
    }

    @PostMapping("/{publicId}/approve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'FINANCE_ADMIN')")
    @Operation(summary = "Approve a pending payout request for banking disbursement")
    public ResponseEntity<PayoutRequestDto> approvePayout(
            @PathVariable String publicId,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody(required = false) ApprovePayoutRequest request) {
        return ResponseEntity.ok(adminPayoutManagementService.approvePayout(publicId, principal.getId(), request));
    }

    @PostMapping("/{publicId}/reject")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'FINANCE_ADMIN')")
    @Operation(summary = "Reject a pending or approved payout request and release reserved funds back to partner balance")
    public ResponseEntity<PayoutRequestDto> rejectPayout(
            @PathVariable String publicId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RejectPayoutRequest request) {
        return ResponseEntity.ok(adminPayoutManagementService.rejectPayout(publicId, principal.getId(), request));
    }

    @PostMapping("/{publicId}/process")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'FINANCE_ADMIN')")
    @Operation(summary = "Mark an approved payout request as actively processing with bank/payment gateway")
    public ResponseEntity<PayoutRequestDto> markProcessing(
            @PathVariable String publicId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(adminPayoutManagementService.markProcessing(publicId, principal.getId()));
    }

    @PostMapping("/{publicId}/complete")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'FINANCE_ADMIN')")
    @Operation(summary = "Complete payout disbursement with mandatory external bank UTR reference")
    public ResponseEntity<PayoutRequestDto> completePayout(
            @PathVariable String publicId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CompletePayoutRequest request) {
        return ResponseEntity.ok(adminPayoutManagementService.completePayout(publicId, principal.getId(), request));
    }

    @PostMapping("/{publicId}/fail")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'FINANCE_ADMIN')")
    @Operation(summary = "Mark payout transfer failed and release reserved funds back to partner balance")
    public ResponseEntity<PayoutRequestDto> failPayout(
            @PathVariable String publicId,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody FailPayoutRequest request) {
        return ResponseEntity.ok(adminPayoutManagementService.recordPayoutFailure(publicId, principal.getId(), request));
    }

    @PostMapping("/{publicId}/retry")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'FINANCE_ADMIN')")
    @Operation(summary = "Retry a previously failed payout request, re-checking balance and re-reserving funds")
    public ResponseEntity<PayoutRequestDto> retryPayout(
            @PathVariable String publicId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(adminPayoutManagementService.retryFailedPayout(publicId, principal.getId()));
    }

    @GetMapping("/ledger")
    @Operation(summary = "List paginated system-wide or partner-specific immutable ledger audit trail")
    public ResponseEntity<Page<PartnerLedgerEntryDto>> listLedgerEntries(
            @RequestParam(required = false) Long businessId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(adminPayoutManagementService.listAllLedgerEntries(businessId, pageable));
    }

    @PostMapping("/ledger/adjust")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'FINANCE_ADMIN')")
    @Operation(summary = "Record administrative manual credit or debit adjustment to partner ledger")
    public ResponseEntity<PartnerLedgerEntryDto> recordManualAdjustment(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ManualAdjustmentRequest request) {
        var entry = partnerLedgerService.recordManualAdjustment(
                request.businessId(),
                request.direction(),
                request.amount(),
                request.description(),
                principal.getEmail()
        );
        return ResponseEntity.ok(partnerLedgerService.toDto(entry));
    }
}

