package com.islandride.partner.onboarding.repository;

import com.islandride.partner.domain.ServiceType;
import com.islandride.partner.onboarding.domain.DynamicRegistrationForm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DynamicRegistrationFormRepository extends JpaRepository<DynamicRegistrationForm, Long> {

    Optional<DynamicRegistrationForm> findByPublicId(String publicId);

    Optional<DynamicRegistrationForm> findFirstByServiceTypeAndIsPublishedTrueOrderByVersionDesc(ServiceType serviceType);

    List<DynamicRegistrationForm> findByIsPublishedTrueOrderByServiceTypeAsc();

    Optional<DynamicRegistrationForm> findByServiceTypeAndVersion(ServiceType serviceType, int version);

    List<DynamicRegistrationForm> findByServiceTypeOrderByVersionDesc(ServiceType serviceType);

    List<DynamicRegistrationForm> findAllByOrderByServiceTypeAscVersionDesc();

    @Query("SELECT COALESCE(MAX(f.version), 0) FROM DynamicRegistrationForm f WHERE f.serviceType = :serviceType")
    int findMaxVersionByServiceType(@Param("serviceType") ServiceType serviceType);
}

