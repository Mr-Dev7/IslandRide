package com.islandride.partner.onboarding.dto;

import com.islandride.partner.domain.ServiceType;
import com.islandride.partner.onboarding.domain.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class OnboardingDtos {

    private OnboardingDtos() {}

    public record DynamicFormFieldDto(
            String publicId,
            String fieldKey,
            String label,
            FieldType fieldType,
            FieldSection section,
            boolean isMandatory,
            int displayOrder,
            String placeholder,
            String helpText,
            List<String> options,
            String validationRegex
    ) {}

    public record DynamicDocumentRequirementDto(
            String publicId,
            String documentCode,
            String title,
            String description,
            DocumentScope scope,
            boolean isMandatory,
            boolean requiresExpiryDate,
            String acceptedFormats,
            long maxFileSizeBytes,
            int displayOrder
    ) {}

    public record DynamicRegistrationFormDto(
            String publicId,
            ServiceType serviceType,
            String title,
            String description,
            int version,
            boolean isPublished,
            Instant publishedAt,
            String publishedByAdminName,
            List<DynamicFormFieldDto> fields,
            List<DynamicDocumentRequirementDto> documentRequirements
    ) {}

    public record CreateFormDraftRequest(
            @NotNull ServiceType serviceType,
            @NotBlank @Size(max = 150) String title,
            String description
    ) {}

    public record CreateFormFieldRequest(
            @NotBlank @Size(max = 60) String fieldKey,
            @NotBlank @Size(max = 150) String label,
            @NotNull FieldType fieldType,
            @NotNull FieldSection section,
            boolean isMandatory,
            int displayOrder,
            String placeholder,
            String helpText,
            List<String> options,
            String validationRegex
    ) {}

    public record CreateDocumentRequirementRequest(
            @NotBlank @Size(max = 60) String documentCode,
            @NotBlank @Size(max = 150) String title,
            String description,
            @NotNull DocumentScope scope,
            boolean isMandatory,
            boolean requiresExpiryDate,
            String acceptedFormats,
            Long maxFileSizeBytes,
            int displayOrder
    ) {}

    public record SubmittedDocumentRequest(
            @NotBlank String documentCode,
            @NotBlank String documentTitle,
            @NotBlank String fileUrl,
            String fileName,
            Long fileSizeBytes,
            String contentType,
            LocalDate issueDate,
            LocalDate expiryDate
    ) {}

    public record SubmitApplicationRequest(
            @NotNull ServiceType serviceType,
            String formPublicId,
            // For first-time partner application creating a business:
            String businessName,
            String legalName,
            String registrationNumber,
            String taxNumber,
            String islandCode,
            String address,
            String contactEmail,
            String contactPhone,
            String ownerFullName,
            String ownerPhone,
            // Dynamic form fields key-value:
            Map<String, Object> fieldValues,
            // Dynamic document uploads:
            List<SubmittedDocumentRequest> documents
    ) {}

    public record AddAdditionalServiceRequest(
            @NotBlank String businessPublicId,
            @NotNull ServiceType serviceType,
            String formPublicId,
            Map<String, Object> fieldValues,
            List<SubmittedDocumentRequest> documents
    ) {}

    public record ReplaceDocumentRequest(
            @NotBlank String fileUrl,
            String fileName,
            Long fileSizeBytes,
            String contentType,
            LocalDate issueDate,
            LocalDate expiryDate
    ) {}

    public record ReviewDocumentRequest(
            @NotNull DocumentVerificationStatus status,
            String rejectionReason,
            String replacementInstructions
    ) {}

    public record ReviewApplicationRequest(
            @NotNull OnboardingApplicationStatus status,
            String rejectionReason,
            String reviewerNotes
    ) {}

    public record PartnerOnboardingDocumentDto(
            String publicId,
            String documentCode,
            String documentTitle,
            String fileUrl,
            String fileName,
            Long fileSizeBytes,
            String contentType,
            LocalDate issueDate,
            LocalDate expiryDate,
            DocumentVerificationStatus verificationStatus,
            String rejectionReason,
            String replacementInstructions,
            Instant reviewedAt,
            String reviewedByAdminName,
            Instant createdAt
    ) {}

    public record PartnerOnboardingApplicationSummaryDto(
            String publicId,
            String applicationReference,
            Long applicantUserId,
            String applicantName,
            String applicantEmail,
            String businessPublicId,
            String businessName,
            ServiceType serviceType,
            int formVersionNumber,
            OnboardingApplicationStatus status,
            int totalDocumentsCount,
            int pendingDocumentsCount,
            int approvedDocumentsCount,
            int rejectedDocumentsCount,
            Instant submittedAt,
            Instant reviewedAt
    ) {}

    public record PartnerOnboardingApplicationDetailDto(
            String publicId,
            String applicationReference,
            Long applicantUserId,
            String applicantName,
            String applicantEmail,
            String businessPublicId,
            String businessName,
            ServiceType serviceType,
            int formVersionNumber,
            String formVersionTitle,
            OnboardingApplicationStatus status,
            Map<String, Object> submittedFields,
            String rejectionReason,
            String reviewerNotes,
            String reviewedByAdminName,
            Instant submittedAt,
            Instant reviewedAt,
            List<PartnerOnboardingDocumentDto> documents,
            DynamicRegistrationFormDto formDefinition
    ) {}
}

