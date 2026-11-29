package com.islandride.cab.repository;

import com.islandride.cab.domain.CabCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CabCategoryRepository extends JpaRepository<CabCategory, Long> {

    Optional<CabCategory> findByPublicId(String publicId);

    Optional<CabCategory> findByCode(String code);

    List<CabCategory> findByIsActiveTrueOrderByDisplayOrderAsc();
}

