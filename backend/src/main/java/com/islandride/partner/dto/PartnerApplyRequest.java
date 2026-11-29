package com.islandride.partner.dto;

import jakarta.validation.constraints.NotBlank;

public record PartnerApplyRequest(
        @NotBlank(message = "Legal business name is required")
        String legalName,

        @NotBlank(message = "Trade name is required")
        String tradeName,

        String gstin,
        String panNumber,
        String phone,
        Long primaryIslandId,
        String serviceType
) {
    public PartnerApplyRequest(String legalName, String tradeName, String gstin, String panNumber, String phone) {
        this(legalName, tradeName, gstin, panNumber, phone, null, null);
    }
}

