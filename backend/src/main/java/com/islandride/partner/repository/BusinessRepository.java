package com.islandride.partner.repository;

import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.VerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BusinessRepository extends JpaRepository<Business, Long> {

    Optional<Business> findByPublicId(String publicId);

    Optional<Business> findByOwnerUserId(Long ownerUserId);

    List<Business> findAllByOwnerUserId(Long ownerUserId);

    List<Business> findByVerificationStatus(VerificationStatus status);

    long countByVerificationStatus(VerificationStatus status);

    Page<Business> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("SELECT b FROM Business b WHERE " +
           "(:status IS NULL OR b.verificationStatus = :status) AND " +
           "(:search IS NULL OR LOWER(b.tradeName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(b.legalName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(b.ownerUser.email) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY b.createdAt DESC")
    Page<Business> findBusinessesFiltered(@Param("status") VerificationStatus status,
                                          @Param("search") String search,
                                          Pageable pageable);

    @Query("SELECT DISTINCT b FROM Business b " +
           "LEFT JOIN BusinessLocation bl ON bl.business.id = b.id " +
           "LEFT JOIN bl.location l " +
           "WHERE b.verificationStatus = com.islandride.partner.domain.VerificationStatus.APPROVED " +
           "AND b.active = true " +
           "AND (:islandId IS NULL OR b.primaryIsland.id = :islandId OR l.island.id = :islandId) " +
           "AND (:search IS NULL OR LOWER(b.tradeName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "     LOWER(b.description) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY b.tradeName ASC")
    Page<Business> findActiveApprovedShops(@Param("islandId") Long islandId,
                                           @Param("search") String search,
                                           Pageable pageable);

    @Query("SELECT COUNT(DISTINCT b) FROM Business b " +
           "WHERE b.verificationStatus = com.islandride.partner.domain.VerificationStatus.APPROVED " +
           "AND b.active = true " +
           "AND b.primaryIsland.id = :islandId")
    long countActiveApprovedByIslandId(@Param("islandId") Long islandId);

    @Query("SELECT COUNT(b) FROM Business b " +
           "WHERE b.verificationStatus = com.islandride.partner.domain.VerificationStatus.APPROVED " +
           "AND b.active = true")
    long countActiveApproved();
}

