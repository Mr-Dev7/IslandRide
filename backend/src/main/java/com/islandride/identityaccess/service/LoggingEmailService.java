package com.islandride.identityaccess.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "islandride.mail.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailService.class);

    @Override
    public void sendPasswordResetEmail(String toEmail, String resetToken) {
        log.info("Dispatched password reset notification to masked recipient: {}", maskEmail(toEmail));
    }

    @Override
    public void sendWelcomeEmail(String toEmail, String name) {
        log.info("Dispatched welcome email to recipient: {}", maskEmail(toEmail));
    }

    @Override
    public void sendEmailVerification(String toEmail, String verificationToken) {
        log.info("Dispatched email verification link to recipient: {}", maskEmail(toEmail));
    }

    @Override
    public void sendBookingConfirmationEmail(String toEmail, String bookingReference, String vehicleSummary, String pickupDate, String returnDate) {
        log.info("Dispatched booking confirmation for reference [{}] to recipient: {}", bookingReference, maskEmail(toEmail));
    }

    @Override
    public void sendBookingCancellationEmail(String toEmail, String bookingReference, String reason) {
        log.info("Dispatched booking cancellation for reference [{}] to recipient: {}", bookingReference, maskEmail(toEmail));
    }

    private static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        int atIndex = email.indexOf('@');
        String local = email.substring(0, Math.min(3, atIndex));
        String domain = email.substring(atIndex + 1);
        return local + "***@" + domain;
    }
}
