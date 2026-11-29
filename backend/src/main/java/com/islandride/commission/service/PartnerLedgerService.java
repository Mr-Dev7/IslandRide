package com.islandride.commission.service;

import com.islandride.administration.domain.SystemSetting;
import com.islandride.administration.repository.SystemSettingRepository;
import com.islandride.booking.domain.Booking;
import com.islandride.booking.domain.BookingExtensionRequest;
import com.islandride.commission.domain.*;
import com.islandride.commission.dto.SettlementLedgerDtos.PartnerFinancialSummaryDto;
import com.islandride.commission.dto.SettlementLedgerDtos.PartnerLedgerEntryDto;
import com.islandride.commission.repository.PartnerLedgerEntryRepository;
import com.islandride.commission.repository.PayoutRequestRepository;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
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
import java.util.List;
import java.util.Optional;

@Service
public class PartnerLedgerService {

    private static final Logger log = LoggerFactory.getLogger(PartnerLedgerService.class);
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal DEFAULT_COMMISSION_PERCENTAGE = new BigDecimal("4.00");
    private static final BigDecimal DEFAULT_MINIMUM_PAYOUT = new BigDecimal("500.00");

    private final PartnerLedgerEntryRepository ledgerRepository;
    private final PayoutRequestRepository payoutRequestRepository;
    private final BusinessRepository businessRepository;
    private final PartnerBankAccountRepository bankAccountRepository;
    private final SystemSettingRepository systemSettingRepository;

    public PartnerLedgerService(PartnerLedgerEntryRepository ledgerRepository,
                                PayoutRequestRepository payoutRequestRepository,
                                BusinessRepository businessRepository,
                                PartnerBankAccountRepository bankAccountRepository,
                                SystemSettingRepository systemSettingRepository) {
        this.ledgerRepository = ledgerRepository;
        this.payoutRequestRepository = payoutRequestRepository;
        this.businessRepository = businessRepository;
        this.bankAccountRepository = bankAccountRepository;
        this.systemSettingRepository = systemSettingRepository;
    }

    /**
     * Resolves effective commission rate: partner-specific override takes precedence over system setting default.
     */
    @Transactional(readOnly = true)
    public BigDecimal resolveEffectiveCommissionRate(Business business) {
        if (business != null && business.getCommissionRate() != null && business.getCommissionRate().signum() >= 0) {
            return business.getCommissionRate().setScale(2, RoundingMode.HALF_UP);
        }
        return systemSettingRepository.findBySettingKey("platform.commission.default_percentage")
                .map(SystemSetting::getSettingValue)
                .map(val -> {
                    try {
                        return new BigDecimal(val.trim()).setScale(2, RoundingMode.HALF_UP);
                    } catch (Exception e) {
                        return DEFAULT_COMMISSION_PERCENTAGE;
                    }
                })
                .orElse(DEFAULT_COMMISSION_PERCENTAGE);
    }

    /**
     * Records partner earning from a captured booking. Idempotent by booking public ID.
     */
    @Transactional
    public PartnerLedgerEntry recordBookingEarning(Booking booking, BigDecimal grossRental, BigDecimal commissionRate, String actor) {
        if (booking == null || booking.getBusiness() == null) {
            throw new IllegalArgumentException("Booking with associated business is required.");
        }
        String idempotencyKey = "booking_earn_" + booking.getPublicId();
        Optional<PartnerLedgerEntry> existing = ledgerRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        BigDecimal gross = nonNegative(grossRental);
        BigDecimal rate = nonNegative(commissionRate);
        BigDecimal commission = gross.multiply(rate).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal net = gross.subtract(commission).setScale(2, RoundingMode.HALF_UP);

        PartnerLedgerEntry entry = new PartnerLedgerEntry();
        entry.setBusiness(booking.getBusiness());
        entry.setBooking(booking);
        entry.setEntryType(LedgerEntryType.BOOKING_EARNING);
        entry.setDirection(LedgerDirection.CREDIT);
        entry.setGrossAmount(gross);
        entry.setCommissionRate(rate);
        entry.setCommissionAmount(commission);
        entry.setNetAmount(net);
        entry.setDescription("Rental earnings for booking " + booking.getBookingReference() + " (" + rate + "% commission)");
        entry.setReferenceId(booking.getBookingReference());
        entry.setIdempotencyKey(idempotencyKey);
        entry.setCreatedBy(actor != null ? actor : "SYSTEM");

        log.info("Recorded BOOKING_EARNING for business {}: gross={}, commission={}, net={}",
                booking.getBusiness().getId(), gross, commission, net);
        return ledgerRepository.save(entry);
    }

    /**
     * Records partner earning from an approved booking extension. Idempotent by extension public ID.
     */
    @Transactional
    public PartnerLedgerEntry recordExtensionEarning(BookingExtensionRequest ext, String actor) {
        if (ext == null || ext.getBooking() == null || ext.getBooking().getBusiness() == null) {
            throw new IllegalArgumentException("Extension request with valid booking is required.");
        }
        String idempotencyKey = "ext_earn_" + ext.getPublicId();
        Optional<PartnerLedgerEntry> existing = ledgerRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        Booking booking = ext.getBooking();
        BigDecimal gross = nonNegative(ext.getAdditionalPrice());
        BigDecimal rate = resolveEffectiveCommissionRate(booking.getBusiness());
        BigDecimal commission = gross.multiply(rate).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal net = gross.subtract(commission).setScale(2, RoundingMode.HALF_UP);

        PartnerLedgerEntry entry = new PartnerLedgerEntry();
        entry.setBusiness(booking.getBusiness());
        entry.setBooking(booking);
        entry.setEntryType(LedgerEntryType.EXTENSION_EARNING);
        entry.setDirection(LedgerDirection.CREDIT);
        entry.setGrossAmount(gross);
        entry.setCommissionRate(rate);
        entry.setCommissionAmount(commission);
        entry.setNetAmount(net);
        entry.setDescription("Extension earnings for booking " + booking.getBookingReference() + " (+" + ext.getAdditionalHours() + "h)");
        entry.setReferenceId(ext.getPublicId());
        entry.setIdempotencyKey(idempotencyKey);
        entry.setCreatedBy(actor != null ? actor : "SYSTEM");

        log.info("Recorded EXTENSION_EARNING for business {}: gross={}, commission={}, net={}",
                booking.getBusiness().getId(), gross, commission, net);
        return ledgerRepository.save(entry);
    }

    /**
     * Records refund adjustment (clawing back partner's share of refund).
     */
    @Transactional
    public PartnerLedgerEntry recordRefundAdjustment(Booking booking, BigDecimal refundAmount, String refundPublicId, String reason, String actor) {
        if (booking == null || booking.getBusiness() == null) {
            throw new IllegalArgumentException("Booking is required for refund adjustment.");
        }
        String idempotencyKey = "refund_adj_" + (refundPublicId != null ? refundPublicId : booking.getPublicId());
        Optional<PartnerLedgerEntry> existing = ledgerRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        BigDecimal grossRefund = nonNegative(refundAmount);
        BigDecimal rate = resolveEffectiveCommissionRate(booking.getBusiness());
        // Platform refunds commission share, partner debits partner share
        BigDecimal commissionClawback = grossRefund.multiply(rate).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal netPartnerDebit = grossRefund.subtract(commissionClawback).setScale(2, RoundingMode.HALF_UP);

        PartnerLedgerEntry entry = new PartnerLedgerEntry();
        entry.setBusiness(booking.getBusiness());
        entry.setBooking(booking);
        entry.setEntryType(LedgerEntryType.REFUND_ADJUSTMENT);
        entry.setDirection(LedgerDirection.DEBIT);
        entry.setGrossAmount(grossRefund);
        entry.setCommissionRate(rate);
        entry.setCommissionAmount(commissionClawback);
        entry.setNetAmount(netPartnerDebit);
        entry.setDescription("Refund adjustment for booking " + booking.getBookingReference() + ": " + (reason != null ? reason : "Customer refund"));
        entry.setReferenceId(refundPublicId != null ? refundPublicId : booking.getBookingReference());
        entry.setIdempotencyKey(idempotencyKey);
        entry.setCreatedBy(actor != null ? actor : "SYSTEM");

        log.info("Recorded REFUND_ADJUSTMENT for business {}: gross={}, partnerDebit={}",
                booking.getBusiness().getId(), grossRefund, netPartnerDebit);
        return ledgerRepository.save(entry);
    }

    /**
     * Records reservation debit when partner requests a payout.
     */
    @Transactional
    public PartnerLedgerEntry recordSettlementReservation(PayoutRequest request, String actor) {
        String idempotencyKey = "payout_res_" + request.getPublicId();
        Optional<PartnerLedgerEntry> existing = ledgerRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        PartnerLedgerEntry entry = new PartnerLedgerEntry();
        entry.setBusiness(request.getBusiness());
        entry.setPayoutRequest(request);
        entry.setEntryType(LedgerEntryType.SETTLEMENT_RESERVATION);
        entry.setDirection(LedgerDirection.DEBIT);
        entry.setGrossAmount(request.getAmount());
        entry.setNetAmount(request.getAmount());
        entry.setDescription("Payout balance reservation for request " + request.getPublicId());
        entry.setReferenceId(request.getPublicId());
        entry.setIdempotencyKey(idempotencyKey);
        entry.setCreatedBy(actor != null ? actor : "SYSTEM");

        return ledgerRepository.save(entry);
    }

    /**
     * Releases reserved funds back to partner balance when a payout request is rejected or fails.
     */
    @Transactional
    public PartnerLedgerEntry recordReservationRelease(PayoutRequest request, String reason, String actor) {
        String idempotencyKey = "payout_rel_" + request.getPublicId();
        Optional<PartnerLedgerEntry> existing = ledgerRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        // Find original reservation entry
        PartnerLedgerEntry reservation = ledgerRepository.findByPayoutRequestId(request.getId()).stream()
                .filter(e -> e.getEntryType() == LedgerEntryType.SETTLEMENT_RESERVATION)
                .findFirst()
                .orElse(null);

        PartnerLedgerEntry entry = new PartnerLedgerEntry();
        entry.setBusiness(request.getBusiness());
        entry.setPayoutRequest(request);
        entry.setEntryType(LedgerEntryType.RESERVATION_RELEASE);
        entry.setDirection(LedgerDirection.CREDIT);
        entry.setGrossAmount(request.getAmount());
        entry.setNetAmount(request.getAmount());
        entry.setDescription("Reservation released for payout " + request.getPublicId() + ": " + (reason != null ? reason : "Rejected/Failed"));
        entry.setReferenceId(request.getPublicId());
        entry.setReversalOf(reservation);
        entry.setIdempotencyKey(idempotencyKey);
        entry.setCreatedBy(actor != null ? actor : "SYSTEM");

        return ledgerRepository.save(entry);
    }

    /**
     * Records final payout completion audit record.
     */
    @Transactional
    public PartnerLedgerEntry recordPayoutCompletion(PayoutRequest request, String utr, String actor) {
        String idempotencyKey = "payout_cmp_" + request.getPublicId();
        Optional<PartnerLedgerEntry> existing = ledgerRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        PartnerLedgerEntry entry = new PartnerLedgerEntry();
        entry.setBusiness(request.getBusiness());
        entry.setPayoutRequest(request);
        entry.setEntryType(LedgerEntryType.PAYOUT_COMPLETION);
        entry.setDirection(LedgerDirection.DEBIT);
        entry.setGrossAmount(request.getAmount());
        entry.setNetAmount(BigDecimal.ZERO); // Net zero because the debit was already recognized at reservation
        entry.setDescription("Payout completed via bank transfer (UTR: " + utr + ")");
        entry.setReferenceId(utr);
        entry.setIdempotencyKey(idempotencyKey);
        entry.setCreatedBy(actor != null ? actor : "SYSTEM");

        return ledgerRepository.save(entry);
    }

    /**
     * Records administrative manual balance adjustment with mandatory audit description.
     */
    @Transactional
    public PartnerLedgerEntry recordManualAdjustment(Long businessId, LedgerDirection direction, BigDecimal amount, String description, String actor) {
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessRuleException("Adjustment amount must be positive.");
        }
        if (description == null || description.isBlank()) {
            throw new BusinessRuleException("Adjustment description is mandatory for audit trail.");
        }
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business", "id", businessId));

        PartnerLedgerEntry entry = new PartnerLedgerEntry();
        entry.setBusiness(business);
        entry.setEntryType(LedgerEntryType.MANUAL_ADJUSTMENT);
        entry.setDirection(direction);
        entry.setGrossAmount(amount.setScale(2, RoundingMode.HALF_UP));
        entry.setNetAmount(amount.setScale(2, RoundingMode.HALF_UP));
        entry.setDescription("Manual financial adjustment: " + description.trim());
        entry.setCreatedBy(actor != null ? actor : "SYSTEM");

        log.info("Recorded MANUAL_ADJUSTMENT for business {}: direction={}, amount={}",
                businessId, direction, amount);
        return ledgerRepository.save(entry);
    }

    /**
     * Calculates the complete authoritative financial summary for a partner business.
     */
    @Transactional(readOnly = true)
    public PartnerFinancialSummaryDto calculateFinancialSummary(Long businessId) {
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business", "id", businessId));

        BigDecimal credits = ledgerRepository.sumCreditNetAmountByBusinessId(businessId);
        BigDecimal debits = ledgerRepository.sumDebitNetAmountByBusinessId(businessId);
        BigDecimal totalGross = ledgerRepository.sumGrossEarningsByBusinessId(businessId);
        BigDecimal totalCommission = ledgerRepository.sumCommissionDeductedByBusinessId(businessId);

        // Available balance is the current unsettled net balance
        BigDecimal netEarnings = credits.subtract(debits).setScale(2, RoundingMode.HALF_UP);
        BigDecimal availableBalance = netEarnings.max(BigDecimal.ZERO);

        BigDecimal completedPayouts = payoutRequestRepository.sumCompletedPayoutAmountByBusinessId(businessId);
        BigDecimal reservedAmount = payoutRequestRepository.sumReservedAmountByBusinessId(businessId);

        BigDecimal minPayout = systemSettingRepository.findBySettingKey("partner.payout.minimum_amount")
                .map(SystemSetting::getSettingValue)
                .map(val -> {
                    try {
                        return new BigDecimal(val.trim()).setScale(2, RoundingMode.HALF_UP);
                    } catch (Exception e) {
                        return DEFAULT_MINIMUM_PAYOUT;
                    }
                })
                .orElse(DEFAULT_MINIMUM_PAYOUT);

        Optional<PartnerBankAccount> primaryBank = bankAccountRepository.findByBusinessIdAndPrimaryTrue(businessId);
        String maskedBank = primaryBank.map(b -> b.getBankName() + " (" + maskAccountNumber(b.getAccountNumber()) + ")").orElse("None registered");
        boolean bankEligible = primaryBank.isPresent();
        boolean verifiedPartner = business.getVerificationStatus() == VerificationStatus.APPROVED;
        boolean eligibleForPayout = verifiedPartner && bankEligible && availableBalance.compareTo(minPayout) >= 0;

        return new PartnerFinancialSummaryDto(
                businessId,
                business.getTradeName(),
                "INR",
                totalGross,
                totalCommission,
                totalGross.subtract(totalCommission).setScale(2, RoundingMode.HALF_UP),
                BigDecimal.ZERO,
                completedPayouts,
                reservedAmount,
                availableBalance,
                netEarnings,
                minPayout,
                eligibleForPayout,
                maskedBank
        );
    }

    @Transactional(readOnly = true)
    public Page<PartnerLedgerEntryDto> listLedgerEntries(Long businessId, Pageable pageable) {
        if (businessId != null) {
            return ledgerRepository.findByBusinessIdOrderByCreatedAtDesc(businessId, pageable)
                    .map(this::toDto);
        }
        return ledgerRepository.findAll(pageable).map(this::toDto);
    }

    public PartnerLedgerEntryDto toDto(PartnerLedgerEntry entry) {
        return new PartnerLedgerEntryDto(
                entry.getPublicId(),
                entry.getBusiness() != null ? entry.getBusiness().getId() : null,
                entry.getBooking() != null ? entry.getBooking().getPublicId() : null,
                entry.getBooking() != null ? entry.getBooking().getBookingReference() : null,
                entry.getEntryType(),
                entry.getDirection(),
                entry.getGrossAmount(),
                entry.getCommissionRate(),
                entry.getCommissionAmount(),
                entry.getNetAmount(),
                entry.getCurrency(),
                entry.getDescription(),
                entry.getReferenceId(),
                entry.getReversalOf() != null ? entry.getReversalOf().getPublicId() : null,
                entry.getCreatedAt(),
                entry.getCreatedBy()
        );
    }

    private BigDecimal nonNegative(BigDecimal val) {
        return (val != null && val.signum() >= 0) ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private String maskAccountNumber(String acc) {
        if (acc == null || acc.length() < 4) return "••••";
        return "••••" + acc.substring(acc.length() - 4);
    }
}
