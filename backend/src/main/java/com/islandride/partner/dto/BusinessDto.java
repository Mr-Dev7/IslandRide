package com.islandride.partner.dto;

import java.math.BigDecimal;
import java.util.List;

public record BusinessDto(
        String publicId,
        String legalName,
        String tradeName,
        String gstin,
        String panNumber,
        String verificationStatus,
        String rejectionReason,
        BigDecimal commissionRate,
        Long primaryIslandId,
        String primaryIslandName,
        String address,
        String contactPhone,
        String contactEmail,
        String description,
        String logoUrl,
        String bannerImageUrl,
        boolean active,
        List<String> services
) {
    public BusinessDto(
            String publicId,
            String legalName,
            String tradeName,
            String gstin,
            String panNumber,
            String verificationStatus,
            String rejectionReason,
            BigDecimal commissionRate
    ) {
        this(publicId, legalName, tradeName, gstin, panNumber, verificationStatus, rejectionReason, commissionRate,
                null, null, null, null, null, null, null, null, true, List.of("RENTAL"));
    }
}

