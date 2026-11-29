package com.islandride.cab.repository;

import com.islandride.cab.domain.CabBooking;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface CabBookingRepository extends JpaRepository<CabBooking, Long> {

    Optional<CabBooking> findByPublicId(String publicId);

    Optional<CabBooking> findByBookingReference(String bookingReference);

    Page<CabBooking> findByCustomerUserIdOrderByCreatedAtDesc(Long customerUserId, Pageable pageable);

    Page<CabBooking> findByBusinessIdOrderByCreatedAtDesc(Long businessId, Pageable pageable);

    @Query("SELECT b FROM CabBooking b " +
           "WHERE b.vehicle.id = :vehicleId " +
           "AND b.tripStatus NOT IN ('CANCELLED', 'COMPLETED') " +
           "AND (:excludeBookingId IS NULL OR b.id <> :excludeBookingId) " +
           "AND (b.pickupTime < :returnTime AND b.returnTime > :pickupTime)")
    List<CabBooking> findConflictingVehicleBookings(
            @Param("vehicleId") Long vehicleId,
            @Param("pickupTime") Instant pickupTime,
            @Param("returnTime") Instant returnTime,
            @Param("excludeBookingId") Long excludeBookingId
    );

    @Query("SELECT b FROM CabBooking b " +
           "WHERE b.driver.id = :driverId " +
           "AND b.tripStatus NOT IN ('CANCELLED', 'COMPLETED') " +
           "AND (:excludeBookingId IS NULL OR b.id <> :excludeBookingId) " +
           "AND (b.pickupTime < :returnTime AND b.returnTime > :pickupTime)")
    List<CabBooking> findConflictingDriverBookings(
            @Param("driverId") Long driverId,
            @Param("pickupTime") Instant pickupTime,
            @Param("returnTime") Instant returnTime,
            @Param("excludeBookingId") Long excludeBookingId
    );
}

