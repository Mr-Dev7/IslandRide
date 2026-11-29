import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  PartnerFinancialSummaryDto,
  PartnerLedgerEntryDto,
  PayoutRequestDto,
  PartnerBankAccountDto,
  CreatePayoutRequest,
  AddBankAccountRequest,
} from '../models/payout.models';

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

@Injectable({
  providedIn: 'root',
})
export class PartnerPayoutService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/partners/payouts';

  getFinancialSummary(): Observable<PartnerFinancialSummaryDto> {
    return this.http.get<PartnerFinancialSummaryDto>(`${this.baseUrl}/summary`);
  }

  getLedgerEntries(page = 0, size = 20): Observable<PageResponse<PartnerLedgerEntryDto>> {
    const params = new HttpParams().set('page', page.toString()).set('size', size.toString());
    return this.http.get<PageResponse<PartnerLedgerEntryDto>>(`${this.baseUrl}/ledger`, { params });
  }

  requestPayout(req: CreatePayoutRequest, idempotencyKey?: string): Observable<PayoutRequestDto> {
    let headers: { [header: string]: string } = {};
    if (idempotencyKey) {
      headers['Idempotency-Key'] = idempotencyKey;
    }
    return this.http.post<PayoutRequestDto>(`${this.baseUrl}/requests`, req, { headers });
  }

  getPayoutRequests(page = 0, size = 15): Observable<PageResponse<PayoutRequestDto>> {
    const params = new HttpParams().set('page', page.toString()).set('size', size.toString());
    return this.http.get<PageResponse<PayoutRequestDto>>(`${this.baseUrl}/requests`, { params });
  }

  getPayoutRequest(publicId: string): Observable<PayoutRequestDto> {
    return this.http.get<PayoutRequestDto>(`${this.baseUrl}/requests/${publicId}`);
  }

  getBankAccounts(): Observable<PartnerBankAccountDto[]> {
    return this.http.get<PartnerBankAccountDto[]>(`${this.baseUrl}/bank-accounts`);
  }

  addBankAccount(req: AddBankAccountRequest): Observable<PartnerBankAccountDto> {
    return this.http.post<PartnerBankAccountDto>(`${this.baseUrl}/bank-accounts`, req);
  }
}

