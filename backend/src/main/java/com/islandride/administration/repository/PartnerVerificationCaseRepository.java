package com.islandride.administration.repository;

import com.islandride.administration.domain.PartnerVerificationCase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PartnerVerificationCaseRepository extends JpaRepository<PartnerVerificationCase, Long> {

    Optional<PartnerVerificationCase> findByPublicId(String publicId);

    List<PartnerVerificationCase> findByBusinessId(Long businessId);

    Page<PartnerVerificationCase> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);

    Page<PartnerVerificationCase> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Optional<PartnerVerificationCase> findByTargetEntityTypeAndTargetEntityIdAndVerificationType(
            String targetEntityType, Long targetEntityId, String verificationType
    );
}

