import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { PartnerPortalService } from '../../core/services/partner-portal.service';
import { PartnerProfileComponent } from './profile/partner-profile.component';
import { PartnerExtensionsComponent } from '../partner-fleet/partner-extensions.component';
import { PartnerNotificationsComponent } from './notifications/partner-notifications.component';
import {
  BookingExtensionDto,
  BusinessDocumentDto,
  NotificationDto,
  PartnerDashboardSummaryDto,
  PartnerFleetScheduleDto,
  PartnerProfileDto,
} from '../../core/models/partner.models';

describe('Partner Workflows Frontend Suite (Phase 9)', () => {
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            currentUser: signal({
              id: 10,
              email: 'partner@islandride.in',
              roles: ['ROLE_PARTNER_OWNER'],
              businessId: 1,
            }),
            logout: () => ({ subscribe: () => {} }),
          },
        },
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  describe('PartnerPortalService API Integration', () => {
    let service: PartnerPortalService;

    beforeEach(() => {
      service = TestBed.inject(PartnerPortalService);
    });

    it('should fetch aggregated partner dashboard metrics', () => {
      const mockDashboard: PartnerDashboardSummaryDto = {
        business: {
          businessPublicId: 'bus_123',
          businessName: 'Port Blair Rentals',
          legalName: 'PB Rentals LLP',
          verificationStatus: 'APPROVED',
          commissionRatePercentage: 15,
          autoApprovalEnabled: false,
        },
        fleet: {
          totalVehicles: 5,
          activeVehicles: 3,
          pendingReviewVehicles: 1,
          pausedVehicles: 0,
          maintenanceVehicles: 1,
          rejectedVehicles: 0,
          expiringDocumentsCount: 1,
        },
        bookings: {
          pendingApprovalCount: 2,
          confirmedUpcomingCount: 4,
          activeOngoingCount: 3,
          completedCount: 12,
          cancelledCount: 1,
          pendingExtensionRequestsCount: 1,
        },
        availability: {
          totalOfflineBlocksCount: 2,
          activeMaintenanceCount: 1,
        },
        financials: {
          currency: 'INR',
          grossBookingsAmount: 48000,
          platformCommissionAmount: 7200,
          netPartnerEarningsAmount: 40800,
          pendingSettlementAmount: 12400,
          receivablesOutstandingAmount: 2500,
        },
        unreadNotificationsCount: 3,
        alerts: [
          {
            alertType: 'WARNING',
            title: 'Expiring Vehicle Documents',
            message: '1 vehicle has documents expiring within 30 days',
            actionUrl: '/partner/fleet',
          },
        ],
      };

      service.getDashboard().subscribe((data) => {
        expect(data.business.businessName).toBe('Port Blair Rentals');
        expect(data.fleet.activeVehicles).toBe(3);
        expect(data.financials.netPartnerEarningsAmount).toBe(40800);
      });

      const req = httpMock.expectOne('/api/v1/partners/dashboard');
      expect(req.request.method).toBe('GET');
      req.flush(mockDashboard);
    });

    it('should upload business document with multipart form data', () => {
      const file = new File(['dummy content'], 'trade_license.pdf', { type: 'application/pdf' });
      const mockDoc: BusinessDocumentDto = {
        publicId: 'doc_999',
        documentType: 'TRADE_LICENSE',
        documentNumber: 'TL-2026-99',
        documentUrl: '/api/v1/partners/documents/doc_999/download',
        fileName: 'trade_license.pdf',
        mimeType: 'application/pdf',
        fileSizeBytes: 1024,
        verificationStatus: 'PENDING',
        createdAt: '2026-11-15T10:00:00Z',
      };

      service.uploadDocument(file, 'TRADE_LICENSE', 'TL-2026-99').subscribe((res) => {
        expect(res.publicId).toBe('doc_999');
        expect(res.verificationStatus).toBe('PENDING');
      });

      const req = httpMock.expectOne('/api/v1/partners/documents');
      expect(req.request.method).toBe('POST');
      expect(req.request.body instanceof FormData).toBeTrue();
      req.flush(mockDoc);
    });

    it('should submit business profile for review', () => {
      service.submitForReview().subscribe((res) => {
        expect(res.verificationStatus).toBe('UNDER_REVIEW');
      });

      const req = httpMock.expectOne('/api/v1/partners/submit');
      expect(req.request.method).toBe('POST');
      req.flush({ status: 'SUCCESS', verificationStatus: 'UNDER_REVIEW' });
    });

    it('should create offline walk-in rental block', () => {
      service
        .createOfflineRental('veh_123', {
          startTime: '2026-11-20T10:00:00Z',
          endTime: '2026-11-22T10:00:00Z',
          blockType: 'OFFLINE_RENTAL',
          reason: 'Walk-in hotel guest',
          customerName: 'Rohit Verma',
          customerPhone: '+919876543210',
          offlineBookingReference: 'WLK-102',
        })
        .subscribe((block) => {
          expect(block.blockType).toBe('OFFLINE_RENTAL');
          expect(block.customerName).toBe('Rohit Verma');
        });

      const req = httpMock.expectOne('/api/v1/partners/vehicles/veh_123/availability/blocks');
      expect(req.request.method).toBe('POST');
      expect(req.request.body.blockType).toBe('OFFLINE_RENTAL');
      expect(req.request.body.customerName).toBe('Rohit Verma');
      req.flush({
        publicId: 'blk_123',
        vehiclePublicId: 'veh_123',
        blockType: 'OFFLINE_RENTAL',
        startTime: '2026-11-20T10:00:00Z',
        endTime: '2026-11-22T10:00:00Z',
        reason: 'Walk-in hotel guest',
        status: 'ACTIVE',
        notes: null,
        restrictionDetails: null,
        customerName: 'Rohit Verma',
        customerPhone: '+919876543210',
        offlineBookingReference: 'WLK-102',
        removable: true,
        createdAt: '2026-11-15T12:00:00Z',
        cancelledAt: null,
      });
    });

    it('should approve booking duration extension request', () => {
      service.approveExtension('ext_100').subscribe((res) => {
        expect(res.status).toBe('APPROVED');
      });

      const req = httpMock.expectOne('/api/v1/partners/bookings/extensions/ext_100/approve');
      expect(req.request.method).toBe('POST');
      req.flush({
        publicId: 'ext_100',
        bookingPublicId: 'bkg_100',
        requestedEndTime: '2026-11-22T12:00:00Z',
        originalEndTime: '2026-11-21T12:00:00Z',
        additionalHours: 24,
        additionalPrice: 900,
        status: 'APPROVED',
        createdByUserId: 1,
        createdAt: '2026-11-15T12:00:00Z',
      });
    });

    it('should mark all partner notifications as read', () => {
      service.markAllNotificationsRead().subscribe((res) => {
        expect(res.markedReadCount).toBe(5);
      });

      const req = httpMock.expectOne('/api/v1/partners/notifications/read-all');
      expect(req.request.method).toBe('POST');
      req.flush({ markedReadCount: 5 });
    });
  });

  describe('PartnerProfileComponent', () => {
    let fixture: ComponentFixture<PartnerProfileComponent>;
    let component: PartnerProfileComponent;

    beforeEach(() => {
      fixture = TestBed.createComponent(PartnerProfileComponent);
      component = fixture.componentInstance;
    });

    it('should load business profile and render document verification status', () => {
      const mockProfile: PartnerProfileDto = {
        publicId: 'bus_99',
        businessName: 'Havelock Scooters',
        legalName: 'Havelock Scooters LLP',
        registrationNumber: 'REG-HL-101',
        gstin: '35AAAAA0000A1Z5',
        pan: 'AAACH1234F',
        verificationStatus: 'UNDER_REVIEW',
        commissionRatePercentage: 15,
        autoApprovalEnabled: false,
        documents: [
          {
            publicId: 'doc_1',
            documentType: 'TRADE_LICENSE',
            documentNumber: 'TL-101',
            documentUrl: '/doc_1/download',
            fileName: 'trade.pdf',
            mimeType: 'application/pdf',
            fileSizeBytes: 2048,
            verificationStatus: 'PENDING',
            createdAt: '2026-11-15T10:00:00Z',
          },
        ],
      };

      fixture.detectChanges(); // triggers ngOnInit -> loadProfile()

      const req = httpMock.expectOne('/api/v1/partners/profile');
      expect(req.request.method).toBe('GET');
      req.flush(mockProfile);

      fixture.detectChanges();

      expect(component.profile()?.businessName).toBe('Havelock Scooters');
      expect(component.documents().length).toBe(1);
      expect(component.profile()?.verificationStatus).toBe('UNDER_REVIEW');

      const el: HTMLElement = fixture.nativeElement;
      expect(el.textContent).toContain('Havelock Scooters');
      expect(el.textContent).toContain('UNDER_REVIEW');
      expect(el.textContent).toContain('Andaman Trade License');
    });
  });

  describe('PartnerExtensionsComponent', () => {
    let fixture: ComponentFixture<PartnerExtensionsComponent>;
    let component: PartnerExtensionsComponent;

    beforeEach(() => {
      fixture = TestBed.createComponent(PartnerExtensionsComponent);
      component = fixture.componentInstance;
    });

    it('should list pending extension requests and display duration and price', () => {
      const mockExts: BookingExtensionDto[] = [
        {
          publicId: 'ext_abc',
          bookingPublicId: 'bkg_xyz',
          requestedEndTime: '2026-11-23T14:00:00Z',
          originalEndTime: '2026-11-22T14:00:00Z',
          additionalHours: 24,
          additionalPrice: 950,
          status: 'PENDING',
          notes: 'Visiting Radhanagar sunset',
          createdByUserId: 5,
          createdAt: '2026-11-15T10:00:00Z',
        },
      ];

      fixture.detectChanges(); // triggers ngOnInit -> loadExtensions()

      const req = httpMock.expectOne((r) => r.url === '/api/v1/partners/bookings/extensions');
      expect(req.request.method).toBe('GET');
      expect(req.request.params.get('status')).toBe('PENDING');
      req.flush(mockExts);

      fixture.detectChanges();

      expect(component.extensions().length).toBe(1);
      const el: HTMLElement = fixture.nativeElement;
      expect(el.textContent).toContain('bkg_xyz');
      expect(el.textContent).toContain('24 Hours');
      expect(el.textContent).toContain('950');
      expect(el.textContent).toContain('Visiting Radhanagar sunset');
    });
  });

  describe('PartnerNotificationsComponent', () => {
    let fixture: ComponentFixture<PartnerNotificationsComponent>;
    let component: PartnerNotificationsComponent;

    beforeEach(() => {
      fixture = TestBed.createComponent(PartnerNotificationsComponent);
      component = fixture.componentInstance;
    });

    it('should list notifications and mark single item as read', () => {
      const mockNotifs: NotificationDto[] = [
        {
          publicId: 'not_1',
          title: 'New Booking Request',
          body: 'Tourist requested booking for Honda Activa 6G',
          category: 'BOOKING',
          referenceId: 'bkg_77',
          isRead: false,
          createdAt: '2026-11-15T10:00:00Z',
        },
        {
          publicId: 'not_2',
          title: 'Daily Payout Settled',
          body: '₹4,500 transferred to bank',
          category: 'FINANCE',
          isRead: true,
          readAt: '2026-11-15T11:00:00Z',
          createdAt: '2026-11-15T09:00:00Z',
        },
      ];

      fixture.detectChanges(); // triggers ngOnInit -> loadNotifications()

      const req = httpMock.expectOne('/api/v1/partners/notifications');
      expect(req.request.method).toBe('GET');
      req.flush(mockNotifs);

      fixture.detectChanges();

      expect(component.notifications().length).toBe(2);
      expect(component.notifications()[0].isRead).toBeFalse();

      component.markRead('not_1');

      const patchReq = httpMock.expectOne('/api/v1/partners/notifications/not_1/read');
      expect(patchReq.request.method).toBe('PATCH');
      patchReq.flush({ ...mockNotifs[0], isRead: true, readAt: '2026-11-15T12:00:00Z' });

      expect(component.notifications()[0].isRead).toBeTrue();
    });
  });
});

