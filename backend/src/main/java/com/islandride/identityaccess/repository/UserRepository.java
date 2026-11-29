package com.islandride.identityaccess.repository;

import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByPublicId(String publicId);

    Optional<User> findByPhone(String phone);

    @Query("SELECT u FROM User u WHERE REPLACE(REPLACE(REPLACE(REPLACE(u.phone, ' ', ''), '-', ''), '+', ''), '(', '') LIKE CONCAT('%', :digits) OR u.phone = :phone")
    java.util.List<User> findByPhoneDigits(@Param("digits") String digits, @Param("phone") String phone);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    Page<User> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("SELECT DISTINCT u FROM User u JOIN u.roles r WHERE " +
           "(:roleName IS NULL OR r.name = :roleName) AND " +
           "(:status IS NULL OR u.status = :status) AND " +
           "(:search IS NULL OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(u.firstName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(u.lastName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "u.phone LIKE CONCAT('%', :search, '%')) " +
           "ORDER BY u.createdAt DESC")
    Page<User> findUsersFiltered(@Param("roleName") String roleName,
                                 @Param("status") UserStatus status,
                                 @Param("search") String search,
                                 Pageable pageable);

    long countByRolesName(String roleName);

    long countByRolesNameAndStatus(String roleName, UserStatus status);

    long countByStatus(UserStatus status);
}

