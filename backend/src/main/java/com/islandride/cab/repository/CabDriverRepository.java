package com.islandride.cab.repository;

import com.islandride.cab.domain.CabDriver;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CabDriverRepository extends JpaRepository<CabDriver, Long> {

    Optional<CabDriver> findByPublicId(String publicId);

    Optional<CabDriver> findByLicenseNumber(String licenseNumber);

    List<CabDriver> findByBusinessId(Long businessId);

    Page<CabDriver> findByBusinessId(Long businessId, Pageable pageable);

    List<CabDriver> findByBusinessIdAndStatus(Long businessId, String status);
}

