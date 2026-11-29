package com.islandride.commission.repository;

import com.islandride.commission.domain.LedgerDirection;
import com.islandride.commission.domain.LedgerEntryType;
import com.islandride.commission.domain.PartnerLedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface PartnerLedgerEntryRepository extends JpaRepository<PartnerLedgerEntry, Long>, JpaSpecificationExecutor<PartnerLedgerEntry> {

    Optional<PartnerLedgerEntry> findByPublicId(String publicId);

    Optional<PartnerLedgerEntry> findByIdempotencyKey(String idempotencyKey);

    List<PartnerLedgerEntry> findByBusinessId(Long businessId);

    Page<PartnerLedgerEntry> findByBusinessIdOrderByCreatedAtDesc(Long businessId, Pageable pageable);

    List<PartnerLedgerEntry> findByBookingId(Long bookingId);

    List<PartnerLedgerEntry> findByPayoutRequestId(Long payoutRequestId);

    @Query("SELECT COALESCE(SUM(l.netAmount), 0) FROM PartnerLedgerEntry l WHERE l.business.id = :businessId AND l.direction = 'CREDIT'")
    BigDecimal sumCreditNetAmountByBusinessId(@Param("businessId") Long businessId);

    @Query("SELECT COALESCE(SUM(l.netAmount), 0) FROM PartnerLedgerEntry l WHERE l.business.id = :businessId AND l.direction = 'DEBIT'")
    BigDecimal sumDebitNetAmountByBusinessId(@Param("businessId") Long businessId);

    @Query("SELECT COALESCE(SUM(l.grossAmount), 0) FROM PartnerLedgerEntry l WHERE l.business.id = :businessId AND l.entryType IN ('BOOKING_EARNING', 'EXTENSION_EARNING')")
    BigDecimal sumGrossEarningsByBusinessId(@Param("businessId") Long businessId);

    @Query("SELECT COALESCE(SUM(l.commissionAmount), 0) FROM PartnerLedgerEntry l WHERE l.business.id = :businessId AND l.entryType IN ('BOOKING_EARNING', 'EXTENSION_EARNING')")
    BigDecimal sumCommissionDeductedByBusinessId(@Param("businessId") Long businessId);
}

