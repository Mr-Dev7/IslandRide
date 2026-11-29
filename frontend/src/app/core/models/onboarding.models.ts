export type DynamicFieldType = 'TEXT' | 'NUMBER' | 'DATE' | 'SELECT' | 'CHECKBOX' | 'TEXTAREA';

export type DynamicFieldSection = 'BUSINESS_INFO' | 'OWNER_INFO' | 'OPERATIONAL_INFO' | 'COMPLIANCE_INFO';

export type DynamicDocumentScope = 'BUSINESS' | 'OWNER' | 'VEHICLE' | 'DRIVER' | 'GUIDE' | 'EVENT';

export type OnboardingApplicationStatus =
  | 'DRAFT'
  | 'SUBMITTED'
  | 'UNDER_REVIEW'
  | 'ADDITIONAL_INFO_REQUIRED'
  | 'PARTIALLY_VERIFIED'
  | 'APPROVED'
  | 'REJECTED'
  | 'SUSPENDED';

export type DocumentVerificationStatus =
  | 'PENDING'
  | 'APPROVED'
  | 'REJECTED'
  | 'REPLACEMENT_REQUESTED';

export interface DynamicFormFieldDto {
  publicId: string;
  fieldKey: string;
  label: string;
  fieldType: DynamicFieldType;
  section: DynamicFieldSection;
  isMandatory: boolean;
  displayOrder: number;
  placeholder?: string;
  helpText?: string;
  options?: string[];
  validationRegex?: string;
}

export interface DynamicDocumentRequirementDto {
  publicId: string;
  documentCode: string;
  title: string;
  description?: string;
  scope: DynamicDocumentScope;
  isMandatory: boolean;
  requiresExpiryDate: boolean;
  acceptedFormats: string;
  maxFileSizeBytes: number;
  displayOrder: number;
}

export interface DynamicRegistrationFormDto {
  publicId: string;
  serviceType: string;
  title: string;
  description?: string;
  version: number;
  isPublished: boolean;
  publishedAt?: string;
  publishedByAdminName?: string;
  fields: DynamicFormFieldDto[];
  documentRequirements: DynamicDocumentRequirementDto[];
}

export interface CreateFormDraftRequest {
  serviceType: string;
  title: string;
  description?: string;
}

export interface CreateFormFieldRequest {
  fieldKey: string;
  label: string;
  fieldType: DynamicFieldType;
  section: DynamicFieldSection;
  isMandatory: boolean;
  displayOrder: number;
  placeholder?: string;
  helpText?: string;
  options?: string[];
  validationRegex?: string;
}

export interface CreateDocumentRequirementRequest {
  documentCode: string;
  title: string;
  description?: string;
  scope: DynamicDocumentScope;
  isMandatory: boolean;
  requiresExpiryDate: boolean;
  acceptedFormats?: string;
  maxFileSizeBytes?: number;
  displayOrder: number;
}

export interface SubmittedDocumentRequest {
  documentCode: string;
  documentTitle: string;
  fileUrl: string;
  fileName?: string;
  fileSizeBytes?: number;
  contentType?: string;
  issueDate?: string;
  expiryDate?: string;
}

export interface SubmitApplicationRequest {
  serviceType: string;
  formPublicId?: string;
  businessName?: string;
  legalName?: string;
  registrationNumber?: string;
  taxNumber?: string;
  islandCode?: string;
  address?: string;
  contactEmail?: string;
  contactPhone?: string;
  ownerFullName?: string;
  ownerPhone?: string;
  fieldValues: Record<string, any>;
  documents: SubmittedDocumentRequest[];
}

export interface AddAdditionalServiceRequest {
  businessPublicId: string;
  serviceType: string;
  formPublicId?: string;
  fieldValues: Record<string, any>;
  documents: SubmittedDocumentRequest[];
}

export interface ReplaceDocumentRequest {
  fileUrl: string;
  fileName?: string;
  fileSizeBytes?: number;
  contentType?: string;
  issueDate?: string;
  expiryDate?: string;
}

export interface ReviewDocumentRequest {
  status: DocumentVerificationStatus;
  rejectionReason?: string;
  replacementInstructions?: string;
}

export interface ReviewApplicationRequest {
  status: OnboardingApplicationStatus;
  rejectionReason?: string;
  reviewerNotes?: string;
}

export interface PartnerOnboardingDocumentDto {
  publicId: string;
  documentCode: string;
  documentTitle: string;
  fileUrl: string;
  fileName?: string;
  fileSizeBytes?: number;
  contentType?: string;
  issueDate?: string;
  expiryDate?: string;
  verificationStatus: DocumentVerificationStatus;
  rejectionReason?: string;
  replacementInstructions?: string;
  reviewedAt?: string;
  reviewedByAdminName?: string;
  createdAt: string;
}

export interface PartnerOnboardingApplicationSummaryDto {
  publicId: string;
  applicationReference: string;
  applicantUserId: number;
  applicantName: string;
  applicantEmail: string;
  businessPublicId?: string;
  businessName?: string;
  serviceType: string;
  formVersionNumber: number;
  status: OnboardingApplicationStatus;
  totalDocumentsCount: number;
  pendingDocumentsCount: number;
  approvedDocumentsCount: number;
  rejectedDocumentsCount: number;
  submittedAt: string;
  reviewedAt?: string;
}

export interface PartnerOnboardingApplicationDetailDto {
  publicId: string;
  applicationReference: string;
  applicantUserId: number;
  applicantName: string;
  applicantEmail: string;
  businessPublicId?: string;
  businessName?: string;
  serviceType: string;
  formVersionNumber: number;
  formVersionTitle: string;
  status: OnboardingApplicationStatus;
  submittedFields: Record<string, any>;
  rejectionReason?: string;
  reviewerNotes?: string;
  reviewedByAdminName?: string;
  submittedAt: string;
  reviewedAt?: string;
  documents: PartnerOnboardingDocumentDto[];
  formDefinition: DynamicRegistrationFormDto;
}

