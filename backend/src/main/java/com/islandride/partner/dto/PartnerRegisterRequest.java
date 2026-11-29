package com.islandride.partner.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PartnerRegisterRequest(
        @NotBlank(message = "Owner email is required")
        @Email(message = "Email must be valid")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters long")
        @Pattern(regexp = "^(?=.*[a-zA-Z])(?=.*[0-9]).+$", message = "Password must contain at least one letter and one number")
        String password,

        @NotBlank(message = "First name is required")
        String firstName,

        @NotBlank(message = "Last name is required")
        String lastName,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^[+0-9]{10,15}$", message = "Phone must be a valid phone number")
        String phone,

        @NotBlank(message = "Business legal name is required")
        String legalName,

        @NotBlank(message = "Business trade name is required")
        String tradeName,

        @Pattern(regexp = "^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$", message = "Invalid GSTIN format")
        String gstin,

        @Pattern(regexp = "^$|^[A-Z]{5}[0-9]{4}[A-Z]{1}$", message = "Invalid PAN number format")
        String panNumber,

        Long primaryIslandId,
        String serviceType
) {
    public PartnerRegisterRequest(
            String email,
            String password,
            String firstName,
            String lastName,
            String phone,
            String legalName,
            String tradeName,
            String gstin,
            String panNumber
    ) {
        this(email, password, firstName, lastName, phone, legalName, tradeName, gstin, panNumber, null, null);
    }
}

