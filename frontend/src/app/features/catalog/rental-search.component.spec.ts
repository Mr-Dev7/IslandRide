import { TestBed, ComponentFixture } from '@angular/core/testing';
import { HttpClientTestingModule } from '@angular/common/http/testing';
import { RouterTestingModule } from '@angular/router/testing';
import { of } from 'rxjs';
import { RentalSearchComponent } from './rental-search.component';
import { CatalogService } from '../../core/services/catalog.service';
import { ShopService } from '../../core/services/shop.service';
import { AuthService } from '../../core/services/auth.service';
import { BookingService } from '../../core/services/booking.service';
import { BookingStateService } from '../../core/services/booking-state.service';
import { IslandDto, VehicleCategoryDto, PublicVehicleSummaryDto } from '../../core/models/vehicle.models';
import { PublicShopSummaryDto } from '../../core/models/shop.models';

describe('RentalSearchComponent Spec (Step-by-Step Vehicle Rental Search)', () => {
  let fixture: ComponentFixture<RentalSearchComponent>;
  let comp: RentalSearchComponent;
  let catalogServiceSpy: jasmine.SpyObj<CatalogService>;
  let shopServiceSpy: jasmine.SpyObj<ShopService>;

  const mockIslands: IslandDto[] = [
    { id: 1, name: 'Port Blair', code: 'PORT_BLAIR', displayAlias: 'South Andaman', description: 'Capital hub', displayOrder: 1, active: true },
    { id: 2, name: 'Havelock', code: 'HAVELOCK', displayAlias: 'Swaraj Dweep', description: 'Famous beaches', displayOrder: 2, active: true },
  ];

  const mockCategories: VehicleCategoryDto[] = [
    { id: 1, name: 'Scooter', code: 'SCOOTER', slug: 'scooter', vehicleType: 'TWO_WHEELER', description: null, iconRef: null, applicableAttributes: [], active: true, displayOrder: 1 },
    { id: 2, name: 'Compact SUV', code: 'SUV_4S', slug: 'suv-4s', vehicleType: 'FOUR_WHEELER', description: null, iconRef: null, applicableAttributes: [], active: true, displayOrder: 2 },
  ];

  const mockVehicle: PublicVehicleSummaryDto = {
    publicId: 'veh_thar_001',
    title: 'Mahindra Thar 4x4 Hard Top',
    make: 'Mahindra',
    model: 'Thar',
    modelYear: 2024,
    categoryId: 2,
    categoryName: 'Compact SUV',
    categoryCode: 'SUV_4S',
    categorySlug: 'suv-4s',
    vehicleType: 'FOUR_WHEELER',
    islandId: 2,
    islandName: 'Havelock',
    islandDisplayAlias: 'Swaraj Dweep',
    islandCode: 'HAVELOCK',
    pickupLocation: { id: 1, publicId: 'loc_1', islandId: 2, islandName: 'Havelock', islandCode: 'HAVELOCK', name: 'Govind Nagar Hub', code: 'HUB1', address: 'Beach 3', latitude: null, longitude: null, contactPhone: null, active: true },
    returnLocation: null,
    allowDifferentReturnSameIsland: false,
    transmissionType: 'AUTOMATIC',
    fuelType: 'DIESEL',
    seatingCapacity: 4,
    vehicleCondition: 'EXCELLENT',
    dailyRate: 3500,
    securityDeposit: 5000,
    currency: 'INR',
    bookingMode: 'INSTANT',
    partnerPublicId: 'biz_havelock_001',
    partnerTradeName: 'Ocean Breeze Rentals',
    verifiedPartner: true,
    primaryImageUrl: '/assets/images/thar.jpg',
    features: ['4x4', 'Bluetooth', 'AC'],
  };

  const mockShop: PublicShopSummaryDto = {
    id: 1,
    publicId: 'biz_havelock_001',
    legalName: 'Ocean Breeze Rentals Pvt Ltd',
    tradeName: 'Ocean Breeze Rentals',
    islandId: 2,
    islandName: 'Swaraj Dweep',
    address: 'Govind Nagar, Havelock',
    contactPhone: '+919876543210',
    contactEmail: 'contact@oceanbreeze.test',
    description: 'Premier self-drive car and scooter provider in Havelock.',
    logoUrl: undefined,
    bannerImageUrl: undefined,
    vehicleCount: 12,
    minDailyRate: 500,
    vehicleCategories: ['Scooter', 'Motorcycle'],
    services: ['RENTAL'],
  };

  beforeEach(async () => {
    catalogServiceSpy = jasmine.createSpyObj('CatalogService', ['getIslands', 'getCategories', 'searchVehicles']);
    shopServiceSpy = jasmine.createSpyObj('ShopService', ['listShops']);

    catalogServiceSpy.getIslands.and.returnValue(of(mockIslands));
    catalogServiceSpy.getCategories.and.returnValue(of(mockCategories));
    catalogServiceSpy.searchVehicles.and.returnValue(of({
      content: [mockVehicle],
      page: 0,
      size: 12,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    }));
    shopServiceSpy.listShops.and.returnValue(of({
      content: [mockShop],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    }));

    const authServiceSpy = jasmine.createSpyObj('AuthService', ['isAuthenticated']);
    const bookingServiceSpy = jasmine.createSpyObj('BookingService', ['acquireHold']);
    const bookingStateServiceSpy = jasmine.createSpyObj('BookingStateService', [
      'getPendingBooking',
      'savePendingBooking',
      'clearPendingBooking',
      'hasPendingBooking',
    ]);
    authServiceSpy.isAuthenticated.and.returnValue(false);
    bookingStateServiceSpy.getPendingBooking.and.returnValue(null);
    bookingStateServiceSpy.hasPendingBooking.and.returnValue(false);

    await TestBed.configureTestingModule({
      imports: [HttpClientTestingModule, RouterTestingModule, RentalSearchComponent],
      providers: [
        { provide: CatalogService, useValue: catalogServiceSpy },
        { provide: ShopService, useValue: shopServiceSpy },
        { provide: AuthService, useValue: authServiceSpy },
        { provide: BookingService, useValue: bookingServiceSpy },
        { provide: BookingStateService, useValue: bookingStateServiceSpy },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(RentalSearchComponent);
    comp = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should initialize on Step 1 with active islands loaded', () => {
    expect(comp).toBeTruthy();
    expect(comp.currentStep()).toBe(1);
    expect(comp.islands().length).toBe(2);
    expect(comp.selectedIslandId()).toBe(1);
  });

  it('should navigate from Step 1 to Step 2 when island is selected', () => {
    comp.selectIsland(2);
    comp.nextFromIsland();
    expect(comp.currentStep()).toBe(2);
  });

  it('should automatically compute duration info between pickup and return dates', () => {
    comp.currentStep.set(2);
    comp.pickupDateLocal = '2026-12-01T10:00';
    comp.returnDateLocal = '2026-12-03T14:00'; // 52 hours = 2 days, 4 hours

    const dur = comp.durationInfo();
    expect(dur).not.toBeNull();
    expect(dur?.hours).toBe(52);
    expect(dur?.days).toBe(2);
    expect(dur?.remHours).toBe(4);
    expect(dur?.billableDays).toBe(3);
  });

  it('should allow selecting vehicle seater category and execute backend search', () => {
    comp.currentStep.set(3);
    comp.selectIsland(2);
    comp.selectSeater('FOUR_SEATER');

    comp.executeRentalSearch();

    expect(comp.currentStep()).toBe(4);
    expect(catalogServiceSpy.searchVehicles).toHaveBeenCalled();
    expect(shopServiceSpy.listShops).toHaveBeenCalledWith(2, undefined, 0, 10);
    expect(comp.matchingVehicles().length).toBe(1);
    expect(comp.matchingVehicles()[0].title).toBe('Mahindra Thar 4x4 Hard Top');
    expect(comp.islandShops().length).toBe(1);
    expect(comp.islandShops()[0].tradeName).toBe('Ocean Breeze Rentals');
  });
});
