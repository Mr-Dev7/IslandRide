package com.islandride.identityaccess.service;

public interface EmailService {

    void sendPasswordResetEmail(String toEmail, String resetToken);

    void sendWelcomeEmail(String toEmail, String name);

    void sendEmailVerification(String toEmail, String verificationToken);

    void sendBookingConfirmationEmail(String toEmail, String bookingReference, String vehicleSummary, String pickupDate, String returnDate);

    void sendBookingCancellationEmail(String toEmail, String bookingReference, String reason);
}
