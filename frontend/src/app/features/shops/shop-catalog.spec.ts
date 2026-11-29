import { TestBed, ComponentFixture } from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { RouterTestingModule } from '@angular/router/testing';
import { of } from 'rxjs';
import { ShopService } from '../../core/services/shop.service';
import { CatalogService } from '../../core/services/catalog.service';
import { AuthService } from '../../core/services/auth.service';
import { OnboardingService } from '../../core/services/onboarding.service';
import { DynamicRegistrationFormDto } from '../../core/models/onboarding.models';
import { ShopDirectoryComponent } from './shop-directory.component';
import { ShopProfileComponent } from './shop-profile.component';
import { BecomePartnerComponent } from '../partner/become-partner.component';
import { PageResponse, PublicVehicleSummaryDto } from '../../core/models/vehicle.models';
import { PublicShopDetailDto, PublicShopSummaryDto } from '../../core/models/shop.models';

describe('Phase 15 Shop-First Marketplace & Tourism Expansion Spec', () => {
  let shopService: ShopService;
  let httpMock: HttpTestingController;

  const mockShopSummary: PublicShopSummaryDto = {
    id: 1,
    publicId: 'bus_havelock_001',
    legalName: 'Havelock Island Rentals Pvt Ltd',
    tradeName: 'Ocean Breeze Rentals',
    islandId: 2,
    islandName: 'Swaraj Dweep (Havelock)',
    address: 'Beach Road No. 3, Govind Nagar, Havelock',
    contactPhone: '+919876543210',
    contactEmail: 'contact@oceanbreeze.test',
    description: 'Premier scooter and bike rental provider in Havelock.',
    logoUrl: undefined,
    bannerImageUrl: undefined,
    vehicleCount: 5,
    minDailyRate: 500,
    vehicleCategories: ['Scooter', 'Motorcycle'],
    services: ['RENTAL'],
  };

  const mockShopDetail: PublicShopDetailDto = {
    ...mockShopSummary,
    availableCategories: [
      { id: 1, code: 'SCOOTER', name: 'Scooters', vehicleType: 'TWO_WHEELER', vehicleCount: 3, minDailyRate: 500 },
      { id: 2, code: 'BIKE', name: 'Motorcycles', vehicleType: 'TWO_WHEELER', vehicleCount: 2, minDailyRate: 800 },
    ],
    operatingHubs: [
      {
        location: {
          id: 1,
          publicId: 'loc_hvl_jetty',
          islandId: 2,
          islandName: 'Swaraj Dweep',
          islandCode: 'HAVELOCK',
          name: 'Havelock Jetty Hub',
          code: 'HVL_JETTY',
          address: 'Govind Nagar Jetty',
          latitude: 11.98,
          longitude: 92.98,
          contactPhone: '+919876543210',
          active: true,
        },
        primary: true,
        pickupAvailable: true,
        returnAvailable: true,
      },
    ],
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [
        HttpClientTestingModule,
        RouterTestingModule,
        ShopDirectoryComponent,
        ShopProfileComponent,
        BecomePartnerComponent,
      ],
      providers: [
        ShopService,
        {
          provide: CatalogService,
          useValue: {
            getIslands: () =>
              of([
                { id: 1, code: 'PORT_BLAIR', name: 'Port Blair', active: true, displayOrder: 1 },
                { id: 2, code: 'HAVELOCK', name: 'Havelock Island', active: true, displayOrder: 2 },
              ]),
            getCategories: () =>
              of([
                { id: 1, code: 'SCOOTER', name: 'Scooter', vehicleType: 'TWO_WHEELER', active: true },
              ]),
          },
        },
        {
          provide: AuthService,
          useValue: {
            isAuthenticated: () => true,
            isPartner: () => false,
            isTourist: () => true,
            currentUser: () => ({ id: 10, email: 'tourist@test.com', firstName: 'John', lastName: 'Doe', roles: ['ROLE_TOURIST'] }),
            applyPartner: () => of({ publicId: 'bus_new_001' }),
            registerPartner: () => of({ publicId: 'bus_new_002' }),
          },
        },
        {
          provide: OnboardingService,
          useValue: {
            getPublishedForm: (st: string = 'RENTAL') =>
              of({
                publicId: 'form_mock_1',
                serviceType: st,
                title: `${st} Registration`,
                version: 1,
                isPublished: true,
                fields: [],
                documentRequirements: [],
              } as DynamicRegistrationFormDto),
            submitApplication: () =>
              of({
                publicId: 'app_001',
                applicationReference: 'APP-202611-0001',
                status: 'SUBMITTED',
              }),
          },
        },
      ],
    });

    shopService = TestBed.inject(ShopService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  describe('ShopService HTTP Integration', () => {
    it('listShops should query /api/v1/shops with islandId and search query params', () => {
      const mockResponse: PageResponse<PublicShopSummaryDto> = {
        content: [mockShopSummary],
        page: 0,
        size: 12,
        totalElements: 1,
        totalPages: 1,
        first: true,
        last: true,
      };

      shopService.listShops(2, 'Ocean').subscribe((res) => {
        expect(res.content.length).toBe(1);
        expect(res.content[0].tradeName).toBe('Ocean Breeze Rentals');
      });

      const req = httpMock.expectOne((r) => r.url === '/api/v1/shops');
      expect(req.request.method).toBe('GET');
      expect(req.request.params.get('islandId')).toBe('2');
      expect(req.request.params.get('search')).toBe('Ocean');
      req.flush(mockResponse);
    });

    it('getShopDetail should query /api/v1/shops/{publicId}', () => {
      shopService.getShopDetail('bus_havelock_001').subscribe((res) => {
        expect(res.publicId).toBe('bus_havelock_001');
        expect(res.operatingHubs.length).toBe(1);
        expect(res.availableCategories.length).toBe(2);
      });

      const req = httpMock.expectOne('/api/v1/shops/bus_havelock_001');
      expect(req.request.method).toBe('GET');
      req.flush(mockShopDetail);
    });

    it('getShopVehicles should query /api/v1/shops/{publicId}/vehicles', () => {
      const mockVehicles: PageResponse<any> = {
        content: [{ publicId: 'veh_001', make: 'Honda', model: 'Activa 6G', dailyRate: 500 }],
        page: 0,
        size: 12,
        totalElements: 1,
        totalPages: 1,
        first: true,
        last: true,
      };

      shopService.getShopVehicles('bus_havelock_001', 1).subscribe((res) => {
        expect(res.content.length).toBe(1);
        expect(res.content[0].make).toBe('Honda');
      });

      const req = httpMock.expectOne((r) => r.url === '/api/v1/shops/bus_havelock_001/vehicles');
      expect(req.request.method).toBe('GET');
      expect(req.request.params.get('categoryId')).toBe('1');
      req.flush(mockVehicles);
    });

    it('getMarketplaceHome should query /api/v1/marketplace/home', () => {
      const mockHome = {
        islands: [],
        serviceCounts: { rentalShops: 10, cabs: 0, buses: 0, guides: 0, events: 0 },
        featuredShops: [mockShopSummary],
        featuredVehicles: [],
      };

      shopService.getMarketplaceHome().subscribe((res) => {
        expect(res.serviceCounts.rentalShops).toBe(10);
        expect(res.featuredShops.length).toBe(1);
      });

      const req = httpMock.expectOne('/api/v1/marketplace/home');
      expect(req.request.method).toBe('GET');
      req.flush(mockHome);
    });
  });

  describe('ShopDirectoryComponent', () => {
    it('should create and render directory layout', () => {
      const fixture: ComponentFixture<ShopDirectoryComponent> = TestBed.createComponent(ShopDirectoryComponent);
      fixture.detectChanges();

      const req = httpMock.expectOne((r) => r.url === '/api/v1/shops');
      req.flush({
        content: [mockShopSummary],
        page: 0,
        size: 12,
        totalElements: 1,
        totalPages: 1,
        first: true,
        last: true,
      });

      fixture.detectChanges();
      expect(fixture.componentInstance).toBeTruthy();
      expect(fixture.componentInstance.shops().length).toBe(1);

      const compiled = fixture.nativeElement as HTMLElement;
      expect(compiled.querySelector('h1')?.textContent).toContain('Verified Island Rental Shops');
      expect(compiled.querySelector('.shop-name')?.textContent).toContain('Ocean Breeze Rentals');
    });
  });

  describe('BecomePartnerComponent', () => {
    it('should allow switching between multi-service tracks', () => {
      const fixture: ComponentFixture<BecomePartnerComponent> = TestBed.createComponent(BecomePartnerComponent);
      fixture.detectChanges();

      const comp = fixture.componentInstance;
      expect(comp.selectedService).toBe('RENTAL');

      comp.selectService('CAB');
      expect(comp.selectedService).toBe('CAB');

      comp.selectService('GUIDE');
      expect(comp.selectedService).toBe('GUIDE');
    });

    it('should submit partner application for authenticated user', () => {
      const fixture: ComponentFixture<BecomePartnerComponent> = TestBed.createComponent(BecomePartnerComponent);
      fixture.detectChanges();

      const comp = fixture.componentInstance;
      comp.tradeName = 'Bay Cabs';
      comp.legalName = 'Bay Cabs Port Blair';
      comp.phone = '+919434281234';
      comp.selectedService = 'CAB';

      comp.submitApplication();

      expect(comp.successMessage()).toContain('APP-202611-0001');
    });
  });
});
