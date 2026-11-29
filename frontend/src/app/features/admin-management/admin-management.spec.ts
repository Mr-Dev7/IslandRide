import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { AdminManagementService } from '../../core/services/admin-management.service';
import { AdminDashboardComponent } from '../admin-dashboard/admin-dashboard.component';
import { AdminCustomersComponent } from './admin-customers.component';
import { AdminPartnersComponent } from './admin-partners.component';
import { AdminSupportComponent } from './admin-support.component';
import { AdminSettingsComponent } from './admin-settings.component';
import { AdminAuditComponent } from './admin-audit.component';
import { AdminCommissionsComponent } from './admin-commissions.component';
import {
  AdminPartnerSummaryDto,
  AuditLogDto,
  CommissionRecordDto,
  CustomerDetailDto,
  CustomerSummaryDto,
  PartnerCommissionSummaryDto,
  PlatformOverviewDto,
  SupportTicketDetailDto,
  SupportTicketSummaryDto,
  SystemSettingDto,
} from '../../core/models/admin.models';

describe('Phase 11 — Admin Control Panel & Platform Management Tests', () => {
  let httpTesting: HttpTestingController;

  const mockUserSignal = signal<any>({
    userId: 1,
    email: 'superadmin@islandride.in',
    roles: ['ROLE_SUPER_ADMIN', 'ROLE_OPERATIONS_ADMIN', 'ROLE_FINANCE_ADMIN', 'ROLE_SUPPORT_AGENT'],
  });

  const mockAuthService = {
    currentUser: mockUserSignal,
    logout: jasmine.createSpy('logout').and.returnValue({ subscribe: (fn: any) => fn && fn() }),
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AuthService, useValue: mockAuthService },
      ],
    });

    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  describe('AdminManagementService', () => {
    it('should fetch platform dashboard metrics', () => {
      const service = TestBed.inject(AdminManagementService);
      const mockOverview: PlatformOverviewDto = {
        customerMetrics: { totalCustomers: 10, activeCustomers: 9, suspendedCustomers: 1, newCustomersLast30Days: 5 },
        partnerMetrics: { totalPartners: 4, approvedPartners: 3, pendingVerification: 1, suspendedPartners: 0, rejectedPartners: 0 },
        vehicleMetrics: { totalVehicles: 15, activeVehicles: 12, pendingModeration: 2, pausedVehicles: 1 },
        bookingMetrics: { totalBookings: 25, pendingApproval: 2, activeTrips: 8, completedBookings: 14, cancelledBookings: 1 },
        financialMetrics: { totalRentalRevenue: 50000, grossSecurityDepositsHeld: 10000, platformCommissionsEarned: 5000, convenienceFeesCollected: 1250, refundedAmount: 0 },
        categoryDistribution: [{ label: 'Scooter', count: 10, percentage: 66.7 }],
        verificationStatusDistribution: [{ label: 'APPROVED', count: 3, percentage: 75 }],
        popularPickupLocations: [{ label: 'Port Blair Airport Hub', count: 18, percentage: 72 }],
        bookingTrendsLast7Days: [{ periodLabel: '2026-11-15', count: 4, amount: 8000 }],
        generatedAt: '2026-11-15T18:00:00Z',
      };

      service.getDashboardMetrics().subscribe((res) => {
        expect(res.customerMetrics.totalCustomers).toBe(10);
        expect(res.bookingMetrics.activeTrips).toBe(8);
      });

      const req = httpTesting.expectOne('/api/v1/admin/dashboard/metrics');
      expect(req.request.method).toBe('GET');
      req.flush(mockOverview);
    });

    it('should list customers and update customer status', () => {
      const service = TestBed.inject(AdminManagementService);

      service.listCustomers({ search: 'test', status: 'ACTIVE', page: 0, size: 15 }).subscribe((page) => {
        expect(page.content.length).toBe(1);
      });

      const req1 = httpTesting.expectOne((r) => r.url === '/api/v1/admin/customers');
      expect(req1.request.params.get('search')).toBe('test');
      expect(req1.request.params.get('status')).toBe('ACTIVE');
      req1.flush({
        content: [
          {
            userId: 99,
            publicId: 'usr_test',
            firstName: 'Aarav',
            lastName: 'Sharma',
            email: 'aarav@gmail.com',
            phone: '+919876543210',
            status: 'ACTIVE',
            isEmailVerified: true,
            isPhoneVerified: true,
            createdAt: '2026-11-01T00:00:00Z',
            totalBookings: 2,
            totalSpent: 4500,
          },
        ],
        totalElements: 1,
        totalPages: 1,
        size: 15,
        number: 0,
      });

      service.updateCustomerStatus(99, 'SUSPENDED', 'Fraudulent chargeback').subscribe((res) => {
        expect(res.status).toBe('SUSPENDED');
      });

      const req2 = httpTesting.expectOne('/api/v1/admin/customers/99/status');
      expect(req2.request.method).toBe('PATCH');
      expect(req2.request.body).toEqual({ status: 'SUSPENDED', reason: 'Fraudulent chargeback' });
      req2.flush({
        userId: 99,
        publicId: 'usr_test',
        firstName: 'Aarav',
        lastName: 'Sharma',
        email: 'aarav@gmail.com',
        phone: '+919876543210',
        status: 'SUSPENDED',
        isEmailVerified: true,
        isPhoneVerified: true,
        createdAt: '2026-11-01T00:00:00Z',
        roles: ['ROLE_TOURIST'],
        totalBookings: 2,
        totalSpent: 4500,
      });
    });

    it('should manage partner verification, suspension, and reactivation', () => {
      const service = TestBed.inject(AdminManagementService);

      service.verifyPartner(5, 'APPROVED').subscribe((res) => expect(res.success).toBe(true));
      const req1 = httpTesting.expectOne('/api/v1/admin/partners/5/verify');
      expect(req1.request.body).toEqual({ status: 'APPROVED', rejectionReason: null });
      req1.flush({ success: true });

      service.suspendPartner(5, 'License expired').subscribe((res) => expect(res.success).toBe(true));
      const req2 = httpTesting.expectOne('/api/v1/admin/partners/5/suspend');
      expect(req2.request.body).toEqual({ reason: 'License expired' });
      req2.flush({ success: true });

      service.reactivatePartner(5).subscribe((res) => expect(res.success).toBe(true));
      const req3 = httpTesting.expectOne('/api/v1/admin/partners/5/reactivate');
      req3.flush({ success: true });
    });

    it('should manage support tickets and internal messages', () => {
      const service = TestBed.inject(AdminManagementService);

      service.getSupportTicket('tkt_123').subscribe((t) => {
        expect(t.ticketNumber).toBe('TKT-1001');
        expect(t.messages.length).toBe(2);
      });

      const req1 = httpTesting.expectOne('/api/v1/admin/support/tickets/tkt_123');
      req1.flush({
        ticketId: 10,
        publicId: 'tkt_123',
        ticketNumber: 'TKT-1001',
        title: 'Ferry delay',
        category: 'BOOKING',
        priority: 'HIGH',
        status: 'OPEN',
        userId: 1,
        userFullName: 'Tourist User',
        userEmail: 'tourist@islandride.in',
        messages: [
          { messageId: 1, senderUserId: 1, senderName: 'Tourist', senderRole: 'ROLE_TOURIST', messageText: 'Ferry delayed', isInternal: false, createdAt: '2026-11-15T10:00:00Z' },
          { messageId: 2, senderUserId: 2, senderName: 'Support', senderRole: 'ROLE_SUPPORT_AGENT', messageText: 'Staff checking hub', isInternal: true, createdAt: '2026-11-15T10:05:00Z' },
        ],
        createdAt: '2026-11-15T10:00:00Z',
      });

      service.addTicketMessage('tkt_123', 'Contacted partner', undefined, true).subscribe();
      const req2 = httpTesting.expectOne('/api/v1/admin/support/tickets/tkt_123/messages');
      expect(req2.request.body).toEqual({ messageText: 'Contacted partner', attachmentUrl: null, isInternal: true });
      req2.flush({});

      service.updateTicketStatus('tkt_123', 'RESOLVED', 'Pickup adjusted').subscribe();
      const req3 = httpTesting.expectOne('/api/v1/admin/support/tickets/tkt_123/status');
      expect(req3.request.body).toEqual({ status: 'RESOLVED', resolutionNotes: 'Pickup adjusted' });
      req3.flush({});
    });

    it('should manage operational settings', () => {
      const service = TestBed.inject(AdminManagementService);

      service.listSettings().subscribe((list) => expect(list.length).toBe(1));
      const req1 = httpTesting.expectOne('/api/v1/admin/settings');
      req1.flush([{ settingKey: 'convenience.fee.flat', settingValue: '99.00', dataType: 'NUMBER', description: 'Fee', isEncrypted: false, updatedAt: '2026-11-15T00:00:00Z' }]);

      service.updateSetting('convenience.fee.flat', '120.00').subscribe((res) => {
        expect(res.settingValue).toBe('120.00');
      });
      const req2 = httpTesting.expectOne('/api/v1/admin/settings/convenience.fee.flat');
      expect(req2.request.method).toBe('PUT');
      expect(req2.request.body).toEqual({ settingValue: '120.00' });
      req2.flush({ settingKey: 'convenience.fee.flat', settingValue: '120.00', dataType: 'NUMBER', description: 'Fee', isEncrypted: false, updatedAt: '2026-11-15T00:00:00Z' });
    });

    it('should fetch audit logs and commissions', () => {
      const service = TestBed.inject(AdminManagementService);

      service.listAuditLogs({ action: 'UPDATE_SYSTEM_SETTING' }).subscribe((page) => expect(page.content.length).toBe(1));
      const req1 = httpTesting.expectOne((r) => r.url === '/api/v1/admin/audit-logs');
      req1.flush({ content: [{ id: 1, action: 'UPDATE_SYSTEM_SETTING', entityName: 'SystemSetting', entityId: 'convenience.fee.flat', createdAt: '2026-11-15T00:00:00Z' }], totalElements: 1, totalPages: 1, size: 20, number: 0 });

      service.listCommissions().subscribe((page) => expect(page.content.length).toBe(1));
      const req2 = httpTesting.expectOne((r) => r.url === '/api/v1/admin/finance/commissions');
      req2.flush({ content: [{ commissionId: 1, bookingReference: 'IR-BK-1', businessId: 2, partnerName: 'Island Scooters', grossRentalAmount: 1000, commissionRate: 10, commissionAmount: 100, partnerPayoutAmount: 900, convenienceFee: 99, status: 'ACCRUED', createdAt: '2026-11-15T00:00:00Z' }], totalElements: 1, totalPages: 1, size: 15, number: 0 });

      service.getPartnerCommissionSummaries().subscribe((sums) => expect(sums.length).toBe(1));
      const req3 = httpTesting.expectOne('/api/v1/admin/finance/commissions/partner-summary');
      req3.flush([{ businessId: 2, businessTradeName: 'Island Scooters', totalBookings: 1, totalGrossRevenue: 1000, totalCommission: 100, totalPartnerPayout: 900, currentReceivable: 900 }]);
    });
  });

  describe('Components Initialization and Rendering', () => {
    it('AdminDashboardComponent should load and render metrics', () => {
      const fixture = TestBed.createComponent(AdminDashboardComponent);
      fixture.detectChanges();

      const req = httpTesting.expectOne('/api/v1/admin/dashboard/metrics');
      req.flush({
        customerMetrics: { totalCustomers: 10, activeCustomers: 9, suspendedCustomers: 1, newCustomersLast30Days: 5 },
        partnerMetrics: { totalPartners: 4, approvedPartners: 3, pendingVerification: 1, suspendedPartners: 0, rejectedPartners: 0 },
        vehicleMetrics: { totalVehicles: 15, activeVehicles: 12, pendingModeration: 2, pausedVehicles: 1 },
        bookingMetrics: { totalBookings: 25, pendingApproval: 2, activeTrips: 8, completedBookings: 14, cancelledBookings: 1 },
        financialMetrics: { totalRentalRevenue: 50000, grossSecurityDepositsHeld: 10000, platformCommissionsEarned: 5000, convenienceFeesCollected: 1250, refundedAmount: 0 },
        categoryDistribution: [{ label: 'Scooter', count: 10, percentage: 66.7 }],
        verificationStatusDistribution: [{ label: 'APPROVED', count: 3, percentage: 75 }],
        popularPickupLocations: [{ label: 'Port Blair Airport Hub', count: 18, percentage: 72 }],
        bookingTrendsLast7Days: [{ periodLabel: '2026-11-15', count: 4, amount: 8000 }],
        generatedAt: '2026-11-15T18:00:00Z',
      });
      fixture.detectChanges();

      expect(fixture.componentInstance.metrics()?.bookingMetrics.activeTrips).toBe(8);
      const text = fixture.nativeElement.textContent;
      expect(text).toContain('Marketplace Governance & Platform Overview');
      expect(text).toContain('50,000.00');
    });

    it('AdminCustomersComponent should load and filter customers', () => {
      const fixture = TestBed.createComponent(AdminCustomersComponent);
      fixture.detectChanges();

      const req = httpTesting.expectOne((r) => r.url === '/api/v1/admin/customers');
      req.flush({
        content: [
          {
            userId: 1,
            publicId: 'usr_1',
            firstName: 'Priya',
            lastName: 'Nair',
            email: 'priya@example.com',
            phone: '+919876543210',
            status: 'ACTIVE',
            isEmailVerified: true,
            isPhoneVerified: true,
            createdAt: '2026-11-01T00:00:00Z',
            totalBookings: 3,
            totalSpent: 6200,
          },
        ],
        totalElements: 1,
        totalPages: 1,
        size: 15,
        number: 0,
      });
      fixture.detectChanges();

      expect(fixture.componentInstance.customers().length).toBe(1);
      expect(fixture.nativeElement.textContent).toContain('Priya Nair');
    });

    it('AdminPartnersComponent should load and render partners', () => {
      const fixture = TestBed.createComponent(AdminPartnersComponent);
      fixture.detectChanges();

      const req = httpTesting.expectOne((r) => r.url === '/api/v1/admin/partners/paginated');
      req.flush({
        content: [
          {
            businessId: 10,
            publicId: 'bus_10',
            businessName: 'Havelock Wheels Pvt Ltd',
            tradeName: 'Havelock Wheels',
            businessType: 'PRIVATE_LIMITED',
            ownerEmail: 'partner@havelock.in',
            ownerPhone: '+919700000000',
            islandName: 'Swaraj Dweep (Havelock)',
            hubLocation: 'Havelock Jetty Hub',
            verificationStatus: 'UNDER_REVIEW',
            totalVehicles: 5,
            activeBookings: 2,
          },
        ],
        totalElements: 1,
        totalPages: 1,
        size: 15,
        number: 0,
      });
      fixture.detectChanges();

      expect(fixture.componentInstance.partners().length).toBe(1);
      expect(fixture.nativeElement.textContent).toContain('Havelock Wheels');
    });

    it('AdminSupportComponent should load tickets', () => {
      const fixture = TestBed.createComponent(AdminSupportComponent);
      fixture.detectChanges();

      const req = httpTesting.expectOne((r) => r.url === '/api/v1/admin/support/tickets');
      req.flush({
        content: [
          {
            ticketId: 1,
            publicId: 'tkt_01',
            ticketNumber: 'TKT-001',
            title: 'Ferry delayed morning pickup',
            category: 'BOOKING',
            priority: 'HIGH',
            status: 'OPEN',
            userFullName: 'Arjun Das',
            userEmail: 'arjun@gmail.com',
            createdAt: '2026-11-15T00:00:00Z',
          },
        ],
        totalElements: 1,
        totalPages: 1,
        size: 15,
        number: 0,
      });
      fixture.detectChanges();

      expect(fixture.componentInstance.tickets().length).toBe(1);
      expect(fixture.nativeElement.textContent).toContain('TKT-001');
    });

    it('AdminSettingsComponent should load settings', () => {
      const fixture = TestBed.createComponent(AdminSettingsComponent);
      fixture.detectChanges();

      const req = httpTesting.expectOne('/api/v1/admin/settings');
      req.flush([
        {
          settingKey: 'platform.display.name',
          settingValue: 'IslandRide Andaman Rentals',
          dataType: 'STRING',
          description: 'Platform Brand Name',
          isEncrypted: false,
          updatedAt: '2026-11-15T00:00:00Z',
        },
      ]);
      fixture.detectChanges();

      expect(fixture.componentInstance.settings().length).toBe(1);
      expect(fixture.nativeElement.textContent).toContain('platform.display.name');
    });

    it('AdminAuditComponent should load audit logs', () => {
      const fixture = TestBed.createComponent(AdminAuditComponent);
      fixture.detectChanges();

      const req = httpTesting.expectOne((r) => r.url === '/api/v1/admin/audit-logs');
      req.flush({
        content: [
          {
            id: 1,
            action: 'VERIFY_BUSINESS',
            entityName: 'Business',
            entityId: 'bus_10',
            userEmail: 'opsadmin@islandride.in',
            createdAt: '2026-11-15T00:00:00Z',
          },
        ],
        totalElements: 1,
        totalPages: 1,
        size: 20,
        number: 0,
      });
      fixture.detectChanges();

      expect(fixture.componentInstance.logs().length).toBe(1);
      expect(fixture.nativeElement.textContent).toContain('VERIFY_BUSINESS');
    });

    it('AdminCommissionsComponent should load ledger and partner summaries', () => {
      const fixture = TestBed.createComponent(AdminCommissionsComponent);
      fixture.detectChanges();

      const reqSummary = httpTesting.expectOne('/api/v1/admin/finance/commissions/partner-summary');
      reqSummary.flush([
        {
          businessId: 1,
          businessTradeName: 'Neil Island Scooters',
          totalBookings: 5,
          totalGrossRevenue: 15000,
          totalCommission: 1500,
          totalPartnerPayout: 13500,
          currentReceivable: 13500,
        },
      ]);

      const reqLedger = httpTesting.expectOne((r) => r.url === '/api/v1/admin/finance/commissions');
      reqLedger.flush({
        content: [
          {
            commissionId: 1,
            bookingReference: 'IR-BK-202611-001',
            businessId: 1,
            partnerName: 'Neil Island Scooters',
            grossRentalAmount: 3000,
            commissionRate: 10,
            commissionAmount: 300,
            partnerPayoutAmount: 2700,
            convenienceFee: 99,
            status: 'ACCRUED',
            createdAt: '2026-11-15T00:00:00Z',
          },
        ],
        totalElements: 1,
        totalPages: 1,
        size: 15,
        number: 0,
      });
      fixture.detectChanges();

      expect(fixture.componentInstance.partnerSummaries().length).toBe(1);
      expect(fixture.componentInstance.commissions().length).toBe(1);
      expect(fixture.nativeElement.textContent).toContain('Neil Island Scooters');
    });
  });
});

