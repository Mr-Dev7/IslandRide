package com.islandride.administration.dto;

import java.time.Instant;

public final class AdminPartnerDtos {

    private AdminPartnerDtos() {}

    public record AdminPartnerSummaryDto(
            Long id,
            String publicId,
            String legalName,
            String tradeName,
            String gstin,
            String panNumber,
            String verificationStatus,
            String rejectionReason,
            String ownerName,
            String ownerEmail,
            String ownerPhone,
            long vehicleCount,
            long activeBookingsCount,
            Instant createdAt
    ) {}

    public record AdminCreatePartnerRequest(
            @jakarta.validation.constraints.NotBlank(message = "Owner email is required")
            @jakarta.validation.constraints.Email(message = "Valid email is required")
            String ownerEmail,

            @jakarta.validation.constraints.NotBlank(message = "Owner first name is required")
            String ownerFirstName,

            @jakarta.validation.constraints.NotBlank(message = "Owner last name is required")
            String ownerLastName,

            @jakarta.validation.constraints.NotBlank(message = "Owner phone is required")
            String ownerPhone,

            @jakarta.validation.constraints.NotBlank(message = "Legal business name is required")
            String legalName,

            @jakarta.validation.constraints.NotBlank(message = "Trade name is required")
            String tradeName,

            String gstin,
            String panNumber,
            java.math.BigDecimal commissionRate,
            boolean autoVerify
    ) {}
}

