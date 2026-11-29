package com.islandride.booking.repository;

import com.islandride.booking.domain.BookingExtensionRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingExtensionRequestRepository extends JpaRepository<BookingExtensionRequest, Long> {

    Optional<BookingExtensionRequest> findByPublicId(String publicId);

    List<BookingExtensionRequest> findByBookingIdOrderByCreatedAtDesc(Long bookingId);

    List<BookingExtensionRequest> findByBookingIdAndStatus(Long bookingId, String status);

    @Query("SELECT e FROM BookingExtensionRequest e " +
           "WHERE e.booking.vehicle.business.id IN :businessIds " +
           "AND (:status IS NULL OR e.status = :status) " +
           "ORDER BY e.createdAt DESC")
    List<BookingExtensionRequest> findByBusinessIdsAndStatus(
            @Param("businessIds") Collection<Long> businessIds,
            @Param("status") String status
    );

    @Query("SELECT COUNT(e) FROM BookingExtensionRequest e " +
           "WHERE e.booking.vehicle.business.id = :businessId " +
           "AND e.status = 'PENDING'")
    long countPendingByBusinessId(@Param("businessId") Long businessId);
}

