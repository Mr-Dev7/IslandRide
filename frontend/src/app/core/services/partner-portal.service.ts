import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  BookingExtensionDto,
  BusinessDocumentDto,
  NotificationDto,
  PartnerDashboardSummaryDto,
  PartnerFleetScheduleDto,
  PartnerProfileDto,
} from '../models/partner.models';
import { AvailabilityBlockDto, CreateAvailabilityBlockRequest } from '../models/vehicle.models';

@Injectable({
  providedIn: 'root',
})
export class PartnerPortalService {
  private readonly http = inject(HttpClient);

  // Dashboard
  getDashboard(): Observable<PartnerDashboardSummaryDto> {
    return this.http.get<PartnerDashboardSummaryDto>('/api/v1/partners/dashboard');
  }

  // Profile & Business Details
  getProfile(): Observable<PartnerProfileDto> {
    return this.http.get<PartnerProfileDto>('/api/v1/partners/profile');
  }

  submitForReview(): Observable<{ status: string; verificationStatus: string }> {
    return this.http.post<{ status: string; verificationStatus: string }>('/api/v1/partners/submit', {});
  }

  // Business Documents (PAN, Trade License, GST, Owner ID, etc.)
  listDocuments(): Observable<BusinessDocumentDto[]> {
    return this.http.get<BusinessDocumentDto[]>('/api/v1/partners/documents');
  }

  uploadDocument(
    file: File,
    documentType: string,
    documentNumber?: string
  ): Observable<BusinessDocumentDto> {
    const formData = new FormData();
    formData.append('file', file, file.name);
    formData.append('documentType', documentType);
    if (documentNumber) {
      formData.append('documentNumber', documentNumber);
    }
    return this.http.post<BusinessDocumentDto>('/api/v1/partners/documents', formData);
  }

  deleteDocument(publicId: string): Observable<void> {
    return this.http.delete<void>(`/api/v1/partners/documents/${publicId}`);
  }

  downloadDocument(publicId: string): Observable<Blob> {
    return this.http.get(`/api/v1/partners/documents/${publicId}/download`, {
      responseType: 'blob',
    });
  }

  // Schedule & Offline Rentals
  getFleetSchedule(from: string, to: string): Observable<PartnerFleetScheduleDto> {
    const params = new HttpParams().set('from', from).set('to', to);
    return this.http.get<PartnerFleetScheduleDto>('/api/v1/partners/availability/schedule', {
      params,
    });
  }

  createOfflineRental(
    vehiclePublicId: string,
    req: CreateAvailabilityBlockRequest
  ): Observable<AvailabilityBlockDto> {
    return this.http.post<AvailabilityBlockDto>(
      `/api/v1/partners/vehicles/${vehiclePublicId}/availability/blocks`,
      req
    );
  }

  // Booking Extension Requests
  listExtensions(status?: string): Observable<BookingExtensionDto[]> {
    let params = new HttpParams();
    if (status) {
      params = params.set('status', status);
    }
    return this.http.get<BookingExtensionDto[]>('/api/v1/partners/bookings/extensions', {
      params,
    });
  }

  listExtensionsForBooking(bookingPublicId: string): Observable<BookingExtensionDto[]> {
    return this.http.get<BookingExtensionDto[]>(
      `/api/v1/partners/bookings/${bookingPublicId}/extensions`
    );
  }

  approveExtension(publicId: string): Observable<BookingExtensionDto> {
    return this.http.post<BookingExtensionDto>(
      `/api/v1/partners/bookings/extensions/${publicId}/approve`,
      {}
    );
  }

  rejectExtension(publicId: string, rejectionReason: string): Observable<BookingExtensionDto> {
    return this.http.post<BookingExtensionDto>(
      `/api/v1/partners/bookings/extensions/${publicId}/reject`,
      { rejectionReason }
    );
  }

  // Notifications
  getNotifications(): Observable<NotificationDto[]> {
    return this.http.get<NotificationDto[]>('/api/v1/partners/notifications');
  }

  getUnreadNotificationsCount(): Observable<{ unreadCount: number }> {
    return this.http.get<{ unreadCount: number }>('/api/v1/partners/notifications/unread-count');
  }

  markNotificationRead(publicId: string): Observable<NotificationDto> {
    return this.http.patch<NotificationDto>(
      `/api/v1/partners/notifications/${publicId}/read`,
      {}
    );
  }

  markAllNotificationsRead(): Observable<{ markedReadCount: number }> {
    return this.http.post<{ markedReadCount: number }>(
      '/api/v1/partners/notifications/read-all',
      {}
    );
  }
}

