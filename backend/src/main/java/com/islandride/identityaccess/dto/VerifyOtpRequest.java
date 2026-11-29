package com.islandride.identityaccess.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyOtpRequest(
        @NotBlank(message = "Mobile number is required")
        @Pattern(regexp = "^[0-9]{10}$", message = "Mobile number must be a valid 10-digit number")
        String mobileNumber,

        @NotBlank(message = "OTP code is required")
        @Pattern(regexp = "^[0-9]{6}$", message = "OTP must be a 6-digit numeric code")
        String otp,

        String countryCode,

        String accountType
) {
    public VerifyOtpRequest(String mobileNumber, String otp) {
        this(mobileNumber, otp, "+91", "TOURIST");
    }

    public String effectiveCountryCode() {
        return (countryCode != null && !countryCode.isBlank()) ? countryCode.trim() : "+91";
    }

    public String cleanMobileNumber() {
        return mobileNumber != null ? mobileNumber.replaceAll("[^0-9]", "") : "";
    }

    public String effectiveAccountType() {
        return (accountType != null && !accountType.isBlank()) ? accountType.trim().toUpperCase() : "TOURIST";
    }
}

