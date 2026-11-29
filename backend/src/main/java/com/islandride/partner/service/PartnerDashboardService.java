package com.islandride.partner.service;

import com.islandride.booking.domain.BookingStatus;
import com.islandride.booking.repository.BookingExtensionRequestRepository;
import com.islandride.booking.repository.BookingRepository;
import com.islandride.core.security.UserPrincipal;
import com.islandride.inventory.domain.AvailabilityBlockStatus;
import com.islandride.inventory.domain.BlockType;
import com.islandride.inventory.domain.VehicleStatus;
import com.islandride.inventory.repository.VehicleRepository;
import com.islandride.inventory.repository.VehicleUnavailabilityRepository;
import com.islandride.notifications.repository.NotificationRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.dto.PartnerDashboardDtos;
import com.islandride.partner.dto.PartnerFinancialDtos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class PartnerDashboardService {

    private final PartnerDocumentService partnerDocumentService;
    private final VehicleRepository vehicleRepository;
    private final BookingRepository bookingRepository;
    private final BookingExtensionRequestRepository extensionRequestRepository;
    private final VehicleUnavailabilityRepository unavailabilityRepository;
    private final PartnerFinancialService partnerFinancialService;
    private final NotificationRepository notificationRepository;

    public PartnerDashboardService(PartnerDocumentService partnerDocumentService,
                                   VehicleRepository vehicleRepository,
                                   BookingRepository bookingRepository,
                                   BookingExtensionRequestRepository extensionRequestRepository,
                                   VehicleUnavailabilityRepository unavailabilityRepository,
                                   PartnerFinancialService partnerFinancialService,
                                   NotificationRepository notificationRepository) {
        this.partnerDocumentService = partnerDocumentService;
        this.vehicleRepository = vehicleRepository;
        this.bookingRepository = bookingRepository;
        this.extensionRequestRepository = extensionRequestRepository;
        this.unavailabilityRepository = unavailabilityRepository;
        this.partnerFinancialService = partnerFinancialService;
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public PartnerDashboardDtos.PartnerDashboardSummaryDto getDashboardSummary(UserPrincipal principal) {
        Business business = partnerDocumentService.resolveBusiness(principal);
        Long businessId = business.getId();
        List<Long> businessIds = List.of(businessId);
        Instant now = Instant.now();

        // 1. Business Summary
        PartnerDashboardDtos.BusinessSummary busSummary = new PartnerDashboardDtos.BusinessSummary(
                business.getPublicId(),
                business.getTradeName(),
                business.getLegalName(),
                business.getVerificationStatus().name(),
                business.getRejectionReason(),
                business.getGstin(),
                business.getPanNumber(),
                business.getCommissionRate()
        );

        // 2. Fleet Metrics
        long totalVehicles = vehicleRepository.countByBusinessIdInAndDeletedAtIsNull(businessIds);
        long activeVehicles = vehicleRepository.countByBusinessIdInAndDeletedAtIsNullAndStatus(businessIds, VehicleStatus.ACTIVE);
        long pendingReviewVehicles = vehicleRepository.countByBusinessIdInAndDeletedAtIsNullAndStatus(businessIds, VehicleStatus.PENDING_REVIEW);
        long rejectedVehicles = vehicleRepository.countByBusinessIdInAndDeletedAtIsNullAndStatus(businessIds, VehicleStatus.REJECTED);
        long pausedVehicles = vehicleRepository.countByBusinessIdInAndDeletedAtIsNullAndStatus(businessIds, VehicleStatus.PAUSED);
        long maintenanceVehicles = vehicleRepository.countByBusinessIdInAndDeletedAtIsNullAndStatus(businessIds, VehicleStatus.MAINTENANCE);

        PartnerDashboardDtos.FleetMetrics fleetMetrics = new PartnerDashboardDtos.FleetMetrics(
                totalVehicles,
                activeVehicles,
                pendingReviewVehicles,
                rejectedVehicles,
                pausedVehicles,
                maintenanceVehicles
        );

        // 3. Booking Metrics
        long pendingApprovalCount = bookingRepository.countByBusinessIdInAndStatus(businessIds, BookingStatus.AWAITING_PARTNER_APPROVAL);
        long upcomingCount = bookingRepository.countByBusinessIdInAndStatusIn(businessIds, List.of(BookingStatus.CONFIRMED, BookingStatus.APPROVED, BookingStatus.PENDING_PAYMENT));
        long activeCount = bookingRepository.countByBusinessIdInAndStatus(businessIds, BookingStatus.ACTIVE);
        long completedCount = bookingRepository.countByBusinessIdInAndStatus(businessIds, BookingStatus.COMPLETED);
        long cancelledCount = bookingRepository.countByBusinessIdInAndStatusIn(businessIds, List.of(BookingStatus.CANCELLED, BookingStatus.NO_SHOW, BookingStatus.EXPIRED, BookingStatus.REJECTED));
        long pendingExtensionsCount = extensionRequestRepository.countPendingByBusinessId(businessId);

        PartnerDashboardDtos.BookingMetrics bookingMetrics = new PartnerDashboardDtos.BookingMetrics(
                pendingApprovalCount,
                upcomingCount,
                activeCount,
                completedCount,
                cancelledCount,
                pendingExtensionsCount
        );

        // 4. Availability Metrics
        long activeOffline = unavailabilityRepository.countActiveByBusinessIdsAndBlockType(businessIds, AvailabilityBlockStatus.ACTIVE, BlockType.OFFLINE_RENTAL, now);
        long activeMaint = unavailabilityRepository.countActiveByBusinessIdsAndBlockType(businessIds, AvailabilityBlockStatus.ACTIVE, BlockType.MAINTENANCE, now);

        PartnerDashboardDtos.AvailabilityMetrics availMetrics = new PartnerDashboardDtos.AvailabilityMetrics(
                activeOffline,
                activeMaint
        );

        // 5. Financial Summary
        PartnerDashboardDtos.FinancialSummary finSummary;
        try {
            PartnerFinancialDtos.PartnerFinancialOverviewDto fin = partnerFinancialService.getFinancialOverview(businessId);
            finSummary = new PartnerDashboardDtos.FinancialSummary(
                    fin.totalGrossBookings(),
                    fin.totalCommissionDeducted(),
                    fin.totalNetEarnings(),
                    fin.pendingSettlementBalance(),
                    fin.totalSettledPaidOut(),
                    fin.openReceivablesBalance()
            );
        } catch (Exception ex) {
            finSummary = new PartnerDashboardDtos.FinancialSummary(
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
            );
        }

        // 6. Unread Notifications
        long unreadCount = notificationRepository.countByUserIdAndReadAtIsNull(principal.getId());

        // 7. Actionable Alerts
        List<PartnerDashboardDtos.DashboardAlertDto> alerts = new ArrayList<>();
        if (business.getVerificationStatus() == VerificationStatus.DRAFT) {
            alerts.add(new PartnerDashboardDtos.DashboardAlertDto(
                    "KYC_DRAFT",
                    "Complete Partner Onboarding",
                    "Upload your PAN and trade compliance documents to submit your business for activation.",
                    "/partner/profile",
                    "WARNING"
            ));
        } else if (business.getVerificationStatus() == VerificationStatus.REJECTED) {
            alerts.add(new PartnerDashboardDtos.DashboardAlertDto(
                    "KYC_REJECTED",
                    "Business Verification Rejected",
                    "Admin feedback: " + (business.getRejectionReason() != null ? business.getRejectionReason() : "Requirements not met") + ". Please correct and resubmit.",
                    "/partner/profile",
                    "ERROR"
            ));
        } else if (business.getVerificationStatus() == VerificationStatus.UNDER_REVIEW) {
            alerts.add(new PartnerDashboardDtos.DashboardAlertDto(
                    "KYC_UNDER_REVIEW",
                    "Verification in Progress",
                    "Your business documents are being reviewed by platform administration.",
                    "/partner/profile",
                    "INFO"
            ));
        }

        if (pendingApprovalCount > 0) {
            alerts.add(new PartnerDashboardDtos.DashboardAlertDto(
                    "PENDING_APPROVAL",
                    "Pending Booking Requests",
                    "You have " + pendingApprovalCount + " booking request(s) awaiting your approval.",
                    "/partner/bookings",
                    "WARNING"
            ));
        }

        if (pendingExtensionsCount > 0) {
            alerts.add(new PartnerDashboardDtos.DashboardAlertDto(
                    "PENDING_EXTENSION",
                    "Rental Extension Requests",
                    "You have " + pendingExtensionsCount + " customer extension request(s) awaiting your decision.",
                    "/partner/bookings",
                    "INFO"
            ));
        }

        if (rejectedVehicles > 0) {
            alerts.add(new PartnerDashboardDtos.DashboardAlertDto(
                    "VEHICLE_REJECTED",
                    "Vehicles Need Revision",
                    rejectedVehicles + " vehicle(s) were rejected during moderation. Review moderation notes to revise.",
                    "/partner/fleet",
                    "WARNING"
            ));
        }

        return new PartnerDashboardDtos.PartnerDashboardSummaryDto(
                busSummary,
                fleetMetrics,
                bookingMetrics,
                availMetrics,
                finSummary,
                unreadCount,
                alerts
        );
    }
}
