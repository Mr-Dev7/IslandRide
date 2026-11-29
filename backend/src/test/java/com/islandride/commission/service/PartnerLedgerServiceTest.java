package com.islandride.commission.service;

import com.islandride.administration.repository.SystemSettingRepository;
import com.islandride.booking.domain.Booking;
import com.islandride.booking.domain.BookingExtensionRequest;
import com.islandride.commission.domain.LedgerDirection;
import com.islandride.commission.domain.LedgerEntryType;
import com.islandride.commission.domain.PartnerLedgerEntry;
import com.islandride.commission.domain.PayoutRequest;
import com.islandride.commission.domain.PayoutStatus;
import com.islandride.commission.dto.SettlementLedgerDtos.PartnerFinancialSummaryDto;
import com.islandride.commission.repository.PartnerLedgerEntryRepository;
import com.islandride.commission.repository.PayoutRequestRepository;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.PartnerBankAccount;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.PartnerBankAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PartnerLedgerServiceTest {

    @Mock
    private PartnerLedgerEntryRepository ledgerRepository;
    @Mock
    private PayoutRequestRepository payoutRequestRepository;
    @Mock
    private BusinessRepository businessRepository;
    @Mock
    private PartnerBankAccountRepository bankAccountRepository;
    @Mock
    private SystemSettingRepository systemSettingRepository;

    private PartnerLedgerService ledgerService;
    private Business testBusiness;

    @BeforeEach
    void setUp() {
        ledgerService = new PartnerLedgerService(
                ledgerRepository,
                payoutRequestRepository,
                businessRepository,
                bankAccountRepository,
                systemSettingRepository
        );

        testBusiness = new Business();
        testBusiness.setId(10L);
        testBusiness.setLegalName("Havelock Island Rentals Pvt Ltd");
        testBusiness.setTradeName("Havelock Island Rentals");
        testBusiness.setCommissionRate(new BigDecimal("10.00"));
        testBusiness.setVerificationStatus(com.islandride.partner.domain.VerificationStatus.APPROVED);
    }

    @Test
    @DisplayName("recordBookingEarning calculates 10% commission, nets correctly and persists ledger entry")
    void recordBookingEarning_success() {
        Booking booking = new Booking();
        booking.setId(101L);
        booking.setPublicId("bkg_test_001");
        booking.setBookingReference("IR-2026-BKG01");
        booking.setBusiness(testBusiness);

        when(ledgerRepository.findByIdempotencyKey("booking_earn_bkg_test_001")).thenReturn(Optional.empty());
        when(ledgerRepository.save(any(PartnerLedgerEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PartnerLedgerEntry entry = ledgerService.recordBookingEarning(
                booking,
                new BigDecimal("5000.00"),
                new BigDecimal("10.00"),
                "SYSTEM"
        );

        assertThat(entry).isNotNull();
        assertThat(entry.getEntryType()).isEqualTo(LedgerEntryType.BOOKING_EARNING);
        assertThat(entry.getDirection()).isEqualTo(LedgerDirection.CREDIT);
        assertThat(entry.getGrossAmount()).isEqualByComparingTo("5000.00");
        assertThat(entry.getCommissionRate()).isEqualByComparingTo("10.00");
        assertThat(entry.getCommissionAmount()).isEqualByComparingTo("500.00");
        assertThat(entry.getNetAmount()).isEqualByComparingTo("4500.00");
        assertThat(entry.getIdempotencyKey()).isEqualTo("booking_earn_bkg_test_001");
        verify(ledgerRepository).save(any(PartnerLedgerEntry.class));
    }

    @Test
    @DisplayName("recordBookingEarning is idempotent when duplicate booking event arrives")
    void recordBookingEarning_idempotent() {
        Booking booking = new Booking();
        booking.setPublicId("bkg_test_dup");
        booking.setBusiness(testBusiness);

        PartnerLedgerEntry existingEntry = new PartnerLedgerEntry();
        existingEntry.setIdempotencyKey("booking_earn_bkg_test_dup");
        when(ledgerRepository.findByIdempotencyKey("booking_earn_bkg_test_dup")).thenReturn(Optional.of(existingEntry));

        PartnerLedgerEntry result = ledgerService.recordBookingEarning(
                booking,
                new BigDecimal("3000.00"),
                new BigDecimal("10.00"),
                "SYSTEM"
        );

        assertThat(result).isSameAs(existingEntry);
        verify(ledgerRepository, never()).save(any(PartnerLedgerEntry.class));
    }

    @Test
    @DisplayName("recordExtensionEarning calculates extension commission and stores credit entry")
    void recordExtensionEarning_success() {
        Booking booking = new Booking();
        booking.setPublicId("bkg_ext_001");
        booking.setBookingReference("IR-EXT-001");
        booking.setBusiness(testBusiness);

        BookingExtensionRequest ext = new BookingExtensionRequest();
        ext.setPublicId("ext_req_001");
        ext.setBooking(booking);
        ext.setAdditionalPrice(new BigDecimal("1200.00"));
        ext.setAdditionalHours(6);

        when(ledgerRepository.findByIdempotencyKey("ext_earn_ext_req_001")).thenReturn(Optional.empty());
        when(ledgerRepository.save(any(PartnerLedgerEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PartnerLedgerEntry entry = ledgerService.recordExtensionEarning(ext, "OPERATOR");

        assertThat(entry).isNotNull();
        assertThat(entry.getEntryType()).isEqualTo(LedgerEntryType.EXTENSION_EARNING);
        assertThat(entry.getDirection()).isEqualTo(LedgerDirection.CREDIT);
        assertThat(entry.getGrossAmount()).isEqualByComparingTo("1200.00");
        // 10% commission of 1200 = 120, net = 1080
        assertThat(entry.getCommissionAmount()).isEqualByComparingTo("120.00");
        assertThat(entry.getNetAmount()).isEqualByComparingTo("1080.00");
    }

    @Test
    @DisplayName("recordRefundAdjustment claws back partner share proportionally with debit entry")
    void recordRefundAdjustment_success() {
        Booking booking = new Booking();
        booking.setPublicId("bkg_ref_001");
        booking.setBookingReference("IR-REF-001");
        booking.setBusiness(testBusiness);

        when(ledgerRepository.findByIdempotencyKey("refund_adj_ref_public_99")).thenReturn(Optional.empty());
        when(ledgerRepository.save(any(PartnerLedgerEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Refund 2000 gross. Partner commission is 10%, platform claws back 200, partner net debit = 1800
        PartnerLedgerEntry entry = ledgerService.recordRefundAdjustment(
                booking,
                new BigDecimal("2000.00"),
                "ref_public_99",
                "Customer early return",
                "ADMIN"
        );

        assertThat(entry).isNotNull();
        assertThat(entry.getEntryType()).isEqualTo(LedgerEntryType.REFUND_ADJUSTMENT);
        assertThat(entry.getDirection()).isEqualTo(LedgerDirection.DEBIT);
        assertThat(entry.getGrossAmount()).isEqualByComparingTo("2000.00");
        assertThat(entry.getCommissionAmount()).isEqualByComparingTo("200.00");
        assertThat(entry.getNetAmount()).isEqualByComparingTo("1800.00");
    }

    @Test
    @DisplayName("recordSettlementReservation creates DEBIT ledger entry to lock funds")
    void recordSettlementReservation_success() {
        PayoutRequest request = new PayoutRequest();
        request.setId(55L);
        request.setPublicId("por_res_001");
        request.setBusiness(testBusiness);
        request.setAmount(new BigDecimal("15000.00"));

        when(ledgerRepository.findByIdempotencyKey("payout_res_por_res_001")).thenReturn(Optional.empty());
        when(ledgerRepository.save(any(PartnerLedgerEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PartnerLedgerEntry entry = ledgerService.recordSettlementReservation(request, "PARTNER");

        assertThat(entry).isNotNull();
        assertThat(entry.getEntryType()).isEqualTo(LedgerEntryType.SETTLEMENT_RESERVATION);
        assertThat(entry.getDirection()).isEqualTo(LedgerDirection.DEBIT);
        assertThat(entry.getNetAmount()).isEqualByComparingTo("15000.00");
    }

    @Test
    @DisplayName("recordReservationRelease creates CREDIT reversal entry to unlock reserved funds")
    void recordReservationRelease_success() {
        PayoutRequest request = new PayoutRequest();
        request.setId(55L);
        request.setPublicId("por_rel_001");
        request.setBusiness(testBusiness);
        request.setAmount(new BigDecimal("15000.00"));

        PartnerLedgerEntry origRes = new PartnerLedgerEntry();
        origRes.setEntryType(LedgerEntryType.SETTLEMENT_RESERVATION);
        origRes.setNetAmount(new BigDecimal("15000.00"));

        when(ledgerRepository.findByIdempotencyKey("payout_rel_por_rel_001")).thenReturn(Optional.empty());
        when(ledgerRepository.findByPayoutRequestId(55L)).thenReturn(List.of(origRes));
        when(ledgerRepository.save(any(PartnerLedgerEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PartnerLedgerEntry release = ledgerService.recordReservationRelease(request, "Bank account invalid", "ADMIN");

        assertThat(release).isNotNull();
        assertThat(release.getEntryType()).isEqualTo(LedgerEntryType.RESERVATION_RELEASE);
        assertThat(release.getDirection()).isEqualTo(LedgerDirection.CREDIT);
        assertThat(release.getNetAmount()).isEqualByComparingTo("15000.00");
        assertThat(release.getReversalOf()).isSameAs(origRes);
    }

    @Test
    @DisplayName("recordManualAdjustment saves audit entry with positive amount and description")
    void recordManualAdjustment_success() {
        when(businessRepository.findById(10L)).thenReturn(Optional.of(testBusiness));
        when(ledgerRepository.save(any(PartnerLedgerEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PartnerLedgerEntry entry = ledgerService.recordManualAdjustment(
                10L,
                LedgerDirection.CREDIT,
                new BigDecimal("750.50"),
                "Reimbursement for ferry ticket",
                "SUPER_ADMIN"
        );

        assertThat(entry).isNotNull();
        assertThat(entry.getEntryType()).isEqualTo(LedgerEntryType.MANUAL_ADJUSTMENT);
        assertThat(entry.getDirection()).isEqualTo(LedgerDirection.CREDIT);
        assertThat(entry.getNetAmount()).isEqualByComparingTo("750.50");
        assertThat(entry.getDescription()).contains("Reimbursement for ferry ticket");
    }

    @Test
    @DisplayName("recordManualAdjustment throws BusinessRuleException when amount is zero or negative")
    void recordManualAdjustment_invalidAmount() {
        assertThatThrownBy(() -> ledgerService.recordManualAdjustment(
                10L, LedgerDirection.CREDIT, BigDecimal.ZERO, "Invalid zero adjustment", "ADMIN"
        )).isInstanceOf(BusinessRuleException.class);

        assertThatThrownBy(() -> ledgerService.recordManualAdjustment(
                10L, LedgerDirection.CREDIT, new BigDecimal("-100.00"), "Invalid negative", "ADMIN"
        )).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("calculateFinancialSummary computes available payout balance and eligibility correctly")
    void calculateFinancialSummary_success() {
        when(businessRepository.findById(10L)).thenReturn(Optional.of(testBusiness));

        // Total credits = 50,000; Total debits = 15,000 (includes 10,000 completed payouts + 5,000 reserved)
        when(ledgerRepository.sumCreditNetAmountByBusinessId(10L)).thenReturn(new BigDecimal("50000.00"));
        when(ledgerRepository.sumDebitNetAmountByBusinessId(10L)).thenReturn(new BigDecimal("15000.00"));
        when(ledgerRepository.sumGrossEarningsByBusinessId(10L)).thenReturn(new BigDecimal("55000.00"));
        when(ledgerRepository.sumCommissionDeductedByBusinessId(10L)).thenReturn(new BigDecimal("5000.00"));

        PartnerBankAccount bankAccount = new PartnerBankAccount();
        bankAccount.setAccountNumber("123456781234");
        bankAccount.setBankName("State Bank of India");
        when(bankAccountRepository.findByBusinessIdAndPrimaryTrue(10L)).thenReturn(Optional.of(bankAccount));

        PartnerFinancialSummaryDto summary = ledgerService.calculateFinancialSummary(10L);

        assertThat(summary).isNotNull();
        assertThat(summary.businessId()).isEqualTo(10L);
        assertThat(summary.totalGrossEarnings()).isEqualByComparingTo("55000.00");
        assertThat(summary.totalCommissionDeducted()).isEqualByComparingTo("5000.00");
        // Available balance = credits - debits = 50000 - 15000 = 35000
        assertThat(summary.availablePayoutBalance()).isEqualByComparingTo("35000.00");
        assertThat(summary.eligibleForPayout()).isTrue();
        assertThat(summary.primaryBankAccountMasked()).contains("1234");
    }
}
