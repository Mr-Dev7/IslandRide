package com.islandride.availability.dto;

import java.time.Instant;
import java.util.List;

public final class PartnerScheduleDtos {

    private PartnerScheduleDtos() {}

    public record PartnerFleetScheduleDto(
            Instant from,
            Instant to,
            List<VehicleScheduleItemDto> vehicles
    ) {}

    public record VehicleScheduleItemDto(
            String vehiclePublicId,
            String registrationNumber,
            String make,
            String model,
            String status,
            List<ScheduleEntryDto> entries
    ) {}

    public record ScheduleEntryDto(
            String id,
            String entryType, // ONLINE_BOOKING, OFFLINE_RENTAL, MAINTENANCE, MANUAL_BLOCK
            Instant startTime,
            Instant endTime,
            String customerName,
            String customerPhone,
            String reference,
            String status
    ) {}
}

