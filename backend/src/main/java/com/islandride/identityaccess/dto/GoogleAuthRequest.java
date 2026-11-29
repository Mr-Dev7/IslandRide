package com.islandride.identityaccess.dto;

import jakarta.validation.constraints.NotBlank;

public record GoogleAuthRequest(
        @NotBlank(message = "Google ID token is required")
        String idToken,

        @NotBlank(message = "Account type is required ('TOURIST' or 'PARTNER')")
        String accountType
) {}

