import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  PayoutRequestDto,
  PartnerLedgerEntryDto,
  ApprovePayoutRequest,
  RejectPayoutRequest,
  CompletePayoutRequest,
  FailPayoutRequest,
  ManualAdjustmentRequest,
  PayoutStatus,
} from '../models/payout.models';
import { PageResponse } from './partner-payout.service';

@Injectable({
  providedIn: 'root',
})
export class AdminPayoutService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/admin/payouts';

  listPayoutRequests(status?: PayoutStatus, businessId?: number, page = 0, size = 20): Observable<PageResponse<PayoutRequestDto>> {
    let params = new HttpParams().set('page', page.toString()).set('size', size.toString());
    if (status) {
      params = params.set('status', status);
    }
    if (businessId) {
      params = params.set('businessId', businessId.toString());
    }
    return this.http.get<PageResponse<PayoutRequestDto>>(this.baseUrl, { params });
  }

  getPayoutRequest(publicId: string): Observable<PayoutRequestDto> {
    return this.http.get<PayoutRequestDto>(`${this.baseUrl}/${publicId}`);
  }

  approvePayout(publicId: string, req: ApprovePayoutRequest = {}): Observable<PayoutRequestDto> {
    return this.http.post<PayoutRequestDto>(`${this.baseUrl}/${publicId}/approve`, req);
  }

  rejectPayout(publicId: string, req: RejectPayoutRequest): Observable<PayoutRequestDto> {
    return this.http.post<PayoutRequestDto>(`${this.baseUrl}/${publicId}/reject`, req);
  }

  markProcessing(publicId: string): Observable<PayoutRequestDto> {
    return this.http.post<PayoutRequestDto>(`${this.baseUrl}/${publicId}/process`, {});
  }

  completePayout(publicId: string, req: CompletePayoutRequest): Observable<PayoutRequestDto> {
    return this.http.post<PayoutRequestDto>(`${this.baseUrl}/${publicId}/complete`, req);
  }

  failPayout(publicId: string, req: FailPayoutRequest): Observable<PayoutRequestDto> {
    return this.http.post<PayoutRequestDto>(`${this.baseUrl}/${publicId}/fail`, req);
  }

  retryPayout(publicId: string): Observable<PayoutRequestDto> {
    return this.http.post<PayoutRequestDto>(`${this.baseUrl}/${publicId}/retry`, {});
  }

  listLedgerEntries(businessId?: number, page = 0, size = 20): Observable<PageResponse<PartnerLedgerEntryDto>> {
    let params = new HttpParams().set('page', page.toString()).set('size', size.toString());
    if (businessId) {
      params = params.set('businessId', businessId.toString());
    }
    return this.http.get<PageResponse<PartnerLedgerEntryDto>>(`${this.baseUrl}/ledger`, { params });
  }

  recordManualAdjustment(req: ManualAdjustmentRequest): Observable<PartnerLedgerEntryDto> {
    return this.http.post<PartnerLedgerEntryDto>(`${this.baseUrl}/ledger/adjust`, req);
  }
}

