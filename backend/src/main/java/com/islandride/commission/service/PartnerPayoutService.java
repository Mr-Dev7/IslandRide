package com.islandride.commission.service;

import com.islandride.administration.service.AuditLogService;
import com.islandride.commission.domain.PayoutRequest;
import com.islandride.commission.domain.PayoutStatus;
import com.islandride.commission.dto.PayoutDtos.*;
import com.islandride.commission.repository.PayoutRequestRepository;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.core.security.TenantSecurityService;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.PartnerBankAccount;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.PartnerBankAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class PartnerPayoutService {

    private static final Logger log = LoggerFactory.getLogger(PartnerPayoutService.class);

    private final PayoutRequestRepository payoutRequestRepository;
    private final PartnerLedgerService ledgerService;
    private final BusinessRepository businessRepository;
    private final PartnerBankAccountRepository bankAccountRepository;
    private final UserRepository userRepository;
    private final TenantSecurityService tenantSecurityService;
    private final AuditLogService auditLogService;

    public PartnerPayoutService(PayoutRequestRepository payoutRequestRepository,
                                PartnerLedgerService ledgerService,
                                BusinessRepository businessRepository,
                                PartnerBankAccountRepository bankAccountRepository,
                                UserRepository userRepository,
                                TenantSecurityService tenantSecurityService,
                                AuditLogService auditLogService) {
        this.payoutRequestRepository = payoutRequestRepository;
        this.ledgerService = ledgerService;
        this.businessRepository = businessRepository;
        this.bankAccountRepository = bankAccountRepository;
        this.userRepository = userRepository;
        this.tenantSecurityService = tenantSecurityService;
        this.auditLogService = auditLogService;
    }

    /**
     * Submits a partner payout request with atomic balance reservation.
     */
    @Transactional
    public PayoutRequestDto requestPayout(Long businessId, CreatePayoutRequest req, Long userId, String idempotencyKey) {
        tenantSecurityService.requireBusinessWriteAccess(businessId);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = payoutRequestRepository.findByIdempotencyKey(idempotencyKey.trim());
            if (existing.isPresent()) {
                log.info("Returning existing payout request for idempotency key: {}", idempotencyKey);
                return toDto(existing.get());
            }
        }

        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business", "id", businessId));

        if (business.getVerificationStatus() != VerificationStatus.APPROVED) {
            throw new BusinessRuleException("Only approved partner businesses can request payouts. Current status: " + business.getVerificationStatus());
        }

        BigDecimal requestedAmount = req.amount() != null ? req.amount().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        if (requestedAmount.compareTo(new BigDecimal("1.00")) < 0) {
            throw new BusinessRuleException("Payout request amount must be at least ₹1.00.");
        }

        var summary = ledgerService.calculateFinancialSummary(businessId);
        if (requestedAmount.compareTo(summary.minimumPayoutAmount()) < 0) {
            throw new BusinessRuleException("Requested amount ₹" + requestedAmount + " is below minimum allowed payout ₹" + summary.minimumPayoutAmount());
        }

        if (requestedAmount.compareTo(summary.availablePayoutBalance()) > 0) {
            throw new BusinessRuleException("Requested payout amount ₹" + requestedAmount + " exceeds available payout balance ₹" + summary.availablePayoutBalance());
        }

        PartnerBankAccount bankAccount;
        if (req.bankAccountPublicId() != null && !req.bankAccountPublicId().isBlank()) {
            bankAccount = bankAccountRepository.findByPublicIdAndBusinessId(req.bankAccountPublicId(), businessId)
                    .orElseThrow(() -> new BusinessRuleException("Specified bank account not found or does not belong to this business."));
        } else {
            bankAccount = bankAccountRepository.findByBusinessIdAndPrimaryTrue(businessId)
                    .orElseGet(() -> {
                        List<PartnerBankAccount> all = bankAccountRepository.findByBusinessId(businessId);
                        if (all.isEmpty()) {
                            throw new BusinessRuleException("No bank account registered for business. Please add a bank account before requesting payouts.");
                        }
                        return all.get(0);
                    });
        }

        User requester = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        PayoutRequest payout = new PayoutRequest();
        payout.setBusiness(business);
        payout.setBankAccount(bankAccount);
        payout.setAmount(requestedAmount);
        payout.setStatus(PayoutStatus.PENDING);
        payout.setRequestedByUser(requester);
        payout.setRequestedAt(Instant.now());
        payout.setIdempotencyKey(idempotencyKey);
        payout.setAdminNotes(req.notes() != null && !req.notes().isBlank() ? req.notes().trim() : null);

        PayoutRequest saved = payoutRequestRepository.save(payout);

        // Atomically debit available balance in the ledger via SETTLEMENT_RESERVATION
        ledgerService.recordSettlementReservation(saved, requester.getEmail());

        auditLogService.record(
                userId,
                "CREATE_PAYOUT_REQUEST",
                "PayoutRequest",
                saved.getPublicId(),
                null,
                Map.of("amount", requestedAmount, "businessId", businessId, "bankAccount", bankAccount.getBankName())
        );

        log.info("Partner payout request created: publicId={}, businessId={}, amount={}",
                saved.getPublicId(), businessId, requestedAmount);

        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public Page<PayoutRequestDto> listPayoutRequests(Long businessId, Pageable pageable) {
        tenantSecurityService.requireBusinessReadAccess(businessId);
        return payoutRequestRepository.findByBusinessIdOrderByRequestedAtDesc(businessId, pageable)
                .map(this::toDto);
    }

    @Transactional(readOnly = true)
    public PayoutRequestDto getPayoutRequest(Long businessId, String publicId) {
        tenantSecurityService.requireBusinessReadAccess(businessId);
        PayoutRequest request = payoutRequestRepository.findByPublicIdAndBusinessId(publicId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException("PayoutRequest", "publicId", publicId));
        return toDto(request);
    }

    @Transactional(readOnly = true)
    public List<PartnerBankAccountDto> listBankAccounts(Long businessId) {
        tenantSecurityService.requireBusinessReadAccess(businessId);
        return bankAccountRepository.findByBusinessId(businessId).stream()
                .map(this::toBankDto)
                .toList();
    }

    @Transactional
    public PartnerBankAccountDto addBankAccount(Long businessId,
                                                String accountHolderName,
                                                String accountNumber,
                                                String ifscCode,
                                                String bankName,
                                                String branchName,
                                                boolean isPrimary,
                                                Long userId) {
        tenantSecurityService.requireBusinessWriteAccess(businessId);
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business", "id", businessId));

        if (accountHolderName == null || accountHolderName.isBlank()
                || accountNumber == null || accountNumber.isBlank()
                || ifscCode == null || ifscCode.isBlank()
                || bankName == null || bankName.isBlank()) {
            throw new BusinessRuleException("Account holder name, account number, IFSC code, and bank name are required.");
        }

        if (isPrimary) {
            bankAccountRepository.findByBusinessIdAndPrimaryTrue(businessId)
                    .ifPresent(existingPrimary -> {
                        existingPrimary.setPrimary(false);
                        bankAccountRepository.save(existingPrimary);
                    });
        }

        PartnerBankAccount bankAccount = new PartnerBankAccount();
        bankAccount.setBusiness(business);
        bankAccount.setAccountHolderName(accountHolderName.trim());
        bankAccount.setAccountNumber(accountNumber.trim());
        bankAccount.setIfscCode(ifscCode.trim().toUpperCase());
        bankAccount.setBankName(bankName.trim());
        bankAccount.setBranchName(branchName != null ? branchName.trim() : null);
        bankAccount.setPrimary(isPrimary);
        bankAccount.setVerified(true);

        PartnerBankAccount saved = bankAccountRepository.save(bankAccount);

        auditLogService.record(
                userId,
                "ADD_PARTNER_BANK_ACCOUNT",
                "PartnerBankAccount",
                saved.getPublicId(),
                null,
                Map.of("bankName", bankName, "businessId", businessId, "last4", mask(accountNumber))
        );

        return toBankDto(saved);
    }

    public PayoutRequestDto toDto(PayoutRequest p) {
        PartnerBankAccount b = p.getBankAccount();
        return new PayoutRequestDto(
                p.getPublicId(),
                p.getBusiness() != null ? p.getBusiness().getId() : null,
                p.getBusiness() != null ? p.getBusiness().getTradeName() : null,
                p.getAmount(),
                p.getCurrency(),
                p.getStatus(),
                b != null ? b.getBankName() : null,
                b != null ? b.getAccountHolderName() : null,
                b != null ? mask(b.getAccountNumber()) : null,
                b != null ? b.getIfscCode() : null,
                p.getRejectionReason(),
                p.getFailureReason(),
                p.getBankUtrReference(),
                p.getAdminNotes(),
                p.getRequestedByUser() != null ? p.getRequestedByUser().getEmail() : null,
                p.getRequestedAt(),
                p.getProcessedAt(),
                p.getCompletedAt()
        );
    }

    public PartnerBankAccountDto toBankDto(PartnerBankAccount b) {
        return new PartnerBankAccountDto(
                b.getPublicId(),
                b.getAccountHolderName(),
                mask(b.getAccountNumber()),
                b.getBankName(),
                b.getBranchName(),
                b.getIfscCode(),
                b.isPrimary(),
                b.isVerified()
        );
    }

    private String mask(String acc) {
        if (acc == null || acc.length() < 4) return "••••";
        return "••••" + acc.substring(acc.length() - 4);
    }
}

