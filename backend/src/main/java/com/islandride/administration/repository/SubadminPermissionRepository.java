package com.islandride.administration.repository;

import com.islandride.administration.domain.SubadminPermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SubadminPermissionRepository extends JpaRepository<SubadminPermission, Long> {

    List<SubadminPermission> findByUserId(Long userId);

    void deleteByUserId(Long userId);

    boolean existsByUserIdAndPermissionName(Long userId, String permissionName);
}

