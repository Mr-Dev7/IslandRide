package com.islandride.partner.repository;

import com.islandride.partner.domain.BusinessService;
import com.islandride.partner.domain.ServiceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BusinessServiceRepository extends JpaRepository<BusinessService, Long> {

    List<BusinessService> findByBusinessId(Long businessId);

    Optional<BusinessService> findByBusinessIdAndServiceType(Long businessId, ServiceType serviceType);

    boolean existsByBusinessIdAndServiceTypeAndStatus(Long businessId, ServiceType serviceType, String status);
}

