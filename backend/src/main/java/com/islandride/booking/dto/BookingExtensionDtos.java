package com.islandride.booking.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public final class BookingExtensionDtos {

    private BookingExtensionDtos() {}

    public record CreateExtensionRequest(
            @NotNull(message = "Requested end time is required")
            Instant requestedEndTime,

            @Size(max = 1000, message = "Notes cannot exceed 1000 characters")
            String notes
    ) {}

    public record ExtensionDecisionRequest(
            @Size(max = 1000, message = "Rejection reason cannot exceed 1000 characters")
            String rejectionReason
    ) {}

    public record ExtensionPreviewDto(
            String bookingPublicId,
            Instant currentEndTime,
            Instant requestedEndTime,
            int additionalHours,
            BigDecimal additionalPrice,
            boolean available,
            String conflictReason
    ) {}

    public record BookingExtensionDto(
            String publicId,
            String bookingPublicId,
            Instant requestedEndTime,
            Instant originalEndTime,
            int additionalHours,
            BigDecimal additionalPrice,
            String status,
            String notes,
            String rejectionReason,
            Long createdByUserId,
            Long decidedByUserId,
            Instant decidedAt,
            Instant createdAt
    ) {}
}

