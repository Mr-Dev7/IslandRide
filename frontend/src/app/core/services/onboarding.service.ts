import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  DynamicRegistrationFormDto,
  CreateFormDraftRequest,
  CreateFormFieldRequest,
  CreateDocumentRequirementRequest,
  DynamicFormFieldDto,
  DynamicDocumentRequirementDto,
  SubmitApplicationRequest,
  AddAdditionalServiceRequest,
  ReplaceDocumentRequest,
  ReviewDocumentRequest,
  ReviewApplicationRequest,
  PartnerOnboardingDocumentDto,
  PartnerOnboardingApplicationSummaryDto,
  PartnerOnboardingApplicationDetailDto
} from '../models/onboarding.models';
import { PageResponse } from '../models/admin.models';

@Injectable({
  providedIn: 'root'
})
export class OnboardingService {
  private readonly baseUrl = '/api/v1';

  constructor(private http: HttpClient) {}

  // ---------------------------------------------------------------------------
  // Public Dynamic Registration Forms
  // ---------------------------------------------------------------------------

  getPublishedForm(serviceType: string = 'RENTAL'): Observable<DynamicRegistrationFormDto> {
    const params = new HttpParams().set('serviceType', serviceType);
    return this.http.get<DynamicRegistrationFormDto>(`${this.baseUrl}/registration-forms/published`, { params });
  }

  // ---------------------------------------------------------------------------
  // Partner Dynamic Onboarding & Self-Service
  // ---------------------------------------------------------------------------

  submitApplication(request: SubmitApplicationRequest): Observable<PartnerOnboardingApplicationDetailDto> {
    return this.http.post<PartnerOnboardingApplicationDetailDto>(`${this.baseUrl}/partners/onboarding/apply`, request);
  }

  submitAdditionalService(request: AddAdditionalServiceRequest): Observable<PartnerOnboardingApplicationDetailDto> {
    return this.http.post<PartnerOnboardingApplicationDetailDto>(`${this.baseUrl}/partners/onboarding/add-service`, request);
  }

  getMyApplications(page: number = 0, size: number = 20): Observable<PageResponse<PartnerOnboardingApplicationSummaryDto>> {
    const params = new HttpParams().set('page', page.toString()).set('size', size.toString());
    return this.http.get<PageResponse<PartnerOnboardingApplicationSummaryDto>>(`${this.baseUrl}/partners/onboarding/my-applications`, { params });
  }

  getApplicationDetail(publicId: string): Observable<PartnerOnboardingApplicationDetailDto> {
    return this.http.get<PartnerOnboardingApplicationDetailDto>(`${this.baseUrl}/partners/onboarding/applications/${publicId}`);
  }

  replaceDocument(docPublicId: string, request: ReplaceDocumentRequest): Observable<PartnerOnboardingDocumentDto> {
    return this.http.post<PartnerOnboardingDocumentDto>(`${this.baseUrl}/partners/onboarding/documents/${docPublicId}/replace`, request);
  }

  // ---------------------------------------------------------------------------
  // Admin Dynamic Form Builder Workspace
  // ---------------------------------------------------------------------------

  listForms(): Observable<DynamicRegistrationFormDto[]> {
    return this.http.get<DynamicRegistrationFormDto[]>(`${this.baseUrl}/admin/registration-forms`);
  }

  getFormDetail(publicId: string): Observable<DynamicRegistrationFormDto> {
    return this.http.get<DynamicRegistrationFormDto>(`${this.baseUrl}/admin/registration-forms/${publicId}`);
  }

  createFormDraft(request: CreateFormDraftRequest): Observable<DynamicRegistrationFormDto> {
    return this.http.post<DynamicRegistrationFormDto>(`${this.baseUrl}/admin/registration-forms`, request);
  }

  addFormField(formPublicId: string, request: CreateFormFieldRequest): Observable<DynamicFormFieldDto> {
    return this.http.post<DynamicFormFieldDto>(`${this.baseUrl}/admin/registration-forms/${formPublicId}/fields`, request);
  }

  updateFormField(formPublicId: string, fieldPublicId: string, request: CreateFormFieldRequest): Observable<DynamicFormFieldDto> {
    return this.http.put<DynamicFormFieldDto>(`${this.baseUrl}/admin/registration-forms/${formPublicId}/fields/${fieldPublicId}`, request);
  }

  deleteFormField(formPublicId: string, fieldPublicId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/admin/registration-forms/${formPublicId}/fields/${fieldPublicId}`);
  }

  addDocumentRequirement(formPublicId: string, request: CreateDocumentRequirementRequest): Observable<DynamicDocumentRequirementDto> {
    return this.http.post<DynamicDocumentRequirementDto>(`${this.baseUrl}/admin/registration-forms/${formPublicId}/documents`, request);
  }

  updateDocumentRequirement(formPublicId: string, docPublicId: string, request: CreateDocumentRequirementRequest): Observable<DynamicDocumentRequirementDto> {
    return this.http.put<DynamicDocumentRequirementDto>(`${this.baseUrl}/admin/registration-forms/${formPublicId}/documents/${docPublicId}`, request);
  }

  deleteDocumentRequirement(formPublicId: string, docPublicId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/admin/registration-forms/${formPublicId}/documents/${docPublicId}`);
  }

  publishForm(formPublicId: string): Observable<DynamicRegistrationFormDto> {
    return this.http.post<DynamicRegistrationFormDto>(`${this.baseUrl}/admin/registration-forms/${formPublicId}/publish`, {});
  }

  // ---------------------------------------------------------------------------
  // Admin Document Review & Verification Queue
  // ---------------------------------------------------------------------------

  listOnboardingApplications(
    status?: string,
    serviceType?: string,
    page: number = 0,
    size: number = 20
  ): Observable<PageResponse<PartnerOnboardingApplicationSummaryDto>> {
    let params = new HttpParams().set('page', page.toString()).set('size', size.toString());
    if (status && status !== 'ALL') {
      params = params.set('status', status);
    }
    if (serviceType && serviceType !== 'ALL') {
      params = params.set('serviceType', serviceType);
    }
    return this.http.get<PageResponse<PartnerOnboardingApplicationSummaryDto>>(`${this.baseUrl}/admin/verification/applications`, { params });
  }

  getOnboardingApplicationAdminDetail(publicId: string): Observable<PartnerOnboardingApplicationDetailDto> {
    return this.http.get<PartnerOnboardingApplicationDetailDto>(`${this.baseUrl}/admin/verification/applications/${publicId}`);
  }

  reviewApplication(publicId: string, request: ReviewApplicationRequest): Observable<PartnerOnboardingApplicationDetailDto> {
    return this.http.post<PartnerOnboardingApplicationDetailDto>(`${this.baseUrl}/admin/verification/applications/${publicId}/review`, request);
  }

  reviewDocument(docPublicId: string, request: ReviewDocumentRequest): Observable<PartnerOnboardingDocumentDto> {
    return this.http.post<PartnerOnboardingDocumentDto>(`${this.baseUrl}/admin/verification/documents/${docPublicId}/review`, request);
  }
}
