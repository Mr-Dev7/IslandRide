import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  AdminPartnerSummaryDto,
  AuditLogDto,
  CommissionRecordDto,
  CustomerDetailDto,
  CustomerSummaryDto,
  PageResponse,
  PartnerCommissionSummaryDto,
  PlatformOverviewDto,
  SupportTicketDetailDto,
  SupportTicketSummaryDto,
  SystemSettingDto,
  UpdateCustomerStatusRequest,
} from '../models/admin.models';
import { AdminCreatePartnerRequest } from '../models/auth.models';

@Injectable({
  providedIn: 'root',
})
export class AdminManagementService {
  private readonly http = inject(HttpClient);

  // 1. Dashboard Metrics
  getDashboardMetrics(): Observable<PlatformOverviewDto> {
    return this.http.get<PlatformOverviewDto>('/api/v1/admin/dashboard/metrics');
  }

  // 2. Customer Management
  listCustomers(paramsObj?: {
    search?: string;
    status?: string;
    page?: number;
    size?: number;
  }): Observable<PageResponse<CustomerSummaryDto>> {
    let params = new HttpParams();
    if (paramsObj?.search) params = params.set('search', paramsObj.search);
    if (paramsObj?.status) params = params.set('status', paramsObj.status);
    if (paramsObj?.page !== undefined) params = params.set('page', paramsObj.page);
    if (paramsObj?.size !== undefined) params = params.set('size', paramsObj.size);
    return this.http.get<PageResponse<CustomerSummaryDto>>('/api/v1/admin/customers', { params });
  }

  getCustomerDetail(userId: number): Observable<CustomerDetailDto> {
    return this.http.get<CustomerDetailDto>(`/api/v1/admin/customers/${userId}`);
  }

  getCustomerBookings(userId: number, page = 0, size = 10): Observable<PageResponse<any>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<PageResponse<any>>(`/api/v1/admin/customers/${userId}/bookings`, { params });
  }

  getCustomerPayments(userId: number): Observable<any[]> {
    return this.http.get<any[]>(`/api/v1/admin/customers/${userId}/payments`);
  }

  updateCustomerStatus(userId: number, status: string, reason: string): Observable<CustomerDetailDto> {
    const body: UpdateCustomerStatusRequest = { status, reason };
    return this.http.patch<CustomerDetailDto>(`/api/v1/admin/customers/${userId}/status`, body);
  }

  // 3. Partner Management
  listPartnersPaginated(paramsObj?: {
    search?: string;
    status?: string;
    page?: number;
    size?: number;
  }): Observable<PageResponse<AdminPartnerSummaryDto>> {
    let params = new HttpParams();
    if (paramsObj?.search) params = params.set('search', paramsObj.search);
    if (paramsObj?.status) params = params.set('status', paramsObj.status);
    if (paramsObj?.page !== undefined) params = params.set('page', paramsObj.page);
    if (paramsObj?.size !== undefined) params = params.set('size', paramsObj.size);
    return this.http.get<PageResponse<AdminPartnerSummaryDto>>('/api/v1/admin/partners/paginated', { params });
  }

  createPartnerManually(request: AdminCreatePartnerRequest): Observable<any> {
    return this.http.post<any>('/api/v1/admin/partners', request);
  }

  getPartnerDetail(businessId: number): Observable<any> {
    return this.http.get<any>(`/api/v1/admin/partners/${businessId}`);
  }

  verifyPartner(businessId: number, status: string, rejectionReason?: string): Observable<any> {
    return this.http.post<any>(`/api/v1/admin/partners/${businessId}/verify`, {
      status,
      rejectionReason: rejectionReason || null,
    });
  }

  suspendPartner(businessId: number, reason: string): Observable<any> {
    return this.http.post<any>(`/api/v1/admin/partners/${businessId}/suspend`, { reason });
  }

  reactivatePartner(businessId: number, reason?: string): Observable<any> {
    return this.http.post<any>(`/api/v1/admin/partners/${businessId}/reactivate`, {
      reason: reason || null,
    });
  }

  // 4. Disputes & Support Tickets
  listSupportTickets(paramsObj?: {
    status?: string;
    category?: string;
    search?: string;
    page?: number;
    size?: number;
  }): Observable<PageResponse<SupportTicketSummaryDto>> {
    let params = new HttpParams();
    if (paramsObj?.status) params = params.set('status', paramsObj.status);
    if (paramsObj?.category) params = params.set('category', paramsObj.category);
    if (paramsObj?.search) params = params.set('search', paramsObj.search);
    if (paramsObj?.page !== undefined) params = params.set('page', paramsObj.page);
    if (paramsObj?.size !== undefined) params = params.set('size', paramsObj.size);
    return this.http.get<PageResponse<SupportTicketSummaryDto>>('/api/v1/admin/support/tickets', { params });
  }

  getSupportTicket(publicId: string): Observable<SupportTicketDetailDto> {
    return this.http.get<SupportTicketDetailDto>(`/api/v1/admin/support/tickets/${publicId}`);
  }

  updateTicketStatus(publicId: string, status: string, resolutionNotes?: string): Observable<SupportTicketDetailDto> {
    return this.http.patch<SupportTicketDetailDto>(`/api/v1/admin/support/tickets/${publicId}/status`, {
      status,
      resolutionNotes: resolutionNotes || null,
    });
  }

  assignTicket(publicId: string, assignedToUserId?: number): Observable<SupportTicketDetailDto> {
    return this.http.post<SupportTicketDetailDto>(`/api/v1/admin/support/tickets/${publicId}/assign`, {
      assignedToUserId: assignedToUserId || null,
    });
  }

  addTicketMessage(
    publicId: string,
    messageText: string,
    attachmentUrl?: string,
    isInternal = false
  ): Observable<SupportTicketDetailDto> {
    return this.http.post<SupportTicketDetailDto>(`/api/v1/admin/support/tickets/${publicId}/messages`, {
      messageText,
      attachmentUrl: attachmentUrl || null,
      isInternal,
    });
  }

  // 5. System Settings
  listSettings(): Observable<SystemSettingDto[]> {
    return this.http.get<SystemSettingDto[]>('/api/v1/admin/settings');
  }

  updateSetting(key: string, settingValue: string): Observable<SystemSettingDto> {
    return this.http.put<SystemSettingDto>(`/api/v1/admin/settings/${key}`, { settingValue });
  }

  // 6. Audit Logs
  listAuditLogs(paramsObj?: {
    action?: string;
    entityName?: string;
    search?: string;
    page?: number;
    size?: number;
  }): Observable<PageResponse<AuditLogDto>> {
    let params = new HttpParams();
    if (paramsObj?.action) params = params.set('action', paramsObj.action);
    if (paramsObj?.entityName) params = params.set('entityName', paramsObj.entityName);
    if (paramsObj?.search) params = params.set('search', paramsObj.search);
    if (paramsObj?.page !== undefined) params = params.set('page', paramsObj.page);
    if (paramsObj?.size !== undefined) params = params.set('size', paramsObj.size);
    return this.http.get<PageResponse<AuditLogDto>>('/api/v1/admin/audit-logs', { params });
  }

  // 7. Finance & Commissions
  listCommissions(paramsObj?: {
    businessId?: number;
    page?: number;
    size?: number;
  }): Observable<PageResponse<CommissionRecordDto>> {
    let params = new HttpParams();
    if (paramsObj?.businessId) params = params.set('businessId', paramsObj.businessId);
    if (paramsObj?.page !== undefined) params = params.set('page', paramsObj.page);
    if (paramsObj?.size !== undefined) params = params.set('size', paramsObj.size);
    return this.http.get<PageResponse<CommissionRecordDto>>('/api/v1/admin/finance/commissions', { params });
  }

  getPartnerCommissionSummaries(): Observable<PartnerCommissionSummaryDto[]> {
    return this.http.get<PartnerCommissionSummaryDto[]>('/api/v1/admin/finance/commissions/partner-summary');
  }

  // 8. Subadmin Governance (Super Admin)
  listSubadmins(): Observable<import('../models/admin.models').SubadminUserDto[]> {
    return this.http.get<import('../models/admin.models').SubadminUserDto[]>('/api/v1/admin/subadmins');
  }

  createSubadmin(request: import('../models/admin.models').CreateSubadminRequest): Observable<import('../models/admin.models').SubadminUserDto> {
    return this.http.post<import('../models/admin.models').SubadminUserDto>('/api/v1/admin/subadmins', request);
  }

  updateSubadminPermissions(id: number, permissions: string[]): Observable<import('../models/admin.models').SubadminUserDto> {
    return this.http.put<import('../models/admin.models').SubadminUserDto>(`/api/v1/admin/subadmins/${id}/permissions`, { permissions });
  }

  toggleSubadminStatus(id: number): Observable<import('../models/admin.models').SubadminUserDto> {
    return this.http.patch<import('../models/admin.models').SubadminUserDto>(`/api/v1/admin/subadmins/${id}/toggle-status`, {});
  }

  // 9. Central Verification & KYC Queue
  listVerificationCases(status = 'ALL', page = 0, size = 20): Observable<PageResponse<import('../models/admin.models').VerificationCaseDto>> {
    const params = new HttpParams().set('status', status).set('page', page.toString()).set('size', size.toString());
    return this.http.get<PageResponse<import('../models/admin.models').VerificationCaseDto>>('/api/v1/admin/verification/cases', { params });
  }

  reviewVerificationCase(
    casePublicId: string,
    request: import('../models/admin.models').ReviewVerificationCaseRequest
  ): Observable<import('../models/admin.models').VerificationCaseDto> {
    return this.http.post<import('../models/admin.models').VerificationCaseDto>(
      `/api/v1/admin/verification/cases/${casePublicId}/review`,
      request
    );
  }
}

