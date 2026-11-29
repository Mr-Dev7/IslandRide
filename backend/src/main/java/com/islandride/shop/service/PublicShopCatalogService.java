package com.islandride.shop.service;

import com.islandride.core.dto.PageResponse;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.geography.domain.Location;
import com.islandride.geography.dto.LocationDto;
import com.islandride.inventory.domain.Vehicle;
import com.islandride.inventory.domain.VehicleCategory;
import com.islandride.inventory.domain.VehicleStatus;
import com.islandride.inventory.dto.PartnerBusinessLocationDto;
import com.islandride.inventory.dto.PublicVehicleSummaryDto;
import com.islandride.inventory.repository.VehicleRepository;
import com.islandride.inventory.service.PublicCatalogService;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.BusinessLocation;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.repository.BusinessLocationRepository;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.shop.dto.PublicShopDtos.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PublicShopCatalogService {

    private final BusinessRepository businessRepository;
    private final VehicleRepository vehicleRepository;
    private final BusinessLocationRepository businessLocationRepository;
    private final PublicCatalogService publicCatalogService;

    public PublicShopCatalogService(BusinessRepository businessRepository,
                                    VehicleRepository vehicleRepository,
                                    BusinessLocationRepository businessLocationRepository,
                                    PublicCatalogService publicCatalogService) {
        this.businessRepository = businessRepository;
        this.vehicleRepository = vehicleRepository;
        this.businessLocationRepository = businessLocationRepository;
        this.publicCatalogService = publicCatalogService;
    }

    @Transactional(readOnly = true)
    public PageResponse<PublicShopSummaryDto> listShops(Long islandId, String search, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50));
        Page<Business> businessPage = businessRepository.findActiveApprovedShops(
                islandId,
                search != null && !search.isBlank() ? search.trim() : null,
                pageable
        );

        List<PublicShopSummaryDto> dtoList = businessPage.getContent().stream()
                .map(this::toShopSummaryDto)
                .toList();

        return new PageResponse<>(
                dtoList,
                businessPage.getNumber(),
                businessPage.getSize(),
                businessPage.getTotalElements(),
                businessPage.getTotalPages(),
                businessPage.isFirst(),
                businessPage.isLast()
        );
    }

    @Transactional(readOnly = true)
    public PublicShopDetailDto getShopDetail(String publicId) {
        Business business = businessRepository.findByPublicId(publicId)
                .filter(b -> b.getDeletedAt() == null && b.getVerificationStatus() == VerificationStatus.APPROVED && b.isActive())
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found or currently inactive: " + publicId));

        List<Vehicle> activeVehicles = vehicleRepository.findByBusinessIdAndStatusAndDeletedAtIsNull(business.getId(), VehicleStatus.ACTIVE);
        long vehicleCount = activeVehicles.size();

        BigDecimal minDailyRate = activeVehicles.stream()
                .map(Vehicle::getDailyRate)
                .filter(Objects::nonNull)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);

        List<PublicShopCategoryDto> availableCategories = buildCategorySummaries(activeVehicles);

        List<PartnerBusinessLocationDto> operatingHubs = businessLocationRepository.findByBusinessId(business.getId()).stream()
                .map(this::toBusinessLocationDto)
                .toList();

        List<String> services = business.getServices().stream()
                .map(s -> s.getServiceType().name())
                .toList();

        return new PublicShopDetailDto(
                business.getId(),
                business.getPublicId(),
                business.getLegalName(),
                business.getTradeName(),
                business.getPrimaryIsland() != null ? business.getPrimaryIsland().getId() : null,
                business.getPrimaryIsland() != null ? business.getPrimaryIsland().getName() : null,
                business.getAddress(),
                business.getContactPhone(),
                business.getContactEmail(),
                business.getDescription(),
                business.getLogoUrl(),
                business.getBannerImageUrl(),
                vehicleCount,
                minDailyRate,
                availableCategories,
                operatingHubs,
                services
        );
    }

    @Transactional(readOnly = true)
    public List<PublicShopCategoryDto> getShopCategories(String publicId) {
        Business business = businessRepository.findByPublicId(publicId)
                .filter(b -> b.getDeletedAt() == null && b.getVerificationStatus() == VerificationStatus.APPROVED && b.isActive())
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found: " + publicId));

        List<Vehicle> activeVehicles = vehicleRepository.findByBusinessIdAndStatusAndDeletedAtIsNull(business.getId(), VehicleStatus.ACTIVE);
        return buildCategorySummaries(activeVehicles);
    }

    @Transactional(readOnly = true)
    public PageResponse<PublicVehicleSummaryDto> getShopVehicles(
            String shopPublicId,
            Long categoryId,
            Instant startTime,
            Instant endTime,
            int page,
            int size
    ) {
        businessRepository.findByPublicId(shopPublicId)
                .filter(b -> b.getDeletedAt() == null && b.getVerificationStatus() == VerificationStatus.APPROVED && b.isActive())
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found: " + shopPublicId));

        return publicCatalogService.searchVehicles(
                null, null, null, categoryId, null, null, null, null, null, null, null,
                null, null, null, startTime, endTime, "price_asc", shopPublicId, page, size
        );
    }

    private PublicShopSummaryDto toShopSummaryDto(Business business) {
        List<Vehicle> activeVehicles = vehicleRepository.findByBusinessIdAndStatusAndDeletedAtIsNull(business.getId(), VehicleStatus.ACTIVE);
        long vehicleCount = activeVehicles.size();

        BigDecimal minDailyRate = activeVehicles.stream()
                .map(Vehicle::getDailyRate)
                .filter(Objects::nonNull)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);

        List<String> categories = activeVehicles.stream()
                .map(v -> v.getCategory().getName())
                .distinct()
                .sorted()
                .toList();

        List<String> services = business.getServices().stream()
                .map(s -> s.getServiceType().name())
                .toList();

        return new PublicShopSummaryDto(
                business.getId(),
                business.getPublicId(),
                business.getLegalName(),
                business.getTradeName(),
                business.getPrimaryIsland() != null ? business.getPrimaryIsland().getId() : null,
                business.getPrimaryIsland() != null ? business.getPrimaryIsland().getName() : null,
                business.getAddress(),
                business.getContactPhone(),
                business.getContactEmail(),
                business.getDescription(),
                business.getLogoUrl(),
                business.getBannerImageUrl(),
                vehicleCount,
                minDailyRate,
                categories,
                services
        );
    }

    private List<PublicShopCategoryDto> buildCategorySummaries(List<Vehicle> vehicles) {
        Map<VehicleCategory, List<Vehicle>> byCategory = vehicles.stream()
                .collect(Collectors.groupingBy(Vehicle::getCategory));

        return byCategory.entrySet().stream()
                .map(entry -> {
                    VehicleCategory cat = entry.getKey();
                    List<Vehicle> catVehicles = entry.getValue();
                    long count = catVehicles.size();
                    BigDecimal minRate = catVehicles.stream()
                            .map(Vehicle::getDailyRate)
                            .filter(Objects::nonNull)
                            .min(BigDecimal::compareTo)
                            .orElse(BigDecimal.ZERO);
                    return new PublicShopCategoryDto(
                            cat.getId(),
                            cat.getCode(),
                            cat.getName(),
                            cat.getVehicleType().name(),
                            count,
                            minRate
                    );
                })
                .sorted(Comparator.comparing(PublicShopCategoryDto::name))
                .toList();
    }

    private PartnerBusinessLocationDto toBusinessLocationDto(BusinessLocation bl) {
        Location loc = bl.getLocation();
        LocationDto locDto = new LocationDto(
                loc.getId(),
                loc.getPublicId(),
                loc.getIsland() != null ? loc.getIsland().getId() : null,
                loc.getIsland() != null ? loc.getIsland().getName() : null,
                loc.getIsland() != null ? loc.getIsland().getCode() : null,
                loc.getName(),
                loc.getCode(),
                loc.getAddress(),
                loc.getLatitude(),
                loc.getLongitude(),
                loc.getContactPhone(),
                loc.isActive()
        );
        return new PartnerBusinessLocationDto(
                locDto,
                bl.isPrimary(),
                bl.isPickupAvailable(),
                bl.isReturnAvailable()
        );
    }
}

