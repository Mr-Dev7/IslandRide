import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  MarketplaceHomeDto,
  PublicShopCategoryDto,
  PublicShopDetailDto,
  PublicShopSummaryDto,
} from '../models/shop.models';
import { PageResponse, PublicVehicleSummaryDto } from '../models/vehicle.models';

@Injectable({
  providedIn: 'root',
})
export class ShopService {
  private readonly baseUrl = '/api/v1/shops';
  private readonly marketplaceUrl = '/api/v1/marketplace';

  constructor(private readonly http: HttpClient) {}

  listShops(
    islandId?: number,
    search?: string,
    page: number = 0,
    size: number = 12
  ): Observable<PageResponse<PublicShopSummaryDto>> {
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());

    if (islandId !== undefined && islandId !== null) {
      params = params.set('islandId', islandId.toString());
    }
    if (search && search.trim()) {
      params = params.set('search', search.trim());
    }

    return this.http.get<PageResponse<PublicShopSummaryDto>>(this.baseUrl, { params });
  }

  getShopDetail(publicId: string): Observable<PublicShopDetailDto> {
    return this.http.get<PublicShopDetailDto>(`${this.baseUrl}/${publicId}`);
  }

  getShopCategories(publicId: string): Observable<PublicShopCategoryDto[]> {
    return this.http.get<PublicShopCategoryDto[]>(`${this.baseUrl}/${publicId}/categories`);
  }

  getShopVehicles(
    publicId: string,
    categoryId?: number,
    startTime?: string,
    endTime?: string,
    page: number = 0,
    size: number = 12
  ): Observable<PageResponse<PublicVehicleSummaryDto>> {
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());

    if (categoryId !== undefined && categoryId !== null) {
      params = params.set('categoryId', categoryId.toString());
    }
    if (startTime) {
      params = params.set('startTime', startTime);
    }
    if (endTime) {
      params = params.set('endTime', endTime);
    }

    return this.http.get<PageResponse<PublicVehicleSummaryDto>>(`${this.baseUrl}/${publicId}/vehicles`, { params });
  }

  getMarketplaceHome(): Observable<MarketplaceHomeDto> {
    return this.http.get<MarketplaceHomeDto>(`${this.marketplaceUrl}/home`);
  }
}
