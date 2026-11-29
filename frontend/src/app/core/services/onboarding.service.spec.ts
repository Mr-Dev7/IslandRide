import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { OnboardingService } from './onboarding.service';
import {
  DynamicRegistrationFormDto,
  PartnerOnboardingApplicationDetailDto,
  PartnerOnboardingDocumentDto
} from '../models/onboarding.models';

describe('OnboardingService', () => {
  let service: OnboardingService;
  let httpTesting: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        OnboardingService,
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    service = TestBed.inject(OnboardingService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('should fetch published form for a service type', () => {
    service.getPublishedForm('RENTAL').subscribe((res) => {
      expect(res.serviceType).toBe('RENTAL');
      expect(res.version).toBe(1);
      expect(res.isPublished).toBeTrue();
    });

    const req = httpTesting.expectOne((r) => r.url === '/api/v1/registration-forms/published');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('serviceType')).toBe('RENTAL');
    req.flush({
      publicId: 'form_123',
      serviceType: 'RENTAL',
      title: 'Vehicle Rental Registration',
      version: 1,
      isPublished: true,
      fields: [],
      documentRequirements: []
    } as DynamicRegistrationFormDto);
  });

  it('should submit partner application', () => {
    const payload = {
      serviceType: 'RENTAL',
      businessName: 'Ocean Rentals',
      contactPhone: '+919999999999',
      fieldValues: { trade_license_no: 'TL-9988' },
      documents: []
    };

    service.submitApplication(payload).subscribe((res) => {
      expect(res.publicId).toBe('app_001');
      expect(res.status).toBe('SUBMITTED');
    });

    const req = httpTesting.expectOne('/api/v1/partners/onboarding/apply');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(payload);
    req.flush({
      publicId: 'app_001',
      applicationReference: 'APP-202611-0001',
      status: 'SUBMITTED'
    } as Partial<PartnerOnboardingApplicationDetailDto>);
  });

  it('should request additional service for existing business', () => {
    const payload = {
      businessPublicId: 'biz_123',
      serviceType: 'CAB',
      fieldValues: { cab_commercial_permit: 'PERMIT-123' },
      documents: []
    };

    service.submitAdditionalService(payload).subscribe((res) => {
      expect(res.publicId).toBe('app_002');
      expect(res.serviceType).toBe('CAB');
    });

    const req = httpTesting.expectOne('/api/v1/partners/onboarding/add-service');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(payload);
    req.flush({
      publicId: 'app_002',
      serviceType: 'CAB',
      status: 'SUBMITTED'
    } as Partial<PartnerOnboardingApplicationDetailDto>);
  });

  it('should allow partner to replace document', () => {
    const payload = {
      fileUrl: '/api/v1/media/temp/doc_replacement.pdf',
      fileName: 'trade_license_updated.pdf',
      fileSizeBytes: 204800,
      contentType: 'application/pdf',
      issueDate: '2026-01-01',
      expiryDate: '2027-01-01'
    };

    service.replaceDocument('doc_sub_123', payload).subscribe((res) => {
      expect(res.verificationStatus).toBe('PENDING');
      expect(res.publicId).toBe('doc_sub_123');
    });

    const req = httpTesting.expectOne('/api/v1/partners/onboarding/documents/doc_sub_123/replace');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(payload);
    req.flush({
      publicId: 'doc_sub_123',
      verificationStatus: 'PENDING'
    } as Partial<PartnerOnboardingDocumentDto>);
  });

  it('should fetch admin review queue and submit review decisions', () => {
    service.listOnboardingApplications('SUBMITTED', 'RENTAL', 0, 10).subscribe((res) => {
      expect(res.totalElements).toBe(1);
      expect(res.content.length).toBe(1);
    });

    const listReq = httpTesting.expectOne((r) => r.url === '/api/v1/admin/verification/applications');
    expect(listReq.request.method).toBe('GET');
    expect(listReq.request.params.get('status')).toBe('SUBMITTED');
    expect(listReq.request.params.get('serviceType')).toBe('RENTAL');
    listReq.flush({
      content: [{ publicId: 'app_1', businessName: 'Bay Rentals', status: 'SUBMITTED' }],
      totalElements: 1,
      totalPages: 1,
      size: 10,
      number: 0
    });

    // Review Document
    service.reviewDocument('doc_1', { status: 'APPROVED' }).subscribe((doc) => {
      expect(doc.verificationStatus).toBe('APPROVED');
    });

    const docRevReq = httpTesting.expectOne('/api/v1/admin/verification/documents/doc_1/review');
    expect(docRevReq.request.method).toBe('POST');
    expect(docRevReq.request.body.status).toBe('APPROVED');
    docRevReq.flush({ publicId: 'doc_1', verificationStatus: 'APPROVED' } as Partial<PartnerOnboardingDocumentDto>);

    // Review Application
    service.reviewApplication('app_1', { status: 'APPROVED', reviewerNotes: 'All docs verified' }).subscribe((app) => {
      expect(app.status).toBe('APPROVED');
    });

    const appRevReq = httpTesting.expectOne('/api/v1/admin/verification/applications/app_1/review');
    expect(appRevReq.request.method).toBe('POST');
    expect(appRevReq.request.body.status).toBe('APPROVED');
    appRevReq.flush({ publicId: 'app_1', status: 'APPROVED' } as Partial<PartnerOnboardingApplicationDetailDto>);
  });

  it('should support admin form draft creation and publishing', () => {
    service.createFormDraft({ serviceType: 'GUIDE', title: 'Local Guide Onboarding Form', description: 'Guide registration v2' }).subscribe((form) => {
      expect(form.isPublished).toBeFalse();
    });

    const createReq = httpTesting.expectOne('/api/v1/admin/registration-forms');
    expect(createReq.request.method).toBe('POST');
    createReq.flush({ publicId: 'form_draft_1', isPublished: false, serviceType: 'GUIDE' } as Partial<DynamicRegistrationFormDto>);

    service.publishForm('form_draft_1').subscribe((form) => {
      expect(form.isPublished).toBeTrue();
    });

    const pubReq = httpTesting.expectOne('/api/v1/admin/registration-forms/form_draft_1/publish');
    expect(pubReq.request.method).toBe('POST');
    pubReq.flush({ publicId: 'form_draft_1', isPublished: true } as Partial<DynamicRegistrationFormDto>);
  });
});
