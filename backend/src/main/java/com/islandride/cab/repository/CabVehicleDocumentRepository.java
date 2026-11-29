package com.islandride.cab.repository;

import com.islandride.cab.domain.CabVehicleDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CabVehicleDocumentRepository extends JpaRepository<CabVehicleDocument, Long> {

    Optional<CabVehicleDocument> findByPublicId(String publicId);

    List<CabVehicleDocument> findByCabVehicleId(Long cabVehicleId);

    List<CabVehicleDocument> findByCabVehiclePublicId(String cabVehiclePublicId);
}

