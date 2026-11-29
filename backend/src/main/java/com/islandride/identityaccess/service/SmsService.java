package com.islandride.identityaccess.service;

public interface SmsService {
    /**
     * Dispatch an OTP code via SMS.
     * In mock mode, logs clearly to stdout and provides dev testing capability.
     * In production mode, communicates with SMS gateway provider.
     */
    void sendOtp(String countryCode, String mobileNumber, String otpCode);

    /**
     * Whether this service is currently running in mock simulation mode.
     */
    boolean isMockMode();
}

