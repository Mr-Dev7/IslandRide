package com.islandride.cab.service;

import com.islandride.cab.domain.CabCategory;
import com.islandride.cab.domain.CabVehicle;
import com.islandride.cab.dto.CabDtos;
import com.islandride.cab.repository.CabCategoryRepository;
import com.islandride.cab.repository.CabVehicleRepository;
import com.islandride.core.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class CabCatalogService {

    private final CabCategoryRepository categoryRepository;
    private final CabVehicleRepository vehicleRepository;

    public CabCatalogService(CabCategoryRepository categoryRepository, CabVehicleRepository vehicleRepository) {
        this.categoryRepository = categoryRepository;
        this.vehicleRepository = vehicleRepository;
    }

    @Transactional(readOnly = true)
    public List<CabDtos.CabCategoryDto> getActiveCategories() {
        return categoryRepository.findByIsActiveTrueOrderByDisplayOrderAsc().stream()
                .map(this::toCategoryDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CabDtos.CabVehicleDto> searchCabs(Long islandId, String categoryCode, Integer minSeats) {
        Long categoryId = null;
        if (categoryCode != null && !categoryCode.isBlank()) {
            categoryId = categoryRepository.findByCode(categoryCode)
                    .map(CabCategory::getId)
                    .orElse(null);
        }

        return vehicleRepository.searchAvailableVehicles(islandId, categoryId, minSeats).stream()
                .map(this::toVehicleDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public CabDtos.CabQuoteResponse calculateAuthoritativeQuote(CabDtos.CabQuoteRequest request) {
        CabCategory category = categoryRepository.findByCode(request.categoryCode())
                .orElseThrow(() -> new ResourceNotFoundException("Cab category not found: " + request.categoryCode()));

        Duration tripDuration = Duration.between(request.pickupTime(), request.returnTime());
        long hours = Math.max(1, tripDuration.toHours());
        long days = Math.max(1, (hours + 23) / 24);

        BigDecimal baseHireAmount;
        BigDecimal durationRate;
        int includedKm;
        BigDecimal extraKmRate = BigDecimal.valueOf(20.00);
        BigDecimal driverAllowance = BigDecimal.valueOf(500.00).multiply(BigDecimal.valueOf(days));

        switch (request.durationType().toUpperCase()) {
            case "HOURLY" -> {
                baseHireAmount = BigDecimal.valueOf(600.00);
                durationRate = BigDecimal.valueOf(200.00).multiply(BigDecimal.valueOf(Math.max(0, hours - 1)));
                includedKm = (int) (15 * hours);
            }
            case "HALF_DAY" -> {
                baseHireAmount = BigDecimal.valueOf(1800.00);
                durationRate = BigDecimal.ZERO;
                includedKm = 40;
                hours = 4;
            }
            case "FULL_DAY" -> {
                baseHireAmount = BigDecimal.valueOf(3500.00);
                durationRate = BigDecimal.ZERO;
                includedKm = 100;
                hours = 8;
            }
            case "MULTI_DAY" -> {
                baseHireAmount = BigDecimal.valueOf(3200.00).multiply(BigDecimal.valueOf(days));
                durationRate = BigDecimal.ZERO;
                includedKm = (int) (100 * days);
            }
            case "POINT_TO_POINT" -> {
                baseHireAmount = BigDecimal.valueOf(1200.00);
                durationRate = BigDecimal.ZERO;
                includedKm = 30;
                driverAllowance = BigDecimal.ZERO; // included in point-to-point transfer
            }
            default -> {
                baseHireAmount = BigDecimal.valueOf(1500.00);
                durationRate = BigDecimal.ZERO;
                includedKm = 50;
            }
        }

        // Category multiplier (e.g. Tempo Travellers and Minibuses have higher operational costs)
        BigDecimal multiplier = switch (category.getCode().toUpperCase()) {
            case "HATCHBACK" -> BigDecimal.valueOf(0.85);
            case "SEDAN" -> BigDecimal.valueOf(1.00);
            case "SUV" -> BigDecimal.valueOf(1.30);
            case "PREMIUM_SUV" -> BigDecimal.valueOf(1.65);
            case "TEMPO_TRAVELLER" -> BigDecimal.valueOf(2.20);
            case "MINIBUS" -> BigDecimal.valueOf(3.00);
            case "TOURIST_BUS" -> BigDecimal.valueOf(4.50);
            default -> BigDecimal.valueOf(1.00);
        };

        baseHireAmount = baseHireAmount.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
        durationRate = durationRate.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
        if ("TEMPO_TRAVELLER".equalsIgnoreCase(category.getCode()) || "MINIBUS".equalsIgnoreCase(category.getCode()) || "TOURIST_BUS".equalsIgnoreCase(category.getCode())) {
            extraKmRate = BigDecimal.valueOf(35.00);
            driverAllowance = driverAllowance.multiply(BigDecimal.valueOf(1.5)).setScale(2, RoundingMode.HALF_UP);
        }

        int extraKm = Math.max(0, request.estimatedExtraKm());
        BigDecimal extraKmAmount = extraKmRate.multiply(BigDecimal.valueOf(extraKm)).setScale(2, RoundingMode.HALF_UP);

        BigDecimal subtotal = baseHireAmount.add(durationRate).add(extraKmAmount).add(driverAllowance);
        BigDecimal applicableTaxes = subtotal.multiply(BigDecimal.valueOf(0.05)).setScale(2, RoundingMode.HALF_UP); // 5% GST
        BigDecimal platformCommission = subtotal.multiply(BigDecimal.valueOf(0.10)).setScale(2, RoundingMode.HALF_UP); // 10% IslandRide Commission
        BigDecimal totalAmount = subtotal.add(applicableTaxes).setScale(2, RoundingMode.HALF_UP);

        return new CabDtos.CabQuoteResponse(
                category.getCode(),
                category.getName(),
                baseHireAmount,
                durationRate,
                includedKm,
                extraKm,
                extraKmRate,
                extraKmAmount,
                driverAllowance,
                applicableTaxes,
                platformCommission,
                totalAmount,
                "INR"
        );
    }

    public CabDtos.CabCategoryDto toCategoryDto(CabCategory cat) {
        return new CabDtos.CabCategoryDto(
                cat.getPublicId(),
                cat.getCode(),
                cat.getName(),
                cat.getDescription(),
                cat.getMinSeatingCapacity(),
                cat.getMaxSeatingCapacity(),
                cat.getLuggageCapacity(),
                cat.getDisplayOrder(),
                cat.isActive()
        );
    }

    public CabDtos.CabVehicleDto toVehicleDto(CabVehicle v) {
        return new CabDtos.CabVehicleDto(
                v.getPublicId(),
                v.getBusiness().getPublicId(),
                v.getBusiness().getTradeName(),
                v.getPrimaryIsland().getId(),
                v.getPrimaryIsland().getName(),
                v.getCategory().getCode(),
                v.getCategory().getName(),
                v.getTitle(),
                v.getMake(),
                v.getModel(),
                v.getModelYear(),
                v.getRegistrationNumber(),
                v.getColor(),
                v.getFuelType(),
                v.getAcType(),
                v.getSeatingCapacity(),
                v.getLuggageCapacity(),
                v.getBaseDailyRate(),
                v.getBaseHourlyRate(),
                v.getIncludedKmPerDay(),
                v.getIncludedKmPerHour(),
                v.getExtraKmRate(),
                v.getExtraHourRate(),
                v.getDriverAllowancePerDay(),
                v.getVerificationStatus(),
                v.getStatus(),
                v.getPrimaryImageUrl()
        );
    }
}

