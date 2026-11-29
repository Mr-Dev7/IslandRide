package com.islandride.partner.onboarding.repository;

import com.islandride.partner.domain.ServiceType;
import com.islandride.partner.onboarding.domain.OnboardingApplicationStatus;
import com.islandride.partner.onboarding.domain.PartnerOnboardingApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;

@Repository
public interface PartnerOnboardingApplicationRepository extends JpaRepository<PartnerOnboardingApplication, Long> {

    Optional<PartnerOnboardingApplication> findByPublicId(String publicId);

    Optional<PartnerOnboardingApplication> findByApplicationReference(String applicationReference);

    Page<PartnerOnboardingApplication> findByApplicantUserIdOrderByCreatedAtDesc(Long applicantUserId, Pageable pageable);

    Page<PartnerOnboardingApplication> findByBusinessIdOrderByCreatedAtDesc(Long businessId, Pageable pageable);

    Page<PartnerOnboardingApplication> findByStatusOrderByCreatedAtDesc(OnboardingApplicationStatus status, Pageable pageable);

    Page<PartnerOnboardingApplication> findByServiceTypeOrderByCreatedAtDesc(ServiceType serviceType, Pageable pageable);

    Page<PartnerOnboardingApplication> findByStatusAndServiceTypeOrderByCreatedAtDesc(OnboardingApplicationStatus status, ServiceType serviceType, Pageable pageable);

    Page<PartnerOnboardingApplication> findAllByOrderByCreatedAtDesc(Pageable pageable);

    boolean existsByApplicantUserIdAndServiceTypeAndStatusIn(Long applicantUserId, ServiceType serviceType, Collection<OnboardingApplicationStatus> statuses);

    boolean existsByBusinessIdAndServiceTypeAndStatusIn(Long businessId, ServiceType serviceType, Collection<OnboardingApplicationStatus> statuses);
}

