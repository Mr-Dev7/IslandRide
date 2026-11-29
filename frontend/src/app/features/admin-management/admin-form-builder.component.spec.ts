import { TestBed, ComponentFixture } from '@angular/core/testing';
import { HttpClientTestingModule } from '@angular/common/http/testing';
import { of } from 'rxjs';
import { AdminFormBuilderComponent } from './admin-form-builder.component';
import { OnboardingService } from '../../core/services/onboarding.service';
import { DynamicRegistrationFormDto } from '../../core/models/onboarding.models';

describe('AdminFormBuilderComponent Spec', () => {
  let fixture: ComponentFixture<AdminFormBuilderComponent>;
  let comp: AdminFormBuilderComponent;
  let onboardingServiceSpy: jasmine.SpyObj<OnboardingService>;

  const mockForms: DynamicRegistrationFormDto[] = [
    {
      publicId: 'form_rental_1',
      serviceType: 'RENTAL',
      title: 'Vehicle Rental Registration Form',
      description: 'Official partner onboarding form for vehicle rental operators',
      version: 1,
      isPublished: true,
      publishedAt: '2026-11-16T10:00:00Z',
      fields: [
        {
          publicId: 'fld_1',
          fieldKey: 'trade_license_no',
          label: 'Trade License Number',
          fieldType: 'TEXT',
          section: 'BUSINESS_INFO',
          isMandatory: true,
          displayOrder: 1,
        },
      ],
      documentRequirements: [
        {
          publicId: 'req_1',
          documentCode: 'TRADE_LICENSE',
          title: 'Trade License / Municipal Registration',
          scope: 'BUSINESS',
          isMandatory: true,
          requiresExpiryDate: true,
          acceptedFormats: 'application/pdf,image/jpeg,image/png',
          maxFileSizeBytes: 10485760,
          displayOrder: 1,
        },
      ],
    },
    {
      publicId: 'form_cab_1',
      serviceType: 'CAB',
      title: 'Pre-Booked Cab Registration Form',
      description: 'Cab operator onboarding',
      version: 1,
      isPublished: true,
      fields: [],
      documentRequirements: [],
    },
  ];

  beforeEach(async () => {
    onboardingServiceSpy = jasmine.createSpyObj('OnboardingService', [
      'listForms',
      'createFormDraft',
      'publishForm',
      'addFormField',
      'updateFormField',
      'deleteFormField',
      'addDocumentRequirement',
      'updateDocumentRequirement',
      'deleteDocumentRequirement',
    ]);

    onboardingServiceSpy.listForms.and.returnValue(of(mockForms));

    await TestBed.configureTestingModule({
      imports: [HttpClientTestingModule, AdminFormBuilderComponent],
      providers: [{ provide: OnboardingService, useValue: onboardingServiceSpy }],
    }).compileComponents();

    fixture = TestBed.createComponent(AdminFormBuilderComponent);
    comp = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should initialize and load published forms for RENTAL service', () => {
    expect(comp).toBeTruthy();
    expect(comp.allForms().length).toBe(2);
    expect(comp.selectedService()).toBe('RENTAL');
    expect(comp.activeForm()?.publicId).toBe('form_rental_1');
    expect(comp.activeForm()?.isPublished).toBeTrue();
  });

  it('should switch service tracks and refresh active form', () => {
    comp.selectService('CAB');
    expect(comp.selectedService()).toBe('CAB');
    expect(comp.activeForm()?.publicId).toBe('form_cab_1');
    expect(comp.activeForm()?.serviceType).toBe('CAB');
  });

  it('should switch between tabs (fields, documents, preview)', () => {
    expect(comp.activeTab()).toBe('fields');
    comp.activeTab.set('documents');
    expect(comp.activeTab()).toBe('documents');
    comp.activeTab.set('preview');
    expect(comp.activeTab()).toBe('preview');
  });

  it('should publish a form draft and reload forms', () => {
    spyOn(window, 'confirm').and.returnValue(true);
    const draftForm: DynamicRegistrationFormDto = {
      ...mockForms[0],
      publicId: 'form_rental_2',
      version: 2,
      isPublished: false,
    };
    onboardingServiceSpy.publishForm.and.returnValue(of({ ...draftForm, isPublished: true }));

    comp.activeForm.set(draftForm);
    comp.publishForm();

    expect(onboardingServiceSpy.publishForm).toHaveBeenCalledWith('form_rental_2');
  });

  it('should delete a form field and update state', () => {
    spyOn(window, 'confirm').and.returnValue(true);
    onboardingServiceSpy.deleteFormField.and.returnValue(of(undefined));
    const field = mockForms[0].fields[0];

    comp.deleteField(field.publicId);

    expect(onboardingServiceSpy.deleteFormField).toHaveBeenCalledWith('form_rental_1', 'fld_1');
  });
});

