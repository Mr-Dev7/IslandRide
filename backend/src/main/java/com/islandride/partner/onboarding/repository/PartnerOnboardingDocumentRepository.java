package com.islandride.partner.onboarding.repository;

import com.islandride.partner.onboarding.domain.PartnerOnboardingDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PartnerOnboardingDocumentRepository extends JpaRepository<PartnerOnboardingDocument, Long> {

    Optional<PartnerOnboardingDocument> findByPublicId(String publicId);

    List<PartnerOnboardingDocument> findByApplicationIdOrderByCreatedAtAsc(Long applicationId);

    Optional<PartnerOnboardingDocument> findByApplicationIdAndDocumentCode(Long applicationId, String documentCode);
}

