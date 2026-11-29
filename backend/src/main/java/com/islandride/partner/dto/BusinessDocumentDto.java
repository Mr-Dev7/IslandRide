package com.islandride.partner.dto;

import java.time.Instant;

public record BusinessDocumentDto(
        String publicId,
        String businessPublicId,
        String documentType,
        String documentNumber,
        String documentUrl,
        String fileName,
        String mimeType,
        Long fileSizeBytes,
        String verificationStatus,
        String rejectionReason,
        Instant createdAt,
        Instant verifiedAt,
        String scanStatus,
        String scanResult,
        Instant scannedAt
) {
    public BusinessDocumentDto(
            String publicId,
            String businessPublicId,
            String documentType,
            String documentNumber,
            String documentUrl,
            String fileName,
            String mimeType,
            Long fileSizeBytes,
            String verificationStatus,
            String rejectionReason,
            Instant createdAt,
            Instant verifiedAt
    ) {
        this(publicId, businessPublicId, documentType, documentNumber, documentUrl, fileName, mimeType,
                fileSizeBytes, verificationStatus, rejectionReason, createdAt, verifiedAt, "CLEAN", null, null);
    }
}
