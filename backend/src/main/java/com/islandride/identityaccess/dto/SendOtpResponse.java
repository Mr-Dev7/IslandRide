package com.islandride.identityaccess.dto;

public record SendOtpResponse(
        String message,
        long cooldownSeconds,
        long expiresInSeconds,
        String devOtp
) {
    public SendOtpResponse(String message, long cooldownSeconds, long expiresInSeconds) {
        this(message, cooldownSeconds, expiresInSeconds, null);
    }
}

