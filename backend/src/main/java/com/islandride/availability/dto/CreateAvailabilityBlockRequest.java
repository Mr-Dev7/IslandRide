package com.islandride.availability.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateAvailabilityBlockRequest(
        @NotNull(message = "Start time is required")
        Instant startTime,

        @NotNull(message = "End time is required")
        Instant endTime,

        @Pattern(regexp = "^(MANUAL_BLOCK|OFFLINE_RENTAL|MAINTENANCE|DAMAGE_REPAIR|OPERATIONAL_RESTRICTION)$",
                message = "Block type must be MANUAL_BLOCK, OFFLINE_RENTAL, MAINTENANCE, DAMAGE_REPAIR, or OPERATIONAL_RESTRICTION")
        String blockType,

        @NotBlank(message = "Reason is required")
        @Size(max = 50, message = "Reason cannot exceed 50 characters")
        String reason,

        @Size(max = 2000, message = "Notes cannot exceed 2000 characters")
        String notes,

        @Size(max = 255, message = "Restriction details cannot exceed 255 characters")
        String restrictionDetails,

        Boolean removable,

        @Size(max = 120, message = "Customer name cannot exceed 120 characters")
        String customerName,

        @Size(max = 30, message = "Customer phone cannot exceed 30 characters")
        String customerPhone,

        @Size(max = 60, message = "Offline booking reference cannot exceed 60 characters")
        String offlineBookingReference
) {
    public CreateAvailabilityBlockRequest(
            Instant startTime,
            Instant endTime,
            String blockType,
            String reason,
            String notes,
            String restrictionDetails,
            Boolean removable
    ) {
        this(startTime, endTime, blockType, reason, notes, restrictionDetails, removable, null, null, null);
    }
}

