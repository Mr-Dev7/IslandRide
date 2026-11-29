package com.islandride.cab.repository;

import com.islandride.cab.domain.CabDriverDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CabDriverDocumentRepository extends JpaRepository<CabDriverDocument, Long> {

    Optional<CabDriverDocument> findByPublicId(String publicId);

    List<CabDriverDocument> findByDriverId(Long driverId);

    List<CabDriverDocument> findByDriverPublicId(String driverPublicId);
}

