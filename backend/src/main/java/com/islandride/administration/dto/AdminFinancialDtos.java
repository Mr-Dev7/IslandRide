package com.islandride.administration.dto;

import java.math.BigDecimal;
import java.time.Instant;

public final class AdminFinancialDtos {

    private AdminFinancialDtos() {}

    public record CommissionRecordDto(
            Long id,
            String bookingPublicId,
            String bookingReference,
            Long businessId,
            String businessTradeName,
            BigDecimal grossBookingAmount,
            BigDecimal taxExcludedAmount,
            BigDecimal depositExcludedAmount,
            BigDecimal commissionPercentage,
            BigDecimal commissionAmount,
            BigDecimal partnerPayoutAmount,
            BigDecimal onlineCollectedAmount,
            BigDecimal offlineCollectedAmount,
            BigDecimal partnerReceivableAmount,
            String status,
            Instant createdAt
    ) {}

    public record PartnerCommissionSummaryDto(
            Long businessId,
            String businessTradeName,
            long totalBookings,
            BigDecimal totalGross,
            BigDecimal totalCommission,
            BigDecimal totalPayout,
            BigDecimal totalReceivable
    ) {}
}

