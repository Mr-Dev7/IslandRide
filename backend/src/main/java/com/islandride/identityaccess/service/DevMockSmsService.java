package com.islandride.identityaccess.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "islandride.sms.mock-enabled", havingValue = "true", matchIfMissing = true)
public class DevMockSmsService implements SmsService {

    private static final Logger log = LoggerFactory.getLogger(DevMockSmsService.class);

    @Override
    public void sendOtp(String countryCode, String mobileNumber, String otpCode) {
        log.info("================================================================================");
        log.info("[ISLANDRIDE SMS SIMULATION] Outbound OTP to {} {}", countryCode, mobileNumber);
        log.info("[ISLANDRIDE SMS SIMULATION] OTP Code: {} (Valid for 5 minutes)", otpCode);
        log.info("================================================================================");
    }

    @Override
    public boolean isMockMode() {
        return true;
    }
}
