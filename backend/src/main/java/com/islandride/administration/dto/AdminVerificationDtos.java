package com.islandride.administration.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

public class AdminVerificationDtos {

    public record VerificationCaseDto(
            String publicId,
            String businessPublicId,
            String businessLegalName,
            String businessTradeName,
            String targetEntityType,
            Long targetEntityId,
            String targetEntityName,
            String verificationType,
            String status,
            boolean consentGiven,
            Instant consentTimestamp,
            String verificationProviderRef,
            String reviewerNotes,
            String reviewedByAdminEmail,
            Instant reviewedAt,
            Instant createdAt
    ) {}

    public record ReviewVerificationCaseRequest(
            @NotBlank String decision, // APPROVED, REJECTED
            String reviewerNotes,
            String verificationProviderRef
    ) {}
}

