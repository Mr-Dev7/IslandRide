package com.islandride.identityaccess.service;

import com.islandride.core.exception.BusinessRuleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/**
 * Production SMS Delivery Gateway supporting Twilio (Global/India) and Fast2SMS (India DLT OTP).
 * Active strictly when islandride.sms.mock-enabled is set to false.
 */
@Service
@ConditionalOnProperty(name = "islandride.sms.mock-enabled", havingValue = "false")
public class ProductionSmsService implements SmsService {

    private static final Logger log = LoggerFactory.getLogger(ProductionSmsService.class);

    @Value("${islandride.sms.provider:twilio}")
    private String provider;

    @Value("${islandride.sms.twilio.account-sid:}")
    private String twilioAccountSid;

    @Value("${islandride.sms.twilio.auth-token:}")
    private String twilioAuthToken;

    @Value("${islandride.sms.twilio.from-number:}")
    private String twilioFromNumber;

    @Value("${islandride.sms.fast2sms.api-key:}")
    private String fast2smsApiKey;

    @Value("${islandride.sms.fast2sms.sender-id:ISLRID}")
    private String fast2smsSenderId;

    @Value("${islandride.sms.fast2sms.dlt-template-id:}")
    private String fast2smsDltTemplateId;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Override
    public void sendOtp(String countryCode, String mobileNumber, String otpCode) {
        String cleanNumber = mobileNumber.replaceAll("[^0-9]", "");
        String cleanCountry = countryCode != null && !countryCode.isBlank() ? countryCode.trim() : "+91";
        if (!cleanCountry.startsWith("+")) {
            cleanCountry = "+" + cleanCountry;
        }

        log.info("Dispatching live production SMS via provider [{}] to masked recipient: {}",
                provider, maskPhone(cleanCountry + " " + cleanNumber));

        if ("twilio".equalsIgnoreCase(provider)) {
            sendTwilio(cleanCountry + cleanNumber, otpCode);
        } else if ("fast2sms".equalsIgnoreCase(provider)) {
            sendFast2Sms(cleanNumber, otpCode);
        } else {
            log.error("Unsupported production SMS provider configured: '{}'", provider);
            throw new BusinessRuleException("SMS delivery service is temporarily misconfigured. Please contact support.");
        }
    }

    private void sendTwilio(String fullPhone, String otpCode) {
        if (twilioAccountSid == null || twilioAccountSid.isBlank() ||
            twilioAuthToken == null || twilioAuthToken.isBlank() ||
            twilioFromNumber == null || twilioFromNumber.isBlank()) {
            log.error("Live Twilio SMS is enabled, but required credentials (account-sid, auth-token, from-number) are missing.");
            throw new BusinessRuleException("SMS delivery service is temporarily unavailable. Please try again shortly.");
        }

        try {
            String url = "https://api.twilio.com/2010-04-01/Accounts/" + twilioAccountSid + "/Messages.json";
            String body = "To=" + URLEncoder.encode(fullPhone, StandardCharsets.UTF_8)
                    + "&From=" + URLEncoder.encode(twilioFromNumber, StandardCharsets.UTF_8)
                    + "&Body=" + URLEncoder.encode("Your IslandRide verification code is: " + otpCode + ". Valid for 5 minutes.", StandardCharsets.UTF_8);

            String auth = Base64.getEncoder().encodeToString((twilioAccountSid + ":" + twilioAuthToken).getBytes(StandardCharsets.UTF_8));

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .timeout(Duration.ofSeconds(8))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                log.error("Twilio SMS dispatch failed with status: {}, response: {}", resp.statusCode(), resp.body());
                throw new BusinessRuleException("Failed to dispatch SMS. Please verify your phone number and try again.");
            }
        } catch (BusinessRuleException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error communicating with Twilio SMS API", e);
            throw new BusinessRuleException("SMS delivery service encountered a network error. Please try again.");
        }
    }

    private void sendFast2Sms(String tenDigitMobile, String otpCode) {
        if (fast2smsApiKey == null || fast2smsApiKey.isBlank()) {
            log.error("Live Fast2SMS is enabled, but api-key is missing.");
            throw new BusinessRuleException("SMS delivery service is temporarily unavailable. Please try again shortly.");
        }

        try {
            String url = "https://www.fast2sms.com/dev/bulkV2?authorization=" + URLEncoder.encode(fast2smsApiKey, StandardCharsets.UTF_8)
                    + "&route=otp&variables_values=" + URLEncoder.encode(otpCode, StandardCharsets.UTF_8)
                    + "&numbers=" + URLEncoder.encode(tenDigitMobile, StandardCharsets.UTF_8);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                log.error("Fast2SMS dispatch failed with status: {}, response: {}", resp.statusCode(), resp.body());
                throw new BusinessRuleException("Failed to dispatch SMS. Please verify your phone number and try again.");
            }
        } catch (BusinessRuleException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error communicating with Fast2SMS API", e);
            throw new BusinessRuleException("SMS delivery service encountered a network error. Please try again.");
        }
    }

    @Override
    public boolean isMockMode() {
        return false;
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.length() < 4) return "****";
        return phone.substring(0, phone.length() - 4).replaceAll("[0-9]", "*") + phone.substring(phone.length() - 4);
    }
}

