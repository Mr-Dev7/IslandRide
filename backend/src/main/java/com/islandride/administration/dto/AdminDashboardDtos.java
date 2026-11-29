package com.islandride.administration.dto;

import java.math.BigDecimal;
import java.util.List;

public final class AdminDashboardDtos {

    private AdminDashboardDtos() {}

    public record CustomerMetrics(
            long total,
            long active,
            long suspended,
            long pending
    ) {}

    public record PartnerMetrics(
            long total,
            long pending,
            long approved,
            long rejected,
            long suspended
    ) {}

    public record VehicleMetrics(
            long total,
            long pendingReview,
            long active,
            long inactive,
            long rejected,
            long suspended
    ) {}

    public record BookingMetrics(
            long total,
            long upcoming,
            long active,
            long completed,
            long cancelled
    ) {}

    public record FinancialMetrics(
            BigDecimal totalOnlineCaptured,
            BigDecimal totalOfflineRecorded,
            BigDecimal totalPlatformCommission,
            BigDecimal totalPendingRefunds,
            BigDecimal totalCompletedRefunds,
            BigDecimal activeDepositLiability
    ) {}

    public record DistributionItemDto(
            String key,
            String label,
            long count
    ) {}

    public record TrendItemDto(
            String date,
            long bookingsCount,
            BigDecimal grossVolume,
            BigDecimal commission
    ) {}

    public record PlatformOverviewDto(
            CustomerMetrics customers,
            PartnerMetrics partners,
            VehicleMetrics vehicles,
            BookingMetrics bookings,
            FinancialMetrics financials,
            List<DistributionItemDto> bookingStatusDistribution,
            List<DistributionItemDto> vehicleCategoryDistribution,
            List<DistributionItemDto> partnerStatusDistribution,
            List<DistributionItemDto> popularHubs,
            List<TrendItemDto> recentRevenueTrends
    ) {}
}

