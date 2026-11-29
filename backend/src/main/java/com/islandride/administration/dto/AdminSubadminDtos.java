package com.islandride.administration.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public class AdminSubadminDtos {

    public record SubadminUserDto(
            Long id,
            String email,
            String fullName,
            String phone,
            String role,
            boolean isActive,
            Set<String> permissions,
            Instant createdAt
    ) {}

    public record CreateSubadminRequest(
            @NotBlank @Email String email,
            @NotBlank String password,
            @NotBlank String fullName,
            String phone,
            @NotBlank String role, // OPERATIONS_ADMIN, FINANCE_ADMIN, SUPPORT_AGENT
            @NotEmpty List<String> permissions
    ) {}

    public record UpdateSubadminPermissionsRequest(
            @NotEmpty List<String> permissions
    ) {}
}

