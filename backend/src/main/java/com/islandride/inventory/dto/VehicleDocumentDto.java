package com.islandride.inventory.dto;

import java.time.Instant;
import java.time.LocalDate;

public record VehicleDocumentDto(
        String publicId,
        String vehiclePublicId,
        String documentTypeCode,
        String documentTypeName,
        String documentNumber,
        String downloadUrl,
        String originalFilename,
        String contentType,
        Long fileSizeBytes,
        LocalDate issueDate,
        LocalDate expiryDate,
        boolean expired,
        boolean expiringSoon,
        String verificationStatus,
        String rejectionReason,
        Instant verifiedAt,
        Instant createdAt,
        String scanStatus,
        String scanResult,
        Instant scannedAt
) {
    public VehicleDocumentDto(
            String publicId,
            String vehiclePublicId,
            String documentTypeCode,
            String documentTypeName,
            String documentNumber,
            String downloadUrl,
            String originalFilename,
            String contentType,
            Long fileSizeBytes,
            LocalDate issueDate,
            LocalDate expiryDate,
            boolean expired,
            boolean expiringSoon,
            String verificationStatus,
            String rejectionReason,
            Instant verifiedAt,
            Instant createdAt
    ) {
        this(publicId, vehiclePublicId, documentTypeCode, documentTypeName, documentNumber, downloadUrl,
                originalFilename, contentType, fileSizeBytes, issueDate, expiryDate, expired, expiringSoon,
                verificationStatus, rejectionReason, verifiedAt, createdAt, "CLEAN", null, null);
    }
}
