package com.islandride.cab.repository;

import com.islandride.cab.domain.CabVehicle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CabVehicleRepository extends JpaRepository<CabVehicle, Long> {

    Optional<CabVehicle> findByPublicId(String publicId);

    Optional<CabVehicle> findByRegistrationNumber(String registrationNumber);

    List<CabVehicle> findByBusinessId(Long businessId);

    Page<CabVehicle> findByBusinessId(Long businessId, Pageable pageable);

    @Query("SELECT v FROM CabVehicle v " +
           "WHERE v.primaryIsland.id = :islandId " +
           "AND (:categoryId IS NULL OR v.category.id = :categoryId) " +
           "AND (:minSeats IS NULL OR v.seatingCapacity >= :minSeats) " +
           "AND v.status = 'AVAILABLE' " +
           "AND v.verificationStatus = 'APPROVED'")
    List<CabVehicle> searchAvailableVehicles(
            @Param("islandId") Long islandId,
            @Param("categoryId") Long categoryId,
            @Param("minSeats") Integer minSeats
    );
}

