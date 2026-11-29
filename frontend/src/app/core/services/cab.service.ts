import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  CabBooking,
  CabCategory,
  CabDriver,
  CabQuoteRequest,
  CabQuoteResponse,
  CabVehicle,
  CreateCabBookingRequest,
} from '../models/cab.models';
import { PageResponse } from '../models/vehicle.models';

@Injectable({
  providedIn: 'root',
})
export class CabService {
  private readonly publicUrl = '/api/v1/cabs';
  private readonly partnerUrl = '/api/v1/partners/cabs';

  constructor(private readonly http: HttpClient) {}

  getCategories(): Observable<CabCategory[]> {
    return this.http.get<CabCategory[]>(`${this.publicUrl}/categories`);
  }

  searchCabs(islandId: number, categoryCode?: string, minSeats?: number): Observable<CabVehicle[]> {
    let params = new HttpParams().set('islandId', islandId.toString());
    if (categoryCode) {
      params = params.set('categoryCode', categoryCode);
    }
    if (minSeats !== undefined && minSeats !== null) {
      params = params.set('minSeats', minSeats.toString());
    }
    return this.http.get<CabVehicle[]>(`${this.publicUrl}/search`, { params });
  }

  getQuote(request: CabQuoteRequest): Observable<CabQuoteResponse> {
    return this.http.post<CabQuoteResponse>(`${this.publicUrl}/quote`, request);
  }

  createBooking(request: CreateCabBookingRequest): Observable<CabBooking> {
    return this.http.post<CabBooking>(`${this.publicUrl}/bookings`, request);
  }

  getBookingByReference(reference: string): Observable<CabBooking> {
    return this.http.get<CabBooking>(`${this.publicUrl}/bookings/${reference}`);
  }

  // Partner Fleet & Dispatch APIs
  registerVehicle(request: Partial<CabVehicle>, businessPublicId?: string): Observable<CabVehicle> {
    let params = new HttpParams();
    if (businessPublicId) {
      params = params.set('businessPublicId', businessPublicId);
    }
    return this.http.post<CabVehicle>(`${this.partnerUrl}/vehicles`, request, { params });
  }

  getPartnerVehicles(businessPublicId?: string, page: number = 0, size: number = 15): Observable<PageResponse<CabVehicle>> {
    let params = new HttpParams().set('page', page.toString()).set('size', size.toString());
    if (businessPublicId) {
      params = params.set('businessPublicId', businessPublicId);
    }
    return this.http.get<PageResponse<CabVehicle>>(`${this.partnerUrl}/vehicles`, { params });
  }

  registerDriver(request: Partial<CabDriver>, businessPublicId?: string): Observable<CabDriver> {
    let params = new HttpParams();
    if (businessPublicId) {
      params = params.set('businessPublicId', businessPublicId);
    }
    return this.http.post<CabDriver>(`${this.partnerUrl}/drivers`, request, { params });
  }

  getPartnerDrivers(businessPublicId?: string, page: number = 0, size: number = 15): Observable<PageResponse<CabDriver>> {
    let params = new HttpParams().set('page', page.toString()).set('size', size.toString());
    if (businessPublicId) {
      params = params.set('businessPublicId', businessPublicId);
    }
    return this.http.get<PageResponse<CabDriver>>(`${this.partnerUrl}/drivers`, { params });
  }

  getPartnerBookings(businessPublicId?: string, page: number = 0, size: number = 15): Observable<PageResponse<CabBooking>> {
    let params = new HttpParams().set('page', page.toString()).set('size', size.toString());
    if (businessPublicId) {
      params = params.set('businessPublicId', businessPublicId);
    }
    return this.http.get<PageResponse<CabBooking>>(`${this.partnerUrl}/bookings`, { params });
  }

  assignTrip(bookingPublicId: string, vehiclePublicId: string, driverPublicId: string, businessPublicId?: string): Observable<CabBooking> {
    let params = new HttpParams();
    if (businessPublicId) {
      params = params.set('businessPublicId', businessPublicId);
    }
    return this.http.post<CabBooking>(`${this.partnerUrl}/bookings/${bookingPublicId}/assign`, {
      cabVehiclePublicId: vehiclePublicId,
      cabDriverPublicId: driverPublicId,
    }, { params });
  }

  updateTripStatus(bookingPublicId: string, status: string, businessPublicId?: string): Observable<CabBooking> {
    let params = new HttpParams().set('status', status);
    if (businessPublicId) {
      params = params.set('businessPublicId', businessPublicId);
    }
    return this.http.patch<CabBooking>(`${this.partnerUrl}/bookings/${bookingPublicId}/status`, {}, { params });
  }
}

