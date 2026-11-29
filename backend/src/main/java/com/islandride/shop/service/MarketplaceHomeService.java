package com.islandride.shop.service;

import com.islandride.core.dto.PageResponse;
import com.islandride.geography.domain.Island;
import com.islandride.geography.repository.IslandRepository;
import com.islandride.inventory.domain.VehicleStatus;
import com.islandride.inventory.dto.PublicVehicleSummaryDto;
import com.islandride.inventory.repository.VehicleRepository;
import com.islandride.inventory.service.PublicCatalogService;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.shop.dto.PublicShopDtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MarketplaceHomeService {

    private final IslandRepository islandRepository;
    private final BusinessRepository businessRepository;
    private final VehicleRepository vehicleRepository;
    private final PublicShopCatalogService publicShopCatalogService;
    private final PublicCatalogService publicCatalogService;

    public MarketplaceHomeService(IslandRepository islandRepository,
                                  BusinessRepository businessRepository,
                                  VehicleRepository vehicleRepository,
                                  PublicShopCatalogService publicShopCatalogService,
                                  PublicCatalogService publicCatalogService) {
        this.islandRepository = islandRepository;
        this.businessRepository = businessRepository;
        this.vehicleRepository = vehicleRepository;
        this.publicShopCatalogService = publicShopCatalogService;
        this.publicCatalogService = publicCatalogService;
    }

    @Transactional(readOnly = true)
    public MarketplaceHomeDto getHomeMarketplaceOverview() {
        List<Island> activeIslands = islandRepository.findByActiveTrueOrderByDisplayOrderAsc();

        List<MarketplaceIslandDto> islandDtos = activeIslands.stream()
                .map(island -> {
                    long shopCount = businessRepository.countActiveApprovedByIslandId(island.getId());
                    long vehicleCount = vehicleRepository.countByIslandIdAndStatusAndDeletedAtIsNull(island.getId(), VehicleStatus.ACTIVE);
                    String imageUrl = resolveIslandImage(island.getCode());
                    return new MarketplaceIslandDto(
                            island.getId(),
                            island.getCode(),
                            island.getName(),
                            shopCount,
                            vehicleCount,
                            imageUrl
                    );
                })
                .toList();

        long rentalShops = businessRepository.countActiveApproved();
        MarketplaceServiceCountsDto serviceCounts = new MarketplaceServiceCountsDto(
                rentalShops,
                0L, // Cabs (Phase 16)
                0L, // Buses (Phase 16)
                0L, // Guides (Phase 17)
                0L  // Events (Phase 18)
        );

        PageResponse<PublicShopSummaryDto> shopsPage = publicShopCatalogService.listShops(null, null, 0, 6);
        List<PublicShopSummaryDto> featuredShops = shopsPage.content();

        PageResponse<PublicVehicleSummaryDto> vehiclesPage = publicCatalogService.searchVehicles(
                null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, "newest", null, 0, 8
        );
        List<PublicVehicleSummaryDto> featuredVehicles = vehiclesPage.content();

        return new MarketplaceHomeDto(
                islandDtos,
                serviceCounts,
                featuredShops,
                featuredVehicles
        );
    }

    private String resolveIslandImage(String code) {
        if (code == null) return "assets/images/islands/andaman-default.jpg";
        return switch (code.toUpperCase()) {
            case "SWARAJ", "HAVELOCK" -> "assets/images/islands/havelock.jpg";
            case "SHAHEED", "NEIL" -> "assets/images/islands/neil.jpg";
            case "PORT_BLAIR", "SA" -> "assets/images/islands/port-blair.jpg";
            case "BARATANG" -> "assets/images/islands/baratang.jpg";
            case "DIGLIPUR" -> "assets/images/islands/diglipur.jpg";
            default -> "assets/images/islands/andaman-default.jpg";
        };
    }
}
