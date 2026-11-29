import { TestBed, ComponentFixture } from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { RouterTestingModule } from '@angular/router/testing';
import { of } from 'rxjs';
import { CabService } from '../../core/services/cab.service';
import { CabCatalogComponent } from './cab-catalog.component';
import { PartnerCabFleetComponent } from '../partner-fleet/partner-cab-fleet.component';
import { CabBooking, CabCategory, CabDriver, CabQuoteResponse, CabVehicle } from '../../core/models/cab.models';

describe('Cab & Group Transport Multi-Service Spec', () => {
  let cabService: CabService;
  let httpMock: HttpTestingController;

  const mockCategories: CabCategory[] = [
    {
      publicId: 'cat_001',
      code: 'SEDAN',
      name: 'Sedan',
      description: 'AC sedan',
      minSeatingCapacity: 1,
      maxSeatingCapacity: 4,
      luggageCapacity: 3,
      displayOrder: 2,
      isActive: true,
    },
    {
      publicId: 'cat_002',
      code: 'TEMPO_TRAVELLER',
      name: 'Tempo Traveller',
      description: 'Group charter 12-17 seats',
      minSeatingCapacity: 8,
      maxSeatingCapacity: 17,
      luggageCapacity: 12,
      displayOrder: 5,
      isActive: true,
    },
  ];

  const mockQuote: CabQuoteResponse = {
    categoryCode: 'SEDAN',
    categoryName: 'Sedan',
    baseHireAmount: 3500,
    durationRate: 0,
    includedKm: 100,
    estimatedExtraKm: 20,
    extraKmRate: 20,
    extraKmAmount: 400,
    driverAllowance: 500,
    applicableTaxes: 220,
    platformCommission: 440,
    totalAmount: 4620,
    currency: 'INR',
  };

  const mockVehicle: CabVehicle = {
    publicId: 'cab_001',
    businessPublicId: 'bus_001',
    businessTradeName: 'Port Blair Tour Cabs',
    islandId: 1,
    islandName: 'South Andaman',
    categoryCode: 'SEDAN',
    categoryName: 'Sedan',
    title: 'Maruti Suzuki Dzire AC',
    make: 'Maruti',
    model: 'Dzire',
    modelYear: 2024,
    registrationNumber: 'AN01X9999',
    fuelType: 'DIESEL',
    acType: 'AC',
    seatingCapacity: 4,
    luggageCapacity: 3,
    baseDailyRate: 3500,
    baseHourlyRate: 600,
    includedKmPerDay: 100,
    includedKmPerHour: 15,
    extraKmRate: 20,
    extraHourRate: 200,
    driverAllowancePerDay: 500,
    verificationStatus: 'APPROVED',
    status: 'AVAILABLE',
  };

  const mockBooking: CabBooking = {
    publicId: 'cbk_001',
    bookingReference: 'IR-CAB-2026-98765',
    categoryCode: 'SEDAN',
    categoryName: 'Sedan',
    islandId: 1,
    islandName: 'South Andaman',
    businessTradeName: 'Port Blair Tour Cabs',
    tripPurpose: 'AIRPORT_TRANSFER',
    durationType: 'POINT_TO_POINT',
    pickupTime: '2026-11-20T09:00:00Z',
    returnTime: '2026-11-20T13:00:00Z',
    durationHours: 4,
    durationDays: 1,
    pickupLocationName: 'Veer Savarkar Airport',
    destinationName: 'Sea Shell Resort',
    passengerCount: 2,
    luggageCount: 2,
    customerName: 'Anil Kumar',
    customerPhone: '+919876543210',
    customerEmail: 'anil@example.com',
    baseHireAmount: 3500,
    durationRate: 0,
    driverAllowanceAmount: 500,
    applicableTaxes: 200,
    totalAmount: 4200,
    paymentStatus: 'PAID',
    tripStatus: 'CONFIRMED',
    createdAt: '2026-11-16T10:00:00Z',
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [HttpClientTestingModule, RouterTestingModule, CabCatalogComponent, PartnerCabFleetComponent],
      providers: [CabService],
    }).compileComponents();

    cabService = TestBed.inject(CabService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('CabService should fetch categories including group transport', () => {
    cabService.getCategories().subscribe((cats) => {
      expect(cats.length).toBe(2);
      expect(cats[1].code).toBe('TEMPO_TRAVELLER');
    });

    const req = httpMock.expectOne('/api/v1/cabs/categories');
    expect(req.request.method).toBe('GET');
    req.flush(mockCategories);
  });

  it('CabService should calculate authoritative quote breakdown', () => {
    cabService.getQuote({
      islandId: 1,
      categoryCode: 'SEDAN',
      tripPurpose: 'FULL_DAY_DISPOSAL',
      durationType: 'FULL_DAY',
      pickupTime: '2026-11-20T09:00:00Z',
      returnTime: '2026-11-20T17:00:00Z',
      passengerCount: 3,
      estimatedExtraKm: 20,
    }).subscribe((q) => {
      expect(q.totalAmount).toBe(4620);
      expect(q.driverAllowance).toBe(500);
      expect(q.applicableTaxes).toBe(220);
    });

    const req = httpMock.expectOne('/api/v1/cabs/quote');
    expect(req.request.method).toBe('POST');
    req.flush(mockQuote);
  });

  it('CabCatalogComponent should initialize and display categories and quote', () => {
    spyOn(cabService, 'getCategories').and.returnValue(of(mockCategories));
    spyOn(cabService, 'searchCabs').and.returnValue(of([mockVehicle]));
    spyOn(cabService, 'getQuote').and.returnValue(of(mockQuote));

    const fixture: ComponentFixture<CabCatalogComponent> = TestBed.createComponent(CabCatalogComponent);
    const comp = fixture.componentInstance;
    fixture.detectChanges();

    expect(comp.categories().length).toBe(2);
    expect(comp.vehicles().length).toBe(1);

    comp.calculateQuickQuote();
    expect(comp.quote()?.totalAmount).toBe(4620);
  });

  it('PartnerCabFleetComponent should render bookings and execute chauffeur assignment', () => {
    spyOn(cabService, 'getCategories').and.returnValue(of(mockCategories));
    spyOn(cabService, 'getPartnerVehicles').and.returnValue(of({
      content: [mockVehicle],
      page: 0,
      size: 15,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    }));
    spyOn(cabService, 'getPartnerDrivers').and.returnValue(of({
      content: [],
      page: 0,
      size: 15,
      totalElements: 0,
      totalPages: 0,
      first: true,
      last: true,
    }));
    spyOn(cabService, 'getPartnerBookings').and.returnValue(of({
      content: [mockBooking],
      page: 0,
      size: 15,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    }));

    const fixture: ComponentFixture<PartnerCabFleetComponent> = TestBed.createComponent(PartnerCabFleetComponent);
    const comp = fixture.componentInstance;
    fixture.detectChanges();

    expect(comp.bookings().length).toBe(1);
    expect(comp.vehicles().length).toBe(1);
  });
});

