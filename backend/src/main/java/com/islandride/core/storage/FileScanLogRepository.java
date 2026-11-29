package com.islandride.core.storage;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FileScanLogRepository extends JpaRepository<FileScanLog, Long> {

    Optional<FileScanLog> findByPublicId(String publicId);

    Page<FileScanLog> findAllByOrderByScannedAtDesc(Pageable pageable);

    List<FileScanLog> findByEntityTypeAndEntityPublicIdOrderByScannedAtDesc(String entityType, String entityPublicId);

    List<FileScanLog> findByScanStatusOrderByScannedAtDesc(ScanStatus scanStatus);
}

