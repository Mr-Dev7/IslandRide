package com.islandride.identityaccess.repository;

import com.islandride.identityaccess.domain.MobileOtpVerification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface MobileOtpRepository extends JpaRepository<MobileOtpVerification, Long> {

    Optional<MobileOtpVerification> findTopByMobileNumberAndCountryCodeAndVerifiedFalseOrderByCreatedAtDesc(
            String mobileNumber, String countryCode);

    List<MobileOtpVerification> findAllByExpiresAtBefore(Instant expiryThreshold);

    void deleteAllByMobileNumber(String mobileNumber);
}

