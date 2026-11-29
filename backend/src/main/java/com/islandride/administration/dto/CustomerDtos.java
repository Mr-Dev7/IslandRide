package com.islandride.administration.dto;

import com.islandride.identityaccess.domain.UserStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class CustomerDtos {

    private CustomerDtos() {}

    public record CustomerSummaryDto(
            Long id,
            String publicId,
            String email,
            String firstName,
            String lastName,
            String phone,
            UserStatus status,
            Instant createdAt,
            long totalBookings,
            BigDecimal totalSpent
    ) {}

    public record CustomerDetailDto(
            Long id,
            String publicId,
            String email,
            String firstName,
            String lastName,
            String phone,
            UserStatus status,
            Instant createdAt,
            long totalBookings,
            BigDecimal totalSpent,
            String drivingLicenseNumber,
            LocalDate drivingLicenseExpiry,
            String drivingLicenseVerifiedStatus,
            String emergencyContactName,
            String emergencyContactPhone
    ) {}

    public record UpdateCustomerStatusRequest(
            @NotNull(message = "Status is required")
            UserStatus status,
            @NotBlank(message = "Reason is required for account status modifications")
            String reason
    ) {}
}

