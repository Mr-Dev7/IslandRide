package com.islandride.partner.repository;

import com.islandride.partner.domain.PartnerBankAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PartnerBankAccountRepository extends JpaRepository<PartnerBankAccount, Long> {

    List<PartnerBankAccount> findByBusinessId(Long businessId);

    Optional<PartnerBankAccount> findByPublicId(String publicId);

    Optional<PartnerBankAccount> findByBusinessIdAndPrimaryTrue(Long businessId);

    Optional<PartnerBankAccount> findByIdAndBusinessId(Long id, Long businessId);

    Optional<PartnerBankAccount> findByPublicIdAndBusinessId(String publicId, Long businessId);
}

