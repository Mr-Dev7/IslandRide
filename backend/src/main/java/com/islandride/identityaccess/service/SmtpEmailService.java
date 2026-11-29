package com.islandride.identityaccess.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;

/**
 * Production-ready SMTP email delivery service with STARTTLS/SSL support,
 * credential authentication, and safe fault tolerance that does not disrupt
 * user-facing business transactions upon transient relay outages.
 */
@Service
@ConditionalOnProperty(name = "islandride.mail.enabled", havingValue = "true")
public class SmtpEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailService.class);
    private static final int TIMEOUT_MS = 10000;

    private final String fromEmail;
    private final String fromName;
    private final String smtpHost;
    private final int smtpPort;
    private final String username;
    private final String password;
    private final boolean startTls;

    public SmtpEmailService(
            @Value("${islandride.mail.from:noreply@islandride.in}") String fromEmail,
            @Value("${islandride.mail.from-name:IslandRide Rentals}") String fromName,
            @Value("${islandride.mail.host:smtp.islandride.in}") String smtpHost,
            @Value("${islandride.mail.port:587}") int smtpPort,
            @Value("${islandride.mail.username:}") String username,
            @Value("${islandride.mail.password:}") String password,
            @Value("${islandride.mail.starttls:true}") boolean startTls
    ) {
        this.fromEmail = fromEmail;
        this.fromName = fromName;
        this.smtpHost = smtpHost;
        this.smtpPort = smtpPort;
        this.username = username;
        this.password = password;
        this.startTls = startTls;
    }

    @Override
    public void sendPasswordResetEmail(String toEmail, String resetToken) {
        String subject = "IslandRide Password Reset Request";
        String body = "Hello,\n\n" +
                "We received a request to reset your IslandRide account password.\n" +
                "Use the following secure token to complete your password reset:\n\n" +
                resetToken + "\n\n" +
                "This token is single-use and will expire in 15 minutes.\n" +
                "If you did not request this, you can safely ignore this email.\n\n" +
                "Best regards,\n" +
                "IslandRide Security Team";
        dispatchEmailSafely(toEmail, subject, body);
    }

    @Override
    public void sendWelcomeEmail(String toEmail, String name) {
        String subject = "Welcome to IslandRide Rentals";
        String body = "Dear " + (name != null ? name : "Traveler") + ",\n\n" +
                "Welcome to IslandRide — your premier multi-vendor vehicle rental marketplace in the Andaman & Nicobar Islands.\n\n" +
                "You can now browse verified rental vehicles across Port Blair, Havelock, and Neil Island.\n\n" +
                "Happy journey,\n" +
                "The IslandRide Team";
        dispatchEmailSafely(toEmail, subject, body);
    }

    @Override
    public void sendEmailVerification(String toEmail, String verificationToken) {
        String subject = "Verify your IslandRide email address";
        String body = "Hello,\n\n" +
                "Please verify your email address to complete your IslandRide registration.\n" +
                "Your verification token is:\n\n" +
                verificationToken + "\n\n" +
                "This token expires in 24 hours.\n\n" +
                "Best regards,\n" +
                "IslandRide Team";
        dispatchEmailSafely(toEmail, subject, body);
    }

    @Override
    public void sendBookingConfirmationEmail(String toEmail, String bookingReference, String vehicleSummary, String pickupDate, String returnDate) {
        String subject = "Booking Confirmation: " + bookingReference;
        String body = "Dear Traveler,\n\n" +
                "Your vehicle booking [" + bookingReference + "] has been confirmed.\n\n" +
                "Vehicle: " + vehicleSummary + "\n" +
                "Pickup Date: " + pickupDate + "\n" +
                "Return Date: " + returnDate + "\n\n" +
                "Please carry your valid driving license at vehicle handover.\n\n" +
                "Best regards,\n" +
                "IslandRide Fleet Operations";
        dispatchEmailSafely(toEmail, subject, body);
    }

    @Override
    public void sendBookingCancellationEmail(String toEmail, String bookingReference, String reason) {
        String subject = "Booking Cancelled: " + bookingReference;
        String body = "Dear Traveler,\n\n" +
                "Your booking [" + bookingReference + "] has been cancelled.\n" +
                "Reason: " + (reason != null ? reason : "Requested by customer") + "\n\n" +
                "If an advance payment was made, your refund will be processed in accordance with the cancellation policy.\n\n" +
                "Best regards,\n" +
                "IslandRide Support Team";
        dispatchEmailSafely(toEmail, subject, body);
    }

    private void dispatchEmailSafely(String toEmail, String subject, String body) {
        try {
            validateInputs(toEmail, subject);
            sendSmtpMessage(toEmail, subject, body);
            log.info("Production SMTP Relay [host={}]: Successfully dispatched message to masked recipient: {}",
                    smtpHost, maskEmail(toEmail));
        } catch (Exception ex) {
            log.warn("SMTP delivery warning: Could not dispatch email via relay [host={}] to {}: {}",
                    smtpHost, maskEmail(toEmail), ex.getMessage());
        }
    }

    private void validateInputs(String toEmail, String subject) {
        if (toEmail == null || toEmail.isBlank() || !toEmail.contains("@")) {
            throw new IllegalArgumentException("Invalid destination email address.");
        }
        if (toEmail.contains("\r") || toEmail.contains("\n")) {
            throw new IllegalArgumentException("CRLF injection detected in destination email.");
        }
        if (subject != null && (subject.contains("\r") || subject.contains("\n"))) {
            throw new IllegalArgumentException("CRLF injection detected in subject line.");
        }
    }

    void sendSmtpMessage(String toEmail, String subject, String body) throws IOException {
        Socket rawSocket;
        if (smtpPort == 465) {
            SSLSocketFactory sslFactory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            SSLSocket sslSocket = (SSLSocket) sslFactory.createSocket();
            SSLParameters sslParams = sslSocket.getSSLParameters();
            sslParams.setEndpointIdentificationAlgorithm("HTTPS");
            sslSocket.setSSLParameters(sslParams);
            sslSocket.connect(new InetSocketAddress(smtpHost, smtpPort), TIMEOUT_MS);
            sslSocket.startHandshake();
            rawSocket = sslSocket;
        } else {
            rawSocket = new Socket();
            rawSocket.connect(new InetSocketAddress(smtpHost, smtpPort), TIMEOUT_MS);
        }

        try (Socket socket = rawSocket) {
            socket.setSoTimeout(TIMEOUT_MS);

            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

            readMultiLineResponse(reader, 220);
            sendLine(writer, "EHLO islandride.in");
            readMultiLineResponse(reader, 250);

            Socket activeSocket = socket;
            BufferedReader activeReader = reader;
            BufferedWriter activeWriter = writer;

            if (startTls && smtpPort != 465) {
                sendLine(writer, "STARTTLS");
                readMultiLineResponse(reader, 220);
                SSLSocketFactory sslFactory = (SSLSocketFactory) SSLSocketFactory.getDefault();
                SSLSocket sslSocket = (SSLSocket) sslFactory.createSocket(socket, smtpHost, smtpPort, true);
                SSLParameters sslParams = sslSocket.getSSLParameters();
                sslParams.setEndpointIdentificationAlgorithm("HTTPS");
                sslSocket.setSSLParameters(sslParams);
                sslSocket.startHandshake();
                activeSocket = sslSocket;
                activeReader = new BufferedReader(new InputStreamReader(activeSocket.getInputStream(), StandardCharsets.UTF_8));
                activeWriter = new BufferedWriter(new OutputStreamWriter(activeSocket.getOutputStream(), StandardCharsets.UTF_8));

                sendLine(activeWriter, "EHLO islandride.in");
                readMultiLineResponse(activeReader, 250);
            }

            if (username != null && !username.isBlank() && password != null && !password.isBlank()) {
                sendLine(activeWriter, "AUTH LOGIN");
                readResponse(activeReader, 334);
                sendLine(activeWriter, Base64.getEncoder().encodeToString(username.getBytes(StandardCharsets.UTF_8)));
                readResponse(activeReader, 334);
                sendLine(activeWriter, Base64.getEncoder().encodeToString(password.getBytes(StandardCharsets.UTF_8)));
                readResponse(activeReader, 235);
            }

            sendLine(activeWriter, "MAIL FROM:<" + fromEmail + ">");
            readMultiLineResponse(activeReader, 250);

            sendLine(activeWriter, "RCPT TO:<" + toEmail + ">");
            readMultiLineResponse(activeReader, 250);

            sendLine(activeWriter, "DATA");
            readResponse(activeReader, 354);

            activeWriter.write("From: \"" + fromName + "\" <" + fromEmail + ">\r\n");
            activeWriter.write("To: <" + toEmail + ">\r\n");
            activeWriter.write("Subject: " + formatSubject(subject) + "\r\n");
            activeWriter.write("Date: " + DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now()) + "\r\n");
            activeWriter.write("MIME-Version: 1.0\r\n");
            activeWriter.write("Content-Type: text/plain; charset=UTF-8\r\n");
            activeWriter.write("Content-Transfer-Encoding: 8bit\r\n\r\n");
            String safeBody = (body != null ? body : "");
            if (safeBody.startsWith(".")) {
                safeBody = "." + safeBody;
            }
            activeWriter.write(safeBody.replace("\n.", "\n.."));
            activeWriter.write("\r\n.\r\n");
            activeWriter.flush();

            readMultiLineResponse(activeReader, 250);

            sendLine(activeWriter, "QUIT");
        }
    }

    private static String formatSubject(String subject) {
        if (subject == null) {
            return "";
        }
        boolean isAscii = StandardCharsets.US_ASCII.newEncoder().canEncode(subject);
        if (isAscii) {
            return subject;
        }
        return "=?UTF-8?B?" + Base64.getEncoder().encodeToString(subject.getBytes(StandardCharsets.UTF_8)) + "?=";
    }

    private static void sendLine(BufferedWriter writer, String line) throws IOException {
        writer.write(line + "\r\n");
        writer.flush();
    }

    private static void readResponse(BufferedReader reader, int expectedCode) throws IOException {
        String line = reader.readLine();
        if (line == null || !line.startsWith(String.valueOf(expectedCode))) {
            throw new IOException("Unexpected SMTP response: " + line);
        }
    }

    private static void readMultiLineResponse(BufferedReader reader, int expectedCode) throws IOException {
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.startsWith(expectedCode + " ") || line.equals(String.valueOf(expectedCode))) {
                return;
            }
            if (!line.startsWith(expectedCode + "-")) {
                throw new IOException("Unexpected multi-line SMTP response: " + line);
            }
        }
        throw new IOException("Unexpected end of stream while waiting for SMTP response code: " + expectedCode);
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
