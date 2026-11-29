package com.islandride.commission.dto;

import com.islandride.commission.domain.LedgerDirection;
import com.islandride.commission.domain.LedgerEntryType;

import java.math.BigDecimal;
import java.time.Instant;

public final class SettlementLedgerDtos {

    private SettlementLedgerDtos() {
    }

    public record PartnerLedgerEntryDto(
            String publicId,
            Long businessId,
            String bookingPublicId,
            String bookingReference,
            LedgerEntryType entryType,
            LedgerDirection direction,
            BigDecimal grossAmount,
            BigDecimal commissionRate,
            BigDecimal commissionAmount,
            BigDecimal netAmount,
            String currency,
            String description,
            String referenceId,
            String reversalOfPublicId,
            Instant createdAt,
            String createdBy
    ) {
    }

    public record PartnerFinancialSummaryDto(
            Long businessId,
            String businessName,
            String currency,
            BigDecimal totalGrossEarnings,
            BigDecimal totalCommissionDeducted,
            BigDecimal totalNetEarnings,
            BigDecimal totalRefundAdjustments,
            BigDecimal totalPayoutsCompleted,
            BigDecimal reservedPayoutAmount,
            BigDecimal availablePayoutBalance,
            BigDecimal pendingSettlementBalance,
            BigDecimal minimumPayoutAmount,
            boolean eligibleForPayout,
            String primaryBankAccountMasked
    ) {
    }

    public record ManualAdjustmentRequest(
            @jakarta.validation.constraints.NotNull(message = "Business ID is required")
            Long businessId,

            @jakarta.validation.constraints.NotNull(message = "Adjustment direction is required")
            LedgerDirection direction,

            @jakarta.validation.constraints.NotNull(message = "Amount is required")
            @jakarta.validation.constraints.DecimalMin(value = "0.01", message = "Amount must be greater than 0")
            BigDecimal amount,

            @jakarta.validation.constraints.NotBlank(message = "Description is required for audit trail")
            String description
    ) {
    }
}
