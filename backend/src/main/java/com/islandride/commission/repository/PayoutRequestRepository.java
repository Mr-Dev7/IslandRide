package com.islandride.commission.repository;

import com.islandride.commission.domain.PayoutRequest;
import com.islandride.commission.domain.PayoutStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PayoutRequestRepository extends JpaRepository<PayoutRequest, Long>, JpaSpecificationExecutor<PayoutRequest> {

    Optional<PayoutRequest> findByPublicId(String publicId);

    Optional<PayoutRequest> findByPublicIdAndBusinessId(String publicId, Long businessId);

    Optional<PayoutRequest> findByIdempotencyKey(String idempotencyKey);

    Page<PayoutRequest> findByBusinessIdOrderByRequestedAtDesc(Long businessId, Pageable pageable);

    List<PayoutRequest> findByBusinessIdAndStatus(Long businessId, PayoutStatus status);

    List<PayoutRequest> findByBusinessIdAndStatusIn(Long businessId, Collection<PayoutStatus> statuses);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM PayoutRequest p WHERE p.business.id = :businessId AND p.status IN ('PENDING', 'APPROVED', 'PROCESSING')")
    BigDecimal sumReservedAmountByBusinessId(@Param("businessId") Long businessId);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM PayoutRequest p WHERE p.business.id = :businessId AND p.status = 'COMPLETED'")
    BigDecimal sumCompletedPayoutAmountByBusinessId(@Param("businessId") Long businessId);

    long countByBusinessIdAndStatusIn(Long businessId, Collection<PayoutStatus> statuses);
}

