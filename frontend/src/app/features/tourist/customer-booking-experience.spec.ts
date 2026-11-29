import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { ActivatedRoute, provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { signal } from '@angular/core';

import { TouristBookingsComponent } from './bookings/tourist-bookings.component';
import { TouristBookingDetailComponent } from './bookings/tourist-booking-detail.component';
import { TouristNotificationsComponent } from './notifications/tourist-notifications.component';
import { TouristLayoutComponent } from '../../layouts/tourist-layout/tourist-layout.component';
import { BookingService } from '../../core/services/booking.service';
import { AuthService } from '../../core/services/auth.service';
import { RazorpayLoaderService } from '../../core/services/razorpay-loader.service';
import {
  BookingDetailDto,
  BookingExtensionDto,
  BookingPage,
  BookingSummaryDto,
  ExtensionPreviewDto,
  TouristNotificationDto,
} from '../../core/models/booking.models';

describe('Phase 10 — Customer Booking Experience & Rental Operations', () => {
  let bookingServiceSpy: jasmine.SpyObj<BookingService>;
  let authServiceSpy: jasmine.SpyObj<AuthService>;
  let razorpayLoaderSpy: jasmine.SpyObj<RazorpayLoaderService>;

  const mockBookingSummary: BookingSummaryDto = {
    publicId: 'bkg_summary_123',
    bookingReference: 'IR-2026-BKG123',
    vehiclePublicId: 'veh_test_1',
    vehicleTitle: 'Honda Activa 6G - Port Blair',
    businessPublicId: 'biz_havelock',
    partnerTradeName: 'Havelock Adventures Fleet',
    customerName: 'Tourist User',
    customerEmail: 'tourist@islandride.test',
    pickupLocationName: 'Port Blair Jetty',
    returnLocationName: 'Port Blair Jetty',
    startTime: '2026-12-01T09:00:00Z',
    endTime: '2026-12-03T18:00:00Z',
    totalDays: 3,
    bookingMode: 'INSTANT',
    paymentMode: 'FULL',
    status: 'CONFIRMED',
    paymentSummaryStatus: 'PAID_IN_FULL',
    overbookingExceptionStatus: 'NONE',
    currency: 'INR',
    totalPayableAmount: 2124,
    advancePaidAmount: 2124,
    pickupBalanceDue: 0,
    securityDepositAmount: 1500,
    depositCollectionMethod: 'AT_PICKUP',
    approvalExpiresAt: null,
    paymentDeadlineAt: null,
    createdAt: '2026-11-15T10:00:00Z',
  };

  const mockBookingDetail: BookingDetailDto = {
    summary: mockBookingSummary,
    customerDlNumber: 'DL-AN-2026-000123',
    customerEmergencyContact: '+919876543210',
    dlConfirmed: true,
    dailyRate: 600,
    hourlyRate: 50,
    baseRentalAmount: 1800,
    seasonalMultiplier: 1.0,
    seasonalAdjustmentAmount: 0,
    discountAmount: 0,
    surchargeAmount: 0,
    cleaningFee: 0,
    deliveryFee: 0,
    taxAmount: 324,
    gstPercentage: 18,
    commissionRateSnapshot: 4.0,
    advancePercentageApplied: 100,
    onlineAmountDueNow: 2124,
    turnaroundBufferMinutes: 60,
    pricingSnapshotJson: null,
    cancellationPolicySnapshotJson: null,
    approvedAt: null,
    cancelledAt: null,
    cancelledByRole: null,
    cancellationReason: null,
    disruptionExceptionType: null,
    completedAt: null,
    noShowAt: null,
    noShowEvidenceNotes: null,
    noShowEvidenceRef: null,
    securityDeposit: {
      publicId: 'dep_1',
      expectedAmount: 1500,
      collectedAmount: 1500,
      forfeitedAmount: 0,
      refundedAmount: 0,
      currency: 'INR',
      status: 'COLLECTED',
      collectionMethod: 'AT_PICKUP',
      inspectionStatus: 'PENDING',
      inspectionDeadlineAt: null,
      paymentChannel: 'CASH',
      receiptReference: null,
      collectedAt: '2026-12-01T09:15:00Z',
      releasedAt: null,
      notes: null,
    },
    commission: null,
    payments: [],
    refunds: [],
    offlineCollections: [],
    inspections: [],
    statusHistory: [],
    modifications: [],
  };

  const mockExtensions: BookingExtensionDto[] = [
    {
      publicId: 'ext_1',
      bookingPublicId: 'bkg_summary_123',
      requestedEndTime: '2026-12-04T00:00:00Z',
      originalEndTime: '2026-12-03T18:00:00Z',
      additionalHours: 6,
      additionalPrice: 354,
      status: 'PENDING',
      notes: 'Extended sightseeing in Havelock',
      rejectionReason: null,
      createdByUserId: 101,
      decidedByUserId: null,
      decidedAt: null,
      createdAt: '2026-11-15T12:00:00Z',
    },
  ];

  const mockNotifications: TouristNotificationDto[] = [
    {
      publicId: 'notif_1',
      title: 'Booking Confirmed: IR-2026-BKG123',
      body: 'Your reservation for Honda Activa 6G has been confirmed.',
      category: 'BOOKING_CONFIRMATION',
      referenceId: 'bkg_summary_123',
      targetUrl: '/tourist/bookings/bkg_summary_123',
      isRead: false,
      readAt: null,
      createdAt: '2026-11-15T10:05:00Z',
    },
    {
      publicId: 'notif_2',
      title: 'Rental Started: IR-2026-BKG123',
      body: 'Vehicle pickup handover completed. Drive safely!',
      category: 'RENTAL_START',
      referenceId: 'bkg_summary_123',
      targetUrl: '/tourist/bookings/bkg_summary_123',
      isRead: true,
      readAt: '2026-11-15T11:00:00Z',
      createdAt: '2026-11-15T10:30:00Z',
    },
  ];

  beforeEach(() => {
    bookingServiceSpy = jasmine.createSpyObj<BookingService>('BookingService', [
      'listMyBookings',
      'getMyBooking',
      'listExtensions',
      'previewExtension',
      'requestExtension',
      'previewCancellation',
      'cancelBooking',
      'getMyNotifications',
      'getUnreadNotificationCount',
      'markNotificationAsRead',
      'markAllNotificationsAsRead',
    ]);

    authServiceSpy = jasmine.createSpyObj<AuthService>('AuthService', ['logout'], {
      currentUser: signal({
        publicId: 'usr_101',
        email: 'tourist@islandride.test',
        firstName: 'Tourist',
        lastName: 'Tester',
        status: 'ACTIVE',
        roles: ['ROLE_TOURIST'] as any,
      }),
    });

    razorpayLoaderSpy = jasmine.createSpyObj<RazorpayLoaderService>('RazorpayLoaderService', ['load']);
  });

  describe('1. TouristBookingsComponent — Status Tabs and List Experience', () => {
    let component: TouristBookingsComponent;
    let fixture: ComponentFixture<TouristBookingsComponent>;

    beforeEach(async () => {
      const mockPage: BookingPage = {
        content: [mockBookingSummary],
        totalElements: 1,
        totalPages: 1,
        size: 10,
        page: 0,
        first: true,
        last: true,
      };
      bookingServiceSpy.listMyBookings.and.returnValue(of(mockPage));

      await TestBed.configureTestingModule({
        imports: [TouristBookingsComponent],
        providers: [
          provideRouter([]),
          { provide: BookingService, useValue: bookingServiceSpy },
        ],
      }).compileComponents();

      fixture = TestBed.createComponent(TouristBookingsComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();
    });

    it('should initialize and load all bookings', () => {
      expect(component).toBeTruthy();
      expect(bookingServiceSpy.listMyBookings).toHaveBeenCalledWith(0, 20, 'ALL');
      expect(component.bookings().length).toBe(1);
      expect(component.bookings()[0].bookingReference).toBe('IR-2026-BKG123');
    });

    it('should filter by status group tabs (Upcoming, Active, Completed, Cancelled)', () => {
      component.setTab('UPCOMING');
      expect(component.activeTab()).toBe('UPCOMING');
      expect(bookingServiceSpy.listMyBookings).toHaveBeenCalledWith(0, 20, 'UPCOMING');

      component.setTab('ACTIVE');
      expect(component.activeTab()).toBe('ACTIVE');
      expect(bookingServiceSpy.listMyBookings).toHaveBeenCalledWith(0, 20, 'ACTIVE');

      component.setTab('ALL');
      expect(component.activeTab()).toBe('ALL');
      expect(bookingServiceSpy.listMyBookings).toHaveBeenCalledWith(0, 20, 'ALL');
    });
  });

  describe('2. TouristBookingDetailComponent — Rental Extension & Lifecycle', () => {
    let component: TouristBookingDetailComponent;
    let fixture: ComponentFixture<TouristBookingDetailComponent>;

    beforeEach(async () => {
      bookingServiceSpy.getMyBooking.and.returnValue(of(mockBookingDetail));
      bookingServiceSpy.listExtensions.and.returnValue(of(mockExtensions));

      await TestBed.configureTestingModule({
        imports: [TouristBookingDetailComponent],
        providers: [
          provideRouter([]),
          {
            provide: ActivatedRoute,
            useValue: {
              snapshot: {
                paramMap: {
                  get: (key: string) => (key === 'publicId' ? 'bkg_summary_123' : null),
                },
              },
            },
          },
          { provide: BookingService, useValue: bookingServiceSpy },
          { provide: AuthService, useValue: authServiceSpy },
          { provide: RazorpayLoaderService, useValue: razorpayLoaderSpy },
        ],
      }).compileComponents();

      fixture = TestBed.createComponent(TouristBookingDetailComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();
    });

    it('should load booking details and extension history', () => {
      expect(component.booking()).toEqual(mockBookingDetail);
      expect(bookingServiceSpy.listExtensions).toHaveBeenCalledWith('bkg_summary_123');
      expect(component.extensions().length).toBe(1);
    });

    it('should open extension modal and preview availability when return time changes', fakeAsync(() => {
      const previewRes: ExtensionPreviewDto = {
        bookingPublicId: 'bkg_summary_123',
        currentEndTime: '2026-12-03T18:00:00Z',
        requestedEndTime: '2026-12-04T00:00:00Z',
        additionalHours: 6,
        additionalPrice: 354,
        available: true,
        conflictReason: null,
      };
      bookingServiceSpy.previewExtension.and.returnValue(of(previewRes));

      component.openExtensionModal(mockBookingDetail);
      expect(component.showExtensionModal()).toBeTrue();

      component.newExtensionEndTime = '2026-12-04T00:00';
      component.onExtensionTimeChange(mockBookingDetail);
      tick();

      expect(bookingServiceSpy.previewExtension).toHaveBeenCalled();
      expect(component.extPreview()?.available).toBeTrue();
      expect(component.extPreview()?.additionalHours).toBe(6);
    }));

    it('should submit rental extension request and refresh history', fakeAsync(() => {
      const previewRes: ExtensionPreviewDto = {
        bookingPublicId: 'bkg_summary_123',
        currentEndTime: '2026-12-03T18:00:00Z',
        requestedEndTime: '2026-12-04T00:00:00Z',
        additionalHours: 6,
        additionalPrice: 354,
        available: true,
        conflictReason: null,
      };
      component.extPreview.set(previewRes);
      component.newExtensionEndTime = '2026-12-04T00:00';
      component.extensionNotes = 'Flight rescheduled to evening';

      bookingServiceSpy.requestExtension.and.returnValue(of(mockExtensions[0]));

      component.submitExtensionRequest(mockBookingDetail);
      tick();

      expect(bookingServiceSpy.requestExtension).toHaveBeenCalledWith(
        'bkg_summary_123',
        new Date('2026-12-04T00:00').toISOString(),
        'Flight rescheduled to evening'
      );
      expect(component.showExtensionModal()).toBeFalse();
    }));
  });

  describe('3. TouristNotificationsComponent — Inbox, Read-Marking & Navigation', () => {
    let component: TouristNotificationsComponent;
    let fixture: ComponentFixture<TouristNotificationsComponent>;
    let router: Router;

    beforeEach(async () => {
      bookingServiceSpy.getMyNotifications.and.returnValue(of(mockNotifications));
      bookingServiceSpy.markNotificationAsRead.and.returnValue(of(mockNotifications[0]));
      bookingServiceSpy.markAllNotificationsAsRead.and.returnValue(of({ markedReadCount: 1 }));

      await TestBed.configureTestingModule({
        imports: [TouristNotificationsComponent],
        providers: [
          provideRouter([]),
          { provide: BookingService, useValue: bookingServiceSpy },
        ],
      }).compileComponents();

      router = TestBed.inject(Router);
      spyOn(router, 'navigate');

      fixture = TestBed.createComponent(TouristNotificationsComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();
    });

    it('should load notifications on init and calculate unread count', () => {
      expect(component.notifications().length).toBe(2);
      expect(component.unreadCount()).toBe(1);
    });

    it('should filter between all notifications and unread-only', () => {
      expect(component.filteredNotifications().length).toBe(2);

      component.setFilter(true);
      expect(component.unreadOnly()).toBeTrue();
      expect(component.filteredNotifications().length).toBe(1);
      expect(component.filteredNotifications()[0].publicId).toBe('notif_1');
    });

    it('should mark single notification as read', () => {
      component.markAsRead(mockNotifications[0]);
      expect(bookingServiceSpy.markNotificationAsRead).toHaveBeenCalledWith('notif_1');
      expect(component.unreadCount()).toBe(0);
    });

    it('should mark all notifications as read', () => {
      component.markAllAsRead();
      expect(bookingServiceSpy.markAllNotificationsAsRead).toHaveBeenCalled();
      expect(component.unreadCount()).toBe(0);
    });

    it('should navigate to booking detail on notification click', () => {
      component.onNotificationClick(mockNotifications[0]);
      expect(router.navigate).toHaveBeenCalledWith(['/tourist/bookings', 'bkg_summary_123']);
    });
  });

  describe('4. TouristLayoutComponent — Unread Alerts Pill', () => {
    let component: TouristLayoutComponent;
    let fixture: ComponentFixture<TouristLayoutComponent>;

    beforeEach(async () => {
      bookingServiceSpy.getUnreadNotificationCount.and.returnValue(of({ unreadCount: 3 }));

      await TestBed.configureTestingModule({
        imports: [TouristLayoutComponent],
        providers: [
          provideRouter([]),
          { provide: BookingService, useValue: bookingServiceSpy },
          { provide: AuthService, useValue: authServiceSpy },
        ],
      }).compileComponents();

      fixture = TestBed.createComponent(TouristLayoutComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();
    });

    it('should fetch unread notification count on init and update badge', () => {
      expect(bookingServiceSpy.getUnreadNotificationCount).toHaveBeenCalled();
      expect(component.unreadCount()).toBe(3);
    });
  });
});

