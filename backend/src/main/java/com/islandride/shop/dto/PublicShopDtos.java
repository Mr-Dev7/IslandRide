package com.islandride.shop.dto;

import com.islandride.inventory.dto.PartnerBusinessLocationDto;
import com.islandride.inventory.dto.PublicVehicleSummaryDto;

import java.math.BigDecimal;
import java.util.List;

public final class PublicShopDtos {

    private PublicShopDtos() {}

    public record PublicShopSummaryDto(
            Long id,
            String publicId,
            String legalName,
            String tradeName,
            Long islandId,
            String islandName,
            String address,
            String contactPhone,
            String contactEmail,
            String description,
            String logoUrl,
            String bannerImageUrl,
            long vehicleCount,
            BigDecimal minDailyRate,
            List<String> vehicleCategories,
            List<String> services
    ) {}

    public record PublicShopCategoryDto(
            Long id,
            String code,
            String name,
            String vehicleType,
            long vehicleCount,
            BigDecimal minDailyRate
    ) {}

    public record PublicShopDetailDto(
            Long id,
            String publicId,
            String legalName,
            String tradeName,
            Long islandId,
            String islandName,
            String address,
            String contactPhone,
            String contactEmail,
            String description,
            String logoUrl,
            String bannerImageUrl,
            long vehicleCount,
            BigDecimal minDailyRate,
            List<PublicShopCategoryDto> availableCategories,
            List<PartnerBusinessLocationDto> operatingHubs,
            List<String> services
    ) {}

    public record MarketplaceIslandDto(
            Long id,
            String code,
            String name,
            long shopCount,
            long vehicleCount,
            String imageUrl
    ) {}

    public record MarketplaceServiceCountsDto(
            long rentalShops,
            long cabs,
            long buses,
            long guides,
            long events
    ) {}

    public record MarketplaceHomeDto(
            List<MarketplaceIslandDto> islands,
            MarketplaceServiceCountsDto serviceCounts,
            List<PublicShopSummaryDto> featuredShops,
            List<PublicVehicleSummaryDto> featuredVehicles
    ) {}
}

