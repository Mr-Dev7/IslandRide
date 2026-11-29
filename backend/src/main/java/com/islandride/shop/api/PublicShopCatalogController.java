package com.islandride.shop.api;

import com.islandride.core.dto.PageResponse;
import com.islandride.inventory.dto.PublicVehicleSummaryDto;
import com.islandride.shop.dto.PublicShopDtos.*;
import com.islandride.shop.service.PublicShopCatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/shops")
@Tag(name = "Public Shop Directory", description = "Endpoints for tourists discovering partner shops and exploring fleets")
public class PublicShopCatalogController {

    private final PublicShopCatalogService shopCatalogService;

    public PublicShopCatalogController(PublicShopCatalogService shopCatalogService) {
        this.shopCatalogService = shopCatalogService;
    }

    @GetMapping
    @Operation(summary = "Discover approved partner shops with stable island directory rule")
    public PageResponse<PublicShopSummaryDto> listShops(
            @RequestParam(required = false) Long islandId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        return shopCatalogService.listShops(islandId, search, page, size);
    }

    @GetMapping("/{publicId}")
    @Operation(summary = "Get detailed shop storefront profile, operating hubs and fleet summary")
    public PublicShopDetailDto getShopDetail(@PathVariable String publicId) {
        return shopCatalogService.getShopDetail(publicId);
    }

    @GetMapping("/{publicId}/categories")
    @Operation(summary = "Get distinct vehicle categories available in a specific shop")
    public List<PublicShopCategoryDto> getShopCategories(@PathVariable String publicId) {
        return shopCatalogService.getShopCategories(publicId);
    }

    @GetMapping("/{publicId}/vehicles")
    @Operation(summary = "Explore and filter vehicles belonging to a specific shop")
    public PageResponse<PublicVehicleSummaryDto> getShopVehicles(
            @PathVariable String publicId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endTime,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        return shopCatalogService.getShopVehicles(publicId, categoryId, startTime, endTime, page, size);
    }
}

