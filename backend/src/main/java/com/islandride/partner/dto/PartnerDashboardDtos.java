package com.islandride.partner.dto;

import java.math.BigDecimal;
import java.util.List;

public final class PartnerDashboardDtos {

    private PartnerDashboardDtos() {}

    public record PartnerDashboardSummaryDto(
            BusinessSummary business,
            FleetMetrics fleet,
            BookingMetrics bookings,
            AvailabilityMetrics availability,
            FinancialSummary financials,
            long unreadNotificationsCount,
            List<DashboardAlertDto> alerts
    ) {}

    public record BusinessSummary(
            String publicId,
            String tradeName,
            String legalName,
            String verificationStatus,
            String rejectionReason,
            String gstin,
            String panNumber,
            BigDecimal commissionRate
    ) {}

    public record FleetMetrics(
            long totalVehicles,
            long activeVehicles,
            long pendingReviewVehicles,
            long rejectedVehicles,
            long pausedVehicles,
            long maintenanceVehicles
    ) {}

    public record BookingMetrics(
            long pendingApprovalCount,
            long upcomingCount,
            long activeCount,
            long completedCount,
            long cancelledCount,
            long pendingExtensionsCount
    ) {}

    public record AvailabilityMetrics(
            long activeOfflineBlocksCount,
            long activeMaintenanceBlocksCount
    ) {}

    public record FinancialSummary(
            BigDecimal totalGrossBookings,
            BigDecimal totalCommissionDeducted,
            BigDecimal totalNetEarnings,
            BigDecimal pendingSettlementBalance,
            BigDecimal settledPayouts,
            BigDecimal openReceivablesBalance
    ) {}

    public record DashboardAlertDto(
            String type,
            String title,
            String message,
            String actionUrl,
            String severity // INFO, WARNING, ERROR, SUCCESS
    ) {}
}

