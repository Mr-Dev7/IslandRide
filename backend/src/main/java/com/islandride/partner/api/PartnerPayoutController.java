package com.islandride.partner.api;

import com.islandride.commission.dto.PayoutDtos.*;
import com.islandride.commission.dto.SettlementLedgerDtos.*;
import com.islandride.commission.service.PartnerLedgerService;
import com.islandride.commission.service.PartnerPayoutService;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.core.security.UserPrincipal;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.PartnerStaff;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.PartnerStaffRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/partners/payouts")
@PreAuthorize("hasAnyRole('PARTNER_OWNER', 'PARTNER_MANAGER', 'PARTNER_STAFF')")
@Tag(name = "Partner Payouts & Settlements", description = "Endpoints for partner earnings summary, ledger audit trail, bank accounts and payout requests")
public class PartnerPayoutController {

    private final PartnerPayoutService partnerPayoutService;
    private final PartnerLedgerService partnerLedgerService;
    private final BusinessRepository businessRepository;
    private final PartnerStaffRepository partnerStaffRepository;

    public PartnerPayoutController(PartnerPayoutService partnerPayoutService,
                                   PartnerLedgerService partnerLedgerService,
                                   BusinessRepository businessRepository,
                                   PartnerStaffRepository partnerStaffRepository) {
        this.partnerPayoutService = partnerPayoutService;
        this.partnerLedgerService = partnerLedgerService;
        this.businessRepository = businessRepository;
        this.partnerStaffRepository = partnerStaffRepository;
    }

    private Long resolveBusinessId(UserPrincipal principal) {
        if (principal.getBusinessId() != null) {
            return principal.getBusinessId();
        }
        return businessRepository.findByOwnerUserId(principal.getId())
                .or(() -> partnerStaffRepository.findFirstByUserIdAndActiveTrueOrderByIdAsc(principal.getId()).map(PartnerStaff::getBusiness))
                .map(Business::getId)
                .orElseThrow(() -> new ResourceNotFoundException("No active business associated with current account"));
    }

    @GetMapping("/summary")
    @Operation(summary = "Get real-time financial settlement summary, total gross, commissions, available balance and payout eligibility")
    public ResponseEntity<PartnerFinancialSummaryDto> getFinancialSummary(@AuthenticationPrincipal UserPrincipal principal) {
        Long businessId = resolveBusinessId(principal);
        return ResponseEntity.ok(partnerLedgerService.calculateFinancialSummary(businessId));
    }

    @GetMapping("/ledger")
    @Operation(summary = "List paginated immutable ledger entries for the partner's business")
    public ResponseEntity<Page<PartnerLedgerEntryDto>> listLedgerEntries(
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Long businessId = resolveBusinessId(principal);
        return ResponseEntity.ok(partnerLedgerService.listLedgerEntries(businessId, pageable));
    }

    @PostMapping("/requests")
    @PreAuthorize("hasAnyRole('PARTNER_OWNER', 'PARTNER_MANAGER')")
    @Operation(summary = "Submit a new payout request with atomic balance reservation")
    public ResponseEntity<PayoutRequestDto> requestPayout(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreatePayoutRequest request) {
        Long businessId = resolveBusinessId(principal);
        PayoutRequestDto payout = partnerPayoutService.requestPayout(businessId, request, principal.getId(), idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(payout);
    }

    @GetMapping("/requests")
    @Operation(summary = "List paginated payout requests for the partner's business")
    public ResponseEntity<Page<PayoutRequestDto>> listPayoutRequests(
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 15, sort = "requestedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Long businessId = resolveBusinessId(principal);
        return ResponseEntity.ok(partnerPayoutService.listPayoutRequests(businessId, pageable));
    }

    @GetMapping("/requests/{publicId}")
    @Operation(summary = "Get detailed payout request status and transfer metadata")
    public ResponseEntity<PayoutRequestDto> getPayoutRequest(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String publicId) {
        Long businessId = resolveBusinessId(principal);
        return ResponseEntity.ok(partnerPayoutService.getPayoutRequest(businessId, publicId));
    }

    @GetMapping("/bank-accounts")
    @Operation(summary = "List registered bank accounts for the partner's business")
    public ResponseEntity<List<PartnerBankAccountDto>> listBankAccounts(@AuthenticationPrincipal UserPrincipal principal) {
        Long businessId = resolveBusinessId(principal);
        return ResponseEntity.ok(partnerPayoutService.listBankAccounts(businessId));
    }

    @PostMapping("/bank-accounts")
    @PreAuthorize("hasRole('PARTNER_OWNER')")
    @Operation(summary = "Register a new verified bank account for payout disbursements")
    public ResponseEntity<PartnerBankAccountDto> addBankAccount(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AddBankAccountRequest request) {
        Long businessId = resolveBusinessId(principal);
        PartnerBankAccountDto bankAccount = partnerPayoutService.addBankAccount(
                businessId,
                request.accountHolderName(),
                request.accountNumber(),
                request.ifscCode(),
                request.bankName(),
                request.branchName(),
                Boolean.TRUE.equals(request.isPrimary()),
                principal.getId()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(bankAccount);
    }
}

