package com.islandride.administration.service;

import com.islandride.administration.domain.SubadminPermission;
import com.islandride.administration.dto.AdminSubadminDtos;
import com.islandride.administration.repository.SubadminPermissionRepository;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.core.security.UserPrincipal;
import com.islandride.identityaccess.domain.Role;
import com.islandride.identityaccess.domain.RoleType;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.repository.RoleRepository;
import com.islandride.identityaccess.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class AdminSubadminService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final SubadminPermissionRepository permissionRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminSubadminService(UserRepository userRepository,
                                RoleRepository roleRepository,
                                SubadminPermissionRepository permissionRepository,
                                PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<AdminSubadminDtos.SubadminUserDto> listSubadmins() {
        return userRepository.findAll().stream()
                .filter(u -> u.getRoles().stream().anyMatch(r ->
                        r.getName().equals(RoleType.ROLE_OPERATIONS_ADMIN.name()) ||
                        r.getName().equals(RoleType.ROLE_FINANCE_ADMIN.name()) ||
                        r.getName().equals(RoleType.ROLE_SUPPORT_AGENT.name())
                ))
                .map(this::toSubadminDto)
                .toList();
    }

    @Transactional
    public AdminSubadminDtos.SubadminUserDto createSubadmin(AdminSubadminDtos.CreateSubadminRequest request, UserPrincipal actor) {
        verifySuperAdmin(actor);

        if (userRepository.existsByEmail(request.email())) {
            throw new IllegalArgumentException("User with email " + request.email() + " already exists.");
        }

        String normalizedRole = request.role().startsWith("ROLE_") ? request.role() : "ROLE_" + request.role();
        if (RoleType.ROLE_SUPER_ADMIN.name().equalsIgnoreCase(normalizedRole)) {
            throw new AccessDeniedException("Cannot assign SUPER_ADMIN role through subadmin provisioning.");
        }

        Role role = roleRepository.findByName(normalizedRole)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + normalizedRole));

        String[] parts = request.fullName().trim().split("\\s+", 2);
        String firstName = parts[0];
        String lastName = parts.length > 1 ? parts[1] : "";

        User user = new User();
        user.setEmail(request.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setPhone(request.phone() != null ? request.phone().trim() : null);
        user.setStatus(UserStatus.ACTIVE);
        user.getRoles().add(role);

        User savedUser = userRepository.save(user);

        User actorUser = userRepository.findById(actor.getId()).orElse(null);

        if (request.permissions() != null) {
            for (String perm : request.permissions()) {
                if (!perm.isBlank()) {
                    permissionRepository.save(new SubadminPermission(savedUser, perm.trim(), actorUser));
                }
            }
        }

        return toSubadminDto(savedUser);
    }

    @Transactional
    public AdminSubadminDtos.SubadminUserDto updatePermissions(Long subadminId, AdminSubadminDtos.UpdateSubadminPermissionsRequest request, UserPrincipal actor) {
        verifySuperAdmin(actor);

        User subadmin = userRepository.findById(subadminId)
                .orElseThrow(() -> new ResourceNotFoundException("Subadmin user not found: " + subadminId));

        if (subadmin.getRoles().stream().anyMatch(r -> r.getName().equals(RoleType.ROLE_SUPER_ADMIN.name()))) {
            throw new AccessDeniedException("Super Admin permissions cannot be modified via subadmin checklist.");
        }

        permissionRepository.deleteByUserId(subadmin.getId());

        User actorUser = userRepository.findById(actor.getId()).orElse(null);

        if (request.permissions() != null) {
            for (String perm : request.permissions()) {
                if (!perm.isBlank()) {
                    permissionRepository.save(new SubadminPermission(subadmin, perm.trim(), actorUser));
                }
            }
        }

        return toSubadminDto(subadmin);
    }

    @Transactional
    public AdminSubadminDtos.SubadminUserDto toggleSubadminStatus(Long subadminId, UserPrincipal actor) {
        verifySuperAdmin(actor);

        User subadmin = userRepository.findById(subadminId)
                .orElseThrow(() -> new ResourceNotFoundException("Subadmin user not found: " + subadminId));

        if (subadmin.getRoles().stream().anyMatch(r -> r.getName().equals(RoleType.ROLE_SUPER_ADMIN.name()))) {
            throw new AccessDeniedException("Cannot toggle status of Super Admin.");
        }

        if (subadmin.getStatus() == UserStatus.ACTIVE) {
            subadmin.setStatus(UserStatus.SUSPENDED);
        } else {
            subadmin.setStatus(UserStatus.ACTIVE);
        }

        User updated = userRepository.save(subadmin);
        return toSubadminDto(updated);
    }

    private void verifySuperAdmin(UserPrincipal actor) {
        if (actor == null || !actor.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(RoleType.ROLE_SUPER_ADMIN.name()))) {
            throw new AccessDeniedException("Only Super Admin can manage subadmin administrators.");
        }
    }

    public AdminSubadminDtos.SubadminUserDto toSubadminDto(User u) {
        Set<String> perms = permissionRepository.findByUserId(u.getId()).stream()
                .map(SubadminPermission::getPermissionName)
                .collect(Collectors.toSet());

        String role = u.getRoles().stream()
                .map(Role::getName)
                .findFirst()
                .orElse("ROLE_OPERATIONS_ADMIN");

        return new AdminSubadminDtos.SubadminUserDto(
                u.getId(),
                u.getEmail(),
                u.getFullName(),
                u.getPhone(),
                role,
                u.getStatus() == UserStatus.ACTIVE,
                perms,
                u.getCreatedAt()
        );
    }
}

