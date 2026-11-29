package com.islandride.partner.onboarding.repository;

import com.islandride.partner.onboarding.domain.DynamicDocumentRequirement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DynamicDocumentRequirementRepository extends JpaRepository<DynamicDocumentRequirement, Long> {

    Optional<DynamicDocumentRequirement> findByPublicId(String publicId);

    List<DynamicDocumentRequirement> findByFormIdOrderByDisplayOrderAsc(Long formId);

    Optional<DynamicDocumentRequirement> findByFormIdAndDocumentCode(Long formId, String documentCode);
}

