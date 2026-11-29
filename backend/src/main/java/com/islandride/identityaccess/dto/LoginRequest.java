package com.islandride.identityaccess.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Email or mobile number is required")
        String email,

        @NotBlank(message = "Password is required")
        String password,

        String loginMode
) {
    public LoginRequest(String email, String password) {
        this(email, password, null);
    }

    public String identifier() {
        return email != null ? email.trim() : "";
    }
}

