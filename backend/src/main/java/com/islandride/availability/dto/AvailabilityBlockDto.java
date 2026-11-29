package com.islandride.availability.dto;

import java.time.Instant;

public record AvailabilityBlockDto(
        String publicId,
        String vehiclePublicId,
        String blockType,
        Instant startTime,
        Instant endTime,
        String reason,
        String status,
        String notes,
        String restrictionDetails,
        boolean removable,
        Instant createdAt,
        Instant cancelledAt,
        String customerName,
        String customerPhone,
        String offlineBookingReference
) {
    public AvailabilityBlockDto(
            String publicId,
            String vehiclePublicId,
            String blockType,
            Instant startTime,
            Instant endTime,
            String reason,
            String status,
            String notes,
            String restrictionDetails,
            boolean removable,
            Instant createdAt,
            Instant cancelledAt
    ) {
        this(publicId, vehiclePublicId, blockType, startTime, endTime, reason, status, notes, restrictionDetails, removable, createdAt, cancelledAt, null, null, null);
    }
}

