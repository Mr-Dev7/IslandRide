package com.islandride.shop.api;

import com.islandride.shop.dto.PublicShopDtos.MarketplaceHomeDto;
import com.islandride.shop.service.MarketplaceHomeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/marketplace")
@Tag(name = "Marketplace Overview", description = "Aggregated public data for Andaman multi-service tourism marketplace")
public class MarketplaceHomeController {

    private final MarketplaceHomeService marketplaceHomeService;

    public MarketplaceHomeController(MarketplaceHomeService marketplaceHomeService) {
        this.marketplaceHomeService = marketplaceHomeService;
    }

    @GetMapping("/home")
    @Operation(summary = "Get aggregated marketplace home overview: islands, service counts, featured shops and vehicles")
    public MarketplaceHomeDto getMarketplaceHomeOverview() {
        return marketplaceHomeService.getHomeMarketplaceOverview();
    }
}

