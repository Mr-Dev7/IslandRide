import { TestBed, ComponentFixture } from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { RouterTestingModule } from '@angular/router/testing';
import { of } from 'rxjs';
import { AdminManagementService } from '../../core/services/admin-management.service';
import { OnboardingService } from '../../core/services/onboarding.service';
import { AdminSubadminsComponent } from './admin-subadmins.component';
import { AdminVerificationComponent } from './admin-verification.component';
import { SubadminUserDto, VerificationCaseDto } from '../../core/models/admin.models';

describe('Admin Subadmin Governance & Verification Spec', () => {
  let adminService: AdminManagementService;
  let httpMock: HttpTestingController;

  const mockSubadmin: SubadminUserDto = {
    id: 10,
    email: 'ops.staff@islandride.in',
    fullName: 'Priya Sharma',
    phone: '+919876543210',
    role: 'ROLE_OPERATIONS_ADMIN',
    isActive: true,
    permissions: ['KYC_DOCUMENT_VERIFICATION', 'VEHICLE_DRIVER_VERIFICATION'],
    createdAt: '2026-11-16T10:00:00Z',
  };

  const mockCase: VerificationCaseDto = {
    publicId: 'cas_test_001',
    businessPublicId: 'bus_001',
    businessLegalName: 'Andaman Travel Fleet Pvt Ltd',
    businessTradeName: 'Island Express',
    targetEntityType: 'VEHICLE',
    targetEntityId: 5,
    targetEntityName: 'Toyota Innova Crysta (AN01T9999)',
    verificationType: 'VEHICLE_COMPLIANCE',
    status: 'PENDING',
    consentGiven: true,
    createdAt: '2026-11-16T10:00:00Z',
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [HttpClientTestingModule, RouterTestingModule, AdminSubadminsComponent, AdminVerificationComponent],
      providers: [
        AdminManagementService,
        {
          provide: OnboardingService,
          useValue: {
            listOnboardingApplications: () => of({ content: [], totalElements: 0, totalPages: 0, size: 20, number: 0 }),
            getOnboardingApplicationAdminDetail: () => of(null),
            reviewApplication: () => of(null),
            reviewDocument: () => of(null),
          },
        },
      ],
    }).compileComponents();

    adminService = TestBed.inject(AdminManagementService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('AdminSubadminsComponent should display subadmins and toggle status', () => {
    spyOn(adminService, 'listSubadmins').and.returnValue(of([mockSubadmin]));
    spyOn(adminService, 'toggleSubadminStatus').and.returnValue(of({ ...mockSubadmin, isActive: false }));

    const fixture: ComponentFixture<AdminSubadminsComponent> = TestBed.createComponent(AdminSubadminsComponent);
    const comp = fixture.componentInstance;
    fixture.detectChanges();

    expect(comp.subadmins().length).toBe(1);
    expect(comp.subadmins()[0].fullName).toBe('Priya Sharma');

    comp.toggleStatus(mockSubadmin);
    expect(adminService.toggleSubadminStatus).toHaveBeenCalledWith(10);
  });

  it('AdminVerificationComponent should list cases and review compliance', () => {
    spyOn(adminService, 'listVerificationCases').and.returnValue(of({ content: [mockCase], totalElements: 1, totalPages: 1, size: 20, number: 0 }));
    spyOn(adminService, 'reviewVerificationCase').and.returnValue(of({ ...mockCase, status: 'APPROVED' }));

    const fixture: ComponentFixture<AdminVerificationComponent> = TestBed.createComponent(AdminVerificationComponent);
    const comp = fixture.componentInstance;
    fixture.detectChanges();

    expect(comp.cases().length).toBe(1);
    expect(comp.cases()[0].targetEntityType).toBe('VEHICLE');

    comp.openReviewModal(mockCase);
    comp.reviewDecision = 'APPROVED';
    comp.submitReview();

    expect(adminService.reviewVerificationCase).toHaveBeenCalledWith('cas_test_001', {
      decision: 'APPROVED',
      reviewerNotes: undefined,
      verificationProviderRef: undefined,
    });
  });
});

