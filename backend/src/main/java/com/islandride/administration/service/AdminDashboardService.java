package com.islandride.administration.service;

import com.islandride.administration.dto.AdminDashboardDtos.*;
import com.islandride.booking.domain.Booking;
import com.islandride.booking.domain.BookingStatus;
import com.islandride.booking.domain.SecurityDepositRecord;
import com.islandride.booking.domain.SecurityDepositStatus;
import com.islandride.booking.repository.BookingRepository;
import com.islandride.booking.repository.SecurityDepositRecordRepository;
import com.islandride.commission.domain.Commission;
import com.islandride.commission.repository.CommissionRepository;
import com.islandride.identityaccess.domain.RoleType;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.inventory.domain.Vehicle;
import com.islandride.inventory.domain.VehicleStatus;
import com.islandride.inventory.repository.VehicleCategoryRepository;
import com.islandride.inventory.repository.VehicleRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.paymentfinance.domain.*;
import com.islandride.paymentfinance.repository.OfflineCollectionRepository;
import com.islandride.paymentfinance.repository.PaymentRepository;
import com.islandride.paymentfinance.repository.RefundRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AdminDashboardService {

    private final UserRepository userRepository;
    private final BusinessRepository businessRepository;
    private final VehicleRepository vehicleRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final OfflineCollectionRepository offlineCollectionRepository;
    private final CommissionRepository commissionRepository;
    private final SecurityDepositRecordRepository depositRecordRepository;
    private final VehicleCategoryRepository categoryRepository;

    public AdminDashboardService(UserRepository userRepository,
                                 BusinessRepository businessRepository,
                                 VehicleRepository vehicleRepository,
                                 BookingRepository bookingRepository,
                                 PaymentRepository paymentRepository,
                                 RefundRepository refundRepository,
                                 OfflineCollectionRepository offlineCollectionRepository,
                                 CommissionRepository commissionRepository,
                                 SecurityDepositRecordRepository depositRecordRepository,
                                 VehicleCategoryRepository categoryRepository) {
        this.userRepository = userRepository;
        this.businessRepository = businessRepository;
        this.vehicleRepository = vehicleRepository;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.offlineCollectionRepository = offlineCollectionRepository;
        this.commissionRepository = commissionRepository;
        this.depositRecordRepository = depositRecordRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public PlatformOverviewDto getPlatformOverview() {
        // 1. Customer metrics
        long totalCust = userRepository.countByRolesName(RoleType.ROLE_TOURIST.name());
        long activeCust = userRepository.countByRolesNameAndStatus(RoleType.ROLE_TOURIST.name(), UserStatus.ACTIVE);
        long suspCust = userRepository.countByRolesNameAndStatus(RoleType.ROLE_TOURIST.name(), UserStatus.SUSPENDED)
                + userRepository.countByRolesNameAndStatus(RoleType.ROLE_TOURIST.name(), UserStatus.LOCKED);
        long pendCust = userRepository.countByRolesNameAndStatus(RoleType.ROLE_TOURIST.name(), UserStatus.PENDING_VERIFICATION);
        CustomerMetrics custMetrics = new CustomerMetrics(totalCust, activeCust, suspCust, pendCust);

        // 2. Partner metrics
        long totalPart = businessRepository.count();
        long pendPart = businessRepository.countByVerificationStatus(VerificationStatus.UNDER_REVIEW)
                + businessRepository.countByVerificationStatus(VerificationStatus.DRAFT);
        long appPart = businessRepository.countByVerificationStatus(VerificationStatus.APPROVED);
        long rejPart = businessRepository.countByVerificationStatus(VerificationStatus.REJECTED);
        long suspPart = businessRepository.countByVerificationStatus(VerificationStatus.SUSPENDED);
        PartnerMetrics partMetrics = new PartnerMetrics(totalPart, pendPart, appPart, rejPart, suspPart);

        // 3. Vehicle metrics
        long totalVeh = vehicleRepository.countByDeletedAtIsNull();
        long pendVeh = vehicleRepository.countByStatusAndDeletedAtIsNull(VehicleStatus.PENDING_REVIEW);
        long actVeh = vehicleRepository.countByStatusAndDeletedAtIsNull(VehicleStatus.ACTIVE);
        long inactVeh = vehicleRepository.countByStatusAndDeletedAtIsNull(VehicleStatus.PAUSED);
        long rejVeh = vehicleRepository.countByStatusAndDeletedAtIsNull(VehicleStatus.REJECTED);
        long suspVeh = vehicleRepository.countByStatusAndDeletedAtIsNull(VehicleStatus.SUSPENDED);
        VehicleMetrics vehMetrics = new VehicleMetrics(totalVeh, pendVeh, actVeh, inactVeh, rejVeh, suspVeh);

        // 4. Booking metrics
        List<Booking> allBookings = bookingRepository.findAll();
        long totalBookings = allBookings.size();
        long upcomingBookings = allBookings.stream().filter(b -> b.getStatus() == BookingStatus.CONFIRMED).count();
        long activeRentals = allBookings.stream().filter(b -> b.getStatus() == BookingStatus.ACTIVE).count();
        long completedBookings = allBookings.stream().filter(b -> b.getStatus() == BookingStatus.COMPLETED).count();
        long cancelledBookings = allBookings.stream().filter(b -> b.getStatus() == BookingStatus.CANCELLED).count();
        BookingMetrics bookMetrics = new BookingMetrics(totalBookings, upcomingBookings, activeRentals, completedBookings, cancelledBookings);

        // 5. Financial metrics
        BigDecimal totalOnlineCaptured = paymentRepository.findAll().stream()
                .filter(p -> p.getPaymentMethod() == PaymentMethod.GATEWAY)
                .filter(p -> p.getStatus() == PaymentStatus.CAPTURED || p.getStatus() == PaymentStatus.REFUNDED)
                .filter(p -> !p.isDeposit())
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalOfflineRecorded = offlineCollectionRepository.findAll().stream()
                .filter(o -> "PICKUP_BALANCE".equalsIgnoreCase(o.getCollectionType()))
                .map(OfflineCollection::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalPlatformCommission = commissionRepository.findAll().stream()
                .map(Commission::getCommissionAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalPendingRefunds = refundRepository.findAll().stream()
                .filter(r -> r.getStatus() == RefundStatus.PENDING || r.getStatus() == RefundStatus.PROCESSING)
                .map(Refund::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalCompletedRefunds = refundRepository.findAll().stream()
                .filter(r -> r.getStatus() == RefundStatus.SUCCESS || r.getStatus() == RefundStatus.RECONCILED)
                .map(Refund::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal activeDepositLiability = depositRecordRepository.findAll().stream()
                .filter(d -> d.getStatus() == SecurityDepositStatus.COLLECTED || d.getStatus() == SecurityDepositStatus.INSPECTION_HOLD)
                .map(SecurityDepositRecord::getCollectedAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        FinancialMetrics finMetrics = new FinancialMetrics(
                totalOnlineCaptured, totalOfflineRecorded, totalPlatformCommission,
                totalPendingRefunds, totalCompletedRefunds, activeDepositLiability
        );

        // 6. Distributions
        Map<BookingStatus, Long> statusCounts = allBookings.stream()
                .collect(Collectors.groupingBy(Booking::getStatus, Collectors.counting()));
        List<DistributionItemDto> bookingDist = Arrays.stream(BookingStatus.values())
                .map(s -> new DistributionItemDto(s.name(), formatLabel(s.name()), statusCounts.getOrDefault(s, 0L)))
                .toList();

        List<Vehicle> allVehicles = vehicleRepository.findAll().stream()
                .filter(v -> !v.isDeleted())
                .toList();
        Map<String, Long> categoryCounts = allVehicles.stream()
                .filter(v -> v.getCategory() != null)
                .collect(Collectors.groupingBy(v -> v.getCategory().getName(), Collectors.counting()));
        List<DistributionItemDto> vehDist = categoryCounts.entrySet().stream()
                .map(e -> new DistributionItemDto(e.getKey(), e.getKey(), e.getValue()))
                .sorted(Comparator.comparing(DistributionItemDto::count).reversed())
                .toList();

        List<Business> allBusinesses = businessRepository.findAll();
        Map<VerificationStatus, Long> partnerCounts = allBusinesses.stream()
                .collect(Collectors.groupingBy(Business::getVerificationStatus, Collectors.counting()));
        List<DistributionItemDto> partnerDist = Arrays.stream(VerificationStatus.values())
                .map(s -> new DistributionItemDto(s.name(), formatLabel(s.name()), partnerCounts.getOrDefault(s, 0L)))
                .toList();

        Map<String, Long> hubCounts = allBookings.stream()
                .filter(b -> b.getPickupLocation() != null)
                .collect(Collectors.groupingBy(b -> b.getPickupLocation().getName(), Collectors.counting()));
        List<DistributionItemDto> popularHubs = hubCounts.entrySet().stream()
                .map(e -> new DistributionItemDto(e.getKey(), e.getKey(), e.getValue()))
                .sorted(Comparator.comparing(DistributionItemDto::count).reversed())
                .limit(5)
                .toList();

        // 7. Recent Revenue Trends (by booking date)
        Map<LocalDate, List<Booking>> bookingsByDate = allBookings.stream()
                .collect(Collectors.groupingBy(b -> b.getCreatedAt().atZone(ZoneId.of("Asia/Kolkata")).toLocalDate()));

        List<TrendItemDto> trends = bookingsByDate.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> {
                    String dateStr = entry.getKey().toString();
                    long count = entry.getValue().size();
                    BigDecimal gross = entry.getValue().stream()
                            .map(Booking::getTotalPayableAmount)
                            .filter(Objects::nonNull)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    BigDecimal comm = entry.getValue().stream()
                            .map(b -> b.getBaseRentalAmount() != null && b.getCommissionRateSnapshot() != null
                                    ? b.getBaseRentalAmount().multiply(b.getCommissionRateSnapshot()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                                    : BigDecimal.ZERO)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    return new TrendItemDto(dateStr, count, gross, comm);
                })
                .toList();

        return new PlatformOverviewDto(
                custMetrics, partMetrics, vehMetrics, bookMetrics, finMetrics,
                bookingDist, vehDist, partnerDist, popularHubs, trends
        );
    }

    private String formatLabel(String str) {
        if (str == null) return "";
        return Arrays.stream(str.replace("_", " ").toLowerCase(Locale.ROOT).split(" "))
                .map(w -> w.isEmpty() ? "" : Character.toUpperCase(w.charAt(0)) + w.substring(1))
                .collect(Collectors.joining(" "));
    }
}
