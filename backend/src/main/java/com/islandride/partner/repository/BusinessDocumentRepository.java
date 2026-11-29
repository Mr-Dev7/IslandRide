package com.islandride.partner.repository;

import com.islandride.partner.domain.BusinessDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BusinessDocumentRepository extends JpaRepository<BusinessDocument, Long> {

    Optional<BusinessDocument> findByPublicId(String publicId);

    List<BusinessDocument> findByBusinessIdOrderByCreatedAtDesc(Long businessId);

    List<BusinessDocument> findByBusinessIdAndVerificationStatus(Long businessId, String verificationStatus);

    boolean existsByBusinessIdAndDocumentType(Long businessId, String documentType);
}

