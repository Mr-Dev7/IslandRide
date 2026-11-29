package com.islandride.identityaccess.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SendOtpRequest(
        @NotBlank(message = "Mobile number is required")
        @Pattern(regexp = "^[0-9]{10}$", message = "Mobile number must be a valid 10-digit number")
        String mobileNumber,

        String countryCode
) {
    public SendOtpRequest(String mobileNumber) {
        this(mobileNumber, "+91");
    }

    public String effectiveCountryCode() {
        return (countryCode != null && !countryCode.isBlank()) ? countryCode.trim() : "+91";
    }

    public String cleanMobileNumber() {
        return mobileNumber != null ? mobileNumber.replaceAll("[^0-9]", "") : "";
    }
}

