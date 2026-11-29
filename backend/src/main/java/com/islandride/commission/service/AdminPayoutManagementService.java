package com.islandride.commission.service;

import com.islandride.administration.service.AuditLogService;
import com.islandride.commission.domain.PayoutRequest;
import com.islandride.commission.domain.PayoutStatus;
import com.islandride.commission.dto.PayoutDtos.*;
import com.islandride.commission.dto.SettlementLedgerDtos.PartnerLedgerEntryDto;
import com.islandride.commission.repository.PayoutRequestRepository;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

@Service
public class AdminPayoutManagementService {

    private static final Logger log = LoggerFactory.getLogger(AdminPayoutManagementService.class);

    private final PayoutRequestRepository payoutRequestRepository;
    private final PartnerLedgerService ledgerService;
    private final PartnerPayoutService partnerPayoutService;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public AdminPayoutManagementService(PayoutRequestRepository payoutRequestRepository,
                                        PartnerLedgerService ledgerService,
                                        PartnerPayoutService partnerPayoutService,
                                        UserRepository userRepository,
                                        AuditLogService auditLogService) {
        this.payoutRequestRepository = payoutRequestRepository;
        this.ledgerService = ledgerService;
        this.partnerPayoutService = partnerPayoutService;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public Page<PayoutRequestDto> listPayoutRequests(PayoutStatus status, Long businessId, Pageable pageable) {
        Specification<PayoutRequest> spec = (root, query, cb) -> cb.conjunction();
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (businessId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("business").get("id"), businessId));
        }
        return payoutRequestRepository.findAll(spec, pageable).map(partnerPayoutService::toDto);
    }

    @Transactional(readOnly = true)
    public PayoutRequestDto getPayoutRequest(String publicId) {
        PayoutRequest request = payoutRequestRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("PayoutRequest", "publicId", publicId));
        return partnerPayoutService.toDto(request);
    }

    @Transactional
    public PayoutRequestDto approvePayout(String publicId, Long adminUserId, ApprovePayoutRequest req) {
        PayoutRequest payout = payoutRequestRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("PayoutRequest", "publicId", publicId));

        if (payout.getStatus() != PayoutStatus.PENDING) {
            throw new BusinessRuleException("Cannot approve payout in status " + payout.getStatus() + ". Only PENDING requests may be approved.");
        }

        User admin = userRepository.findById(adminUserId).orElse(null);
        payout.setStatus(PayoutStatus.APPROVED);
        payout.setProcessedByUser(admin);
        payout.setProcessedAt(Instant.now());
        if (req != null && req.adminNotes() != null) {
            payout.setAdminNotes(req.adminNotes().trim());
        }

        PayoutRequest saved = payoutRequestRepository.save(payout);

        auditLogService.record(
                adminUserId,
                "APPROVE_PAYOUT_REQUEST",
                "PayoutRequest",
                publicId,
                Map.of("oldStatus", PayoutStatus.PENDING),
                Map.of("newStatus", PayoutStatus.APPROVED, "amount", saved.getAmount())
        );

        log.info("Admin {} approved payout request {}", adminUserId, publicId);
        return partnerPayoutService.toDto(saved);
    }

    @Transactional
    public PayoutRequestDto rejectPayout(String publicId, Long adminUserId, RejectPayoutRequest req) {
        PayoutRequest payout = payoutRequestRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("PayoutRequest", "publicId", publicId));

        if (payout.getStatus() != PayoutStatus.PENDING && payout.getStatus() != PayoutStatus.APPROVED) {
            throw new BusinessRuleException("Cannot reject payout in status " + payout.getStatus() + ". Only PENDING or APPROVED requests may be rejected.");
        }

        if (req.reason() == null || req.reason().isBlank()) {
            throw new BusinessRuleException("Rejection reason is mandatory.");
        }

        User admin = userRepository.findById(adminUserId).orElse(null);
        String oldStatus = payout.getStatus().name();
        payout.setStatus(PayoutStatus.REJECTED);
        payout.setRejectionReason(req.reason().trim());
        payout.setProcessedByUser(admin);
        payout.setProcessedAt(Instant.now());
        if (req.adminNotes() != null) {
            payout.setAdminNotes(req.adminNotes().trim());
        }

        PayoutRequest saved = payoutRequestRepository.save(payout);

        // Release the reserved balance back to the partner
        ledgerService.recordReservationRelease(saved, req.reason().trim(), admin != null ? admin.getEmail() : "ADMIN");

        auditLogService.record(
                adminUserId,
                "REJECT_PAYOUT_REQUEST",
                "PayoutRequest",
                publicId,
                Map.of("oldStatus", oldStatus),
                Map.of("newStatus", PayoutStatus.REJECTED, "reason", req.reason())
        );

        log.info("Admin {} rejected payout request {} with reason: {}", adminUserId, publicId, req.reason());
        return partnerPayoutService.toDto(saved);
    }

    @Transactional
    public PayoutRequestDto markProcessing(String publicId, Long adminUserId) {
        PayoutRequest payout = payoutRequestRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("PayoutRequest", "publicId", publicId));

        if (payout.getStatus() != PayoutStatus.APPROVED) {
            throw new BusinessRuleException("Cannot mark payout processing from status " + payout.getStatus() + ". Status must be APPROVED.");
        }

        User admin = userRepository.findById(adminUserId).orElse(null);
        payout.setStatus(PayoutStatus.PROCESSING);
        payout.setProcessedByUser(admin);
        payout.setProcessedAt(Instant.now());

        PayoutRequest saved = payoutRequestRepository.save(payout);

        auditLogService.record(
                adminUserId,
                "PROCESS_PAYOUT_REQUEST",
                "PayoutRequest",
                publicId,
                Map.of("oldStatus", PayoutStatus.APPROVED),
                Map.of("newStatus", PayoutStatus.PROCESSING)
        );

        return partnerPayoutService.toDto(saved);
    }

    @Transactional
    public PayoutRequestDto completePayout(String publicId, Long adminUserId, CompletePayoutRequest req) {
        PayoutRequest payout = payoutRequestRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("PayoutRequest", "publicId", publicId));

        if (payout.getStatus() != PayoutStatus.APPROVED && payout.getStatus() != PayoutStatus.PROCESSING) {
            throw new BusinessRuleException("Cannot complete payout in status " + payout.getStatus() + ". Status must be APPROVED or PROCESSING.");
        }

        if (req.bankUtrReference() == null || req.bankUtrReference().isBlank()) {
            throw new BusinessRuleException("Bank UTR or transfer reference is mandatory for completing payout disbursements.");
        }

        User admin = userRepository.findById(adminUserId).orElse(null);
        String oldStatus = payout.getStatus().name();
        payout.setStatus(PayoutStatus.COMPLETED);
        payout.setBankUtrReference(req.bankUtrReference().trim());
        payout.setCompletedAt(Instant.now());
        payout.setProcessedByUser(admin);
        payout.setProcessedAt(Instant.now());
        if (req.adminNotes() != null) {
            payout.setAdminNotes(req.adminNotes().trim());
        }

        PayoutRequest saved = payoutRequestRepository.save(payout);

        // Record PAYOUT_COMPLETION in the ledger
        ledgerService.recordPayoutCompletion(saved, req.bankUtrReference().trim(), admin != null ? admin.getEmail() : "ADMIN");

        auditLogService.record(
                adminUserId,
                "COMPLETE_PAYOUT_REQUEST",
                "PayoutRequest",
                publicId,
                Map.of("oldStatus", oldStatus),
                Map.of("newStatus", PayoutStatus.COMPLETED, "bankUtr", req.bankUtrReference(), "amount", saved.getAmount())
        );

        log.info("Admin {} recorded COMPLETED payout request {} with UTR: {}", adminUserId, publicId, req.bankUtrReference());
        return partnerPayoutService.toDto(saved);
    }

    @Transactional
    public PayoutRequestDto recordPayoutFailure(String publicId, Long adminUserId, FailPayoutRequest req) {
        PayoutRequest payout = payoutRequestRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("PayoutRequest", "publicId", publicId));

        if (payout.getStatus() != PayoutStatus.APPROVED && payout.getStatus() != PayoutStatus.PROCESSING) {
            throw new BusinessRuleException("Cannot mark payout failed from status " + payout.getStatus());
        }

        if (req.failureReason() == null || req.failureReason().isBlank()) {
            throw new BusinessRuleException("Failure reason is mandatory.");
        }

        User admin = userRepository.findById(adminUserId).orElse(null);
        String oldStatus = payout.getStatus().name();
        payout.setStatus(PayoutStatus.FAILED);
        payout.setFailureReason(req.failureReason().trim());
        payout.setProcessedByUser(admin);
        payout.setProcessedAt(Instant.now());
        if (req.adminNotes() != null) {
            payout.setAdminNotes(req.adminNotes().trim());
        }

        PayoutRequest saved = payoutRequestRepository.save(payout);

        // Release the reservation so partner balance is not lost due to external bank failure
        ledgerService.recordReservationRelease(saved, "Transfer failed: " + req.failureReason().trim(), admin != null ? admin.getEmail() : "ADMIN");

        auditLogService.record(
                adminUserId,
                "FAIL_PAYOUT_REQUEST",
                "PayoutRequest",
                publicId,
                Map.of("oldStatus", oldStatus),
                Map.of("newStatus", PayoutStatus.FAILED, "failureReason", req.failureReason())
        );

        log.warn("Payout request {} marked FAILED: {}", publicId, req.failureReason());
        return partnerPayoutService.toDto(saved);
    }

    @Transactional
    public PayoutRequestDto retryFailedPayout(String publicId, Long adminUserId) {
        PayoutRequest payout = payoutRequestRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("PayoutRequest", "publicId", publicId));

        if (payout.getStatus() != PayoutStatus.FAILED) {
            throw new BusinessRuleException("Only FAILED payouts can be retried. Current status: " + payout.getStatus());
        }

        // Re-check available balance
        var summary = ledgerService.calculateFinancialSummary(payout.getBusiness().getId());
        if (payout.getAmount().compareTo(summary.availablePayoutBalance()) > 0) {
            throw new BusinessRuleException("Cannot retry payout: requested amount ₹" + payout.getAmount() + " exceeds currently available balance ₹" + summary.availablePayoutBalance());
        }

        User admin = userRepository.findById(adminUserId).orElse(null);
        payout.setStatus(PayoutStatus.APPROVED);
        payout.setFailureReason(null);
        payout.setProcessedByUser(admin);
        payout.setProcessedAt(Instant.now());

        PayoutRequest saved = payoutRequestRepository.save(payout);

        // Re-reserve funds
        ledgerService.recordSettlementReservation(saved, admin != null ? admin.getEmail() : "ADMIN");

        auditLogService.record(
                adminUserId,
                "RETRY_PAYOUT_REQUEST",
                "PayoutRequest",
                publicId,
                Map.of("oldStatus", PayoutStatus.FAILED),
                Map.of("newStatus", PayoutStatus.APPROVED)
        );

        log.info("Admin {} retried failed payout request {}", adminUserId, publicId);
        return partnerPayoutService.toDto(saved);
    }

    @Transactional(readOnly = true)
    public Page<PartnerLedgerEntryDto> listAllLedgerEntries(Long businessId, Pageable pageable) {
        if (businessId != null) {
            return ledgerService.listLedgerEntries(businessId, pageable);
        }
        return ledgerService.listLedgerEntries(null, pageable);
    }
}
