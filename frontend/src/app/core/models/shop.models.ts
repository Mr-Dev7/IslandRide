import { PartnerBusinessLocationDto, PublicVehicleSummaryDto } from './vehicle.models';

export interface PublicShopSummaryDto {
  id: number;
  publicId: string;
  legalName: string;
  tradeName: string;
  islandId?: number;
  islandName?: string;
  address?: string;
  contactPhone?: string;
  contactEmail?: string;
  description?: string;
  logoUrl?: string;
  bannerImageUrl?: string;
  vehicleCount: number;
  minDailyRate: number;
  vehicleCategories: string[];
  services: string[];
}

export interface PublicShopCategoryDto {
  id: number;
  code: string;
  name: string;
  vehicleType: string;
  vehicleCount: number;
  minDailyRate: number;
}

export interface PublicShopDetailDto {
  id: number;
  publicId: string;
  legalName: string;
  tradeName: string;
  islandId?: number;
  islandName?: string;
  address?: string;
  contactPhone?: string;
  contactEmail?: string;
  description?: string;
  logoUrl?: string;
  bannerImageUrl?: string;
  vehicleCount: number;
  minDailyRate: number;
  availableCategories: PublicShopCategoryDto[];
  operatingHubs: PartnerBusinessLocationDto[];
  services: string[];
}

export interface MarketplaceIslandDto {
  id: number;
  code: string;
  name: string;
  shopCount: number;
  vehicleCount: number;
  imageUrl: string;
}

export interface MarketplaceServiceCountsDto {
  rentalShops: number;
  cabs: number;
  buses: number;
  guides: number;
  events: number;
}

export interface MarketplaceHomeDto {
  islands: MarketplaceIslandDto[];
  serviceCounts: MarketplaceServiceCountsDto;
  featuredShops: PublicShopSummaryDto[];
  featuredVehicles: PublicVehicleSummaryDto[];
}

