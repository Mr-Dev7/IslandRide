package com.islandride.administration.service;

import com.islandride.booking.domain.OverbookingExceptionStatus;
import com.islandride.booking.domain.SecurityDepositRecord;
import com.islandride.booking.domain.SecurityDepositStatus;
import com.islandride.booking.repository.BookingRepository;
import com.islandride.booking.repository.OverbookingExceptionRecordRepository;
import com.islandride.booking.repository.SecurityDepositRecordRepository;
import com.islandride.booking.service.BookingDtoMapper;
import com.islandride.commission.domain.Commission;
import com.islandride.commission.repository.CommissionRepository;
import com.islandride.paymentfinance.domain.OfflineCollection;
import com.islandride.paymentfinance.domain.Payment;
import com.islandride.paymentfinance.domain.PaymentMethod;
import com.islandride.paymentfinance.domain.PaymentStatus;
import com.islandride.paymentfinance.domain.Refund;
import com.islandride.paymentfinance.domain.RefundStatus;
import com.islandride.paymentfinance.dto.PaymentDtos;
import com.islandride.paymentfinance.repository.OfflineCollectionRepository;
import com.islandride.paymentfinance.repository.PaymentRepository;
import com.islandride.paymentfinance.repository.PaymentWebhookEventRepository;
import com.islandride.paymentfinance.repository.RefundRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AdminFinanceOverviewService {

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final OfflineCollectionRepository offlineCollectionRepository;
    private final SecurityDepositRecordRepository depositRepository;
    private final OverbookingExceptionRecordRepository overbookingRepository;
    private final PaymentWebhookEventRepository webhookRepository;
    private final CommissionRepository commissionRepository;

    public AdminFinanceOverviewService(PaymentRepository paymentRepository,
                                       RefundRepository refundRepository,
                                       OfflineCollectionRepository offlineCollectionRepository,
                                       SecurityDepositRecordRepository depositRepository,
                                       OverbookingExceptionRecordRepository overbookingRepository,
                                       PaymentWebhookEventRepository webhookRepository,
                                       CommissionRepository commissionRepository) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.offlineCollectionRepository = offlineCollectionRepository;
        this.depositRepository = depositRepository;
        this.overbookingRepository = overbookingRepository;
        this.webhookRepository = webhookRepository;
        this.commissionRepository = commissionRepository;
    }

    @Transactional(readOnly = true)
    public PaymentDtos.AdminFinanceOverviewDto getFinanceOverview() {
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
                .filter(java.util.Objects::nonNull)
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

        long failedRefundsCount = refundRepository.findAll().stream()
                .filter(r -> r.getStatus() == RefundStatus.FAILED)
                .count();

        long openOverbookingCount = overbookingRepository.findByStatusOrderByDetectedAtDesc(OverbookingExceptionStatus.DETECTED).size();

        PaymentDtos.SecurityDepositTrustSummaryDto depositSummary = computeDepositTrustSummary();

        var recentPayments = paymentRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 10))
                .map(BookingDtoMapper::toPaymentDto)
                .getContent();

        var recentRefunds = refundRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 10))
                .map(BookingDtoMapper::toRefundDto)
                .getContent();

        var recentWebhooks = webhookRepository.findAllByOrderByReceivedAtDesc(PageRequest.of(0, 10))
                .map(BookingDtoMapper::toWebhookDto)
                .getContent();

        var openOverbookings = overbookingRepository.findByStatusOrderByDetectedAtDesc(OverbookingExceptionStatus.DETECTED).stream()
                .map(BookingDtoMapper::toOverbookingDto)
                .toList();

        return new PaymentDtos.AdminFinanceOverviewDto(
                totalOnlineCaptured,
                totalOfflineRecorded,
                totalPlatformCommission,
                totalPendingRefunds,
                totalCompletedRefunds,
                failedRefundsCount,
                openOverbookingCount,
                depositSummary,
                recentPayments,
                recentRefunds,
                recentWebhooks,
                openOverbookings
        );
    }

    @Transactional(readOnly = true)
    public PaymentDtos.SecurityDepositTrustSummaryDto computeDepositTrustSummary() {
        List<SecurityDepositRecord> allDeposits = depositRepository.findAll();

        BigDecimal expected = allDeposits.stream()
                .map(SecurityDepositRecord::getExpectedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal collectedHeld = allDeposits.stream()
                .filter(d -> d.getStatus() == SecurityDepositStatus.COLLECTED)
                .map(SecurityDepositRecord::getCollectedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal inspectionHeld = allDeposits.stream()
                .filter(d -> d.getStatus() == SecurityDepositStatus.INSPECTION_HOLD)
                .map(SecurityDepositRecord::getCollectedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal released = allDeposits.stream()
                .map(SecurityDepositRecord::getRefundedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal forfeited = allDeposits.stream()
                .map(SecurityDepositRecord::getForfeitedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        long activeHeldCount = allDeposits.stream()
                .filter(d -> d.getStatus() == SecurityDepositStatus.COLLECTED)
                .count();

        long inspectionHoldCount = allDeposits.stream()
                .filter(d -> d.getStatus() == SecurityDepositStatus.INSPECTION_HOLD)
                .count();

        return new PaymentDtos.SecurityDepositTrustSummaryDto(
                expected,
                collectedHeld,
                inspectionHeld,
                released,
                forfeited,
                activeHeldCount,
                inspectionHoldCount
        );
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<PaymentDtos.PaymentSummaryDto> listTransactions(
            PaymentStatus status,
            PaymentMethod method,
            org.springframework.data.domain.Pageable pageable) {
        if (status != null) {
            return paymentRepository.findAll((root, query, cb) -> cb.equal(root.get("status"), status), pageable)
                    .map(BookingDtoMapper::toPaymentDto);
        }
        return paymentRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(BookingDtoMapper::toPaymentDto);
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<com.islandride.administration.dto.AdminFinancialDtos.CommissionRecordDto> listCommissions(
            Long businessId,
            org.springframework.data.domain.Pageable pageable) {
        org.springframework.data.domain.Page<Commission> page = (businessId != null)
                ? commissionRepository.findByBusinessIdOrderByCreatedAtDesc(businessId, pageable)
                : commissionRepository.findAllByOrderByCreatedAtDesc(pageable);

        return page.map(this::toCommissionDto);
    }

    @Transactional(readOnly = true)
    public List<com.islandride.administration.dto.AdminFinancialDtos.PartnerCommissionSummaryDto> getPartnerCommissionSummaries() {
        List<Commission> all = commissionRepository.findAll();
        Map<Long, List<Commission>> byBusiness = all.stream()
                .filter(c -> c.getBusiness() != null)
                .collect(Collectors.groupingBy(c -> c.getBusiness().getId()));

        return byBusiness.entrySet().stream()
                .map(entry -> {
                    Long bId = entry.getKey();
                    List<Commission> list = entry.getValue();
                    String tradeName = list.get(0).getBusiness().getTradeName();
                    long bookingsCount = list.size();
                    BigDecimal totalGross = list.stream()
                            .map(Commission::getGrossBookingAmount)
                            .filter(Objects::nonNull)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    BigDecimal totalCommission = list.stream()
                            .map(Commission::getCommissionAmount)
                            .filter(Objects::nonNull)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    BigDecimal totalPayout = list.stream()
                            .map(Commission::getPartnerPayoutAmount)
                            .filter(Objects::nonNull)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    BigDecimal totalReceivable = list.stream()
                            .map(Commission::getPartnerReceivableAmount)
                            .filter(Objects::nonNull)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    return new com.islandride.administration.dto.AdminFinancialDtos.PartnerCommissionSummaryDto(
                            bId, tradeName, bookingsCount, totalGross, totalCommission, totalPayout, totalReceivable
                    );
                })
                .sorted(Comparator.comparing(com.islandride.administration.dto.AdminFinancialDtos.PartnerCommissionSummaryDto::totalGross).reversed())
                .toList();
    }

    private com.islandride.administration.dto.AdminFinancialDtos.CommissionRecordDto toCommissionDto(Commission c) {
        String bookingPubId = c.getBooking() != null ? c.getBooking().getPublicId() : null;
        String bookingRef = c.getBooking() != null ? c.getBooking().getBookingReference() : null;
        Long bId = c.getBusiness() != null ? c.getBusiness().getId() : null;
        String tradeName = c.getBusiness() != null ? c.getBusiness().getTradeName() : null;

        return new com.islandride.administration.dto.AdminFinancialDtos.CommissionRecordDto(
                c.getId(),
                bookingPubId,
                bookingRef,
                bId,
                tradeName,
                c.getGrossBookingAmount(),
                c.getTaxExcludedAmount(),
                c.getDepositExcludedAmount(),
                c.getCommissionPercentage(),
                c.getCommissionAmount(),
                c.getPartnerPayoutAmount(),
                c.getOnlineCollectedAmount(),
                c.getOfflineCollectedAmount(),
                c.getPartnerReceivableAmount(),
                c.getStatus() != null ? c.getStatus().name() : null,
                c.getCreatedAt()
        );
    }
}
