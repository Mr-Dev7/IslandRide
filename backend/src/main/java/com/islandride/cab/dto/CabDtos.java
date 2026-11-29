package com.islandride.cab.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class CabDtos {

    public record CabCategoryDto(
            String publicId,
            String code,
            String name,
            String description,
            int minSeatingCapacity,
            int maxSeatingCapacity,
            int luggageCapacity,
            int displayOrder,
            boolean isActive
    ) {}

    public record CabVehicleDto(
            String publicId,
            String businessPublicId,
            String businessTradeName,
            Long islandId,
            String islandName,
            String categoryCode,
            String categoryName,
            String title,
            String make,
            String model,
            int modelYear,
            String registrationNumber,
            String color,
            String fuelType,
            String acType,
            int seatingCapacity,
            int luggageCapacity,
            BigDecimal baseDailyRate,
            BigDecimal baseHourlyRate,
            int includedKmPerDay,
            int includedKmPerHour,
            BigDecimal extraKmRate,
            BigDecimal extraHourRate,
            BigDecimal driverAllowancePerDay,
            String verificationStatus,
            String status,
            String primaryImageUrl
    ) {}

    public record CreateCabVehicleRequest(
            @NotNull Long islandId,
            @NotBlank String categoryCode,
            @NotBlank String title,
            @NotBlank String make,
            @NotBlank String model,
            @NotNull Integer modelYear,
            @NotBlank String registrationNumber,
            String color,
            String fuelType,
            String acType,
            @NotNull @Min(1) Integer seatingCapacity,
            @NotNull @Min(0) Integer luggageCapacity,
            @NotNull BigDecimal baseDailyRate,
            @NotNull BigDecimal baseHourlyRate,
            Integer includedKmPerDay,
            Integer includedKmPerHour,
            BigDecimal extraKmRate,
            BigDecimal extraHourRate,
            BigDecimal driverAllowancePerDay,
            String primaryImageUrl
    ) {}

    public record CabDriverDto(
            String publicId,
            String businessPublicId,
            String firstName,
            String lastName,
            String fullName,
            String phone,
            String licenseNumber,
            LocalDate licenseExpiryDate,
            String badgeNumber,
            String languagesSpoken,
            String verificationStatus,
            String status
    ) {}

    public record CreateCabDriverRequest(
            @NotBlank String firstName,
            @NotBlank String lastName,
            @NotBlank String phone,
            @NotBlank String licenseNumber,
            @NotNull LocalDate licenseExpiryDate,
            String badgeNumber,
            String languagesSpoken
    ) {}

    public record CabQuoteRequest(
            @NotNull Long islandId,
            @NotBlank String categoryCode,
            @NotBlank String tripPurpose,
            @NotBlank String durationType,
            @NotNull Instant pickupTime,
            @NotNull Instant returnTime,
            @Min(1) int passengerCount,
            int estimatedExtraKm
    ) {}

    public record CabQuoteResponse(
            String categoryCode,
            String categoryName,
            BigDecimal baseHireAmount,
            BigDecimal durationRate,
            int includedKm,
            int estimatedExtraKm,
            BigDecimal extraKmRate,
            BigDecimal extraKmAmount,
            BigDecimal driverAllowance,
            BigDecimal applicableTaxes,
            BigDecimal platformCommission,
            BigDecimal totalAmount,
            String currency
    ) {}

    public record CreateCabBookingRequest(
            String businessPublicId,
            String cabVehiclePublicId,
            @NotBlank String categoryCode,
            @NotNull Long islandId,
            @NotBlank String tripPurpose,
            @NotBlank String durationType,
            @NotNull Instant pickupTime,
            @NotNull Instant returnTime,
            @NotBlank String pickupLocationName,
            String pickupAddress,
            @NotBlank String destinationName,
            String dropAddress,
            String itineraryNotes,
            @NotNull @Min(1) Integer passengerCount,
            @NotNull @Min(0) Integer luggageCount,
            @NotBlank String customerName,
            @NotBlank String customerPhone,
            @NotBlank String customerEmail
    ) {}

    public record CabBookingDto(
            String publicId,
            String bookingReference,
            String categoryCode,
            String categoryName,
            Long islandId,
            String islandName,
            String businessTradeName,
            String vehicleTitle,
            String vehicleRegistrationNumber,
            String driverName,
            String driverPhone,
            String tripPurpose,
            String durationType,
            Instant pickupTime,
            Instant returnTime,
            int durationHours,
            int durationDays,
            String pickupLocationName,
            String destinationName,
            String itineraryNotes,
            int passengerCount,
            int luggageCount,
            String customerName,
            String customerPhone,
            String customerEmail,
            BigDecimal baseHireAmount,
            BigDecimal durationRate,
            BigDecimal driverAllowanceAmount,
            BigDecimal applicableTaxes,
            BigDecimal totalAmount,
            String paymentStatus,
            String tripStatus,
            Instant createdAt
    ) {}

    public record AssignCabTripRequest(
            @NotBlank String cabVehiclePublicId,
            @NotBlank String cabDriverPublicId
    ) {}
}

