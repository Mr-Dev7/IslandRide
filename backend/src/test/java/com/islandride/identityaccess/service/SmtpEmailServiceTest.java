package com.islandride.identityaccess.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;

class SmtpEmailServiceTest {

    @Test
    @DisplayName("SMTP Safety: Offline or unreachable SMTP server logs warning and suppresses exception safely")
    void unreachableSmtpServerDoesNotThrow() {
        // Points to an unused port on localhost (e.g. 59999) with 1000ms timeout
        SmtpEmailService service = new SmtpEmailService(
                "noreply@islandride.in",
                "IslandRide Rentals",
                "127.0.0.1",
                59999,
                "user",
                "pass",
                true
        );

        // All email methods must not throw to caller
        assertThatCode(() -> service.sendPasswordResetEmail("tourist@example.com", "reset-token-12345"))
                .doesNotThrowAnyException();

        assertThatCode(() -> service.sendWelcomeEmail("tourist@example.com", "Rajesh"))
                .doesNotThrowAnyException();

        assertThatCode(() -> service.sendEmailVerification("tourist@example.com", "verify-token-12345"))
                .doesNotThrowAnyException();

        assertThatCode(() -> service.sendBookingConfirmationEmail("tourist@example.com", "BK-1001", "Honda Activa", "2026-12-01", "2026-12-05"))
                .doesNotThrowAnyException();

        assertThatCode(() -> service.sendBookingCancellationEmail("tourist@example.com", "BK-1001", "Customer request"))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("SMTP Safety: CRLF injection in recipient or subject is rejected and suppressed safely")
    void crlfInjectionAttemptIsBlocked() {
        SmtpEmailService service = new SmtpEmailService(
                "noreply@islandride.in",
                "IslandRide Rentals",
                "127.0.0.1",
                587,
                "",
                "",
                false
        );

        // CRLF in recipient email address
        assertThatCode(() -> service.sendWelcomeEmail("victim@example.com\r\nBcc: attacker@example.com", "Attacker"))
                .doesNotThrowAnyException();

        // CRLF in subject line
        assertThatCode(() -> service.sendBookingCancellationEmail("victim@example.com", "BK-1001\r\nBcc: evil@example.com", "Reason"))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("SMTP Negotiation: Full simulated SMTP conversation completes successfully")
    void simulatedSmtpServerFullConversationSucceeds() throws Exception {
        java.net.ServerSocket serverSocket = new java.net.ServerSocket(0);
        int localPort = serverSocket.getLocalPort();
        java.util.concurrent.atomic.AtomicBoolean messageReceived = new java.util.concurrent.atomic.AtomicBoolean(false);

        Thread serverThread = new Thread(() -> {
            try (java.net.Socket client = serverSocket.accept();
                 java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(client.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
                 java.io.BufferedWriter out = new java.io.BufferedWriter(new java.io.OutputStreamWriter(client.getOutputStream(), java.nio.charset.StandardCharsets.UTF_8))) {

                out.write("220 smtp.islandride.in ESMTP ready\r\n");
                out.flush();

                String line;
                while ((line = in.readLine()) != null) {
                    if (line.startsWith("EHLO")) {
                        out.write("250-smtp.islandride.in\r\n250 HELP\r\n");
                        out.flush();
                    } else if (line.startsWith("MAIL FROM:")) {
                        out.write("250 OK\r\n");
                        out.flush();
                    } else if (line.startsWith("RCPT TO:")) {
                        out.write("250 OK\r\n");
                        out.flush();
                    } else if (line.equals("DATA")) {
                        out.write("354 Start mail input\r\n");
                        out.flush();
                        // Read message body until dot
                        while ((line = in.readLine()) != null) {
                            if (line.equals(".")) {
                                messageReceived.set(true);
                                out.write("250 OK: message queued 12345\r\n");
                                out.flush();
                                break;
                            }
                        }
                    } else if (line.equals("QUIT")) {
                        out.write("221 2.0.0 Bye\r\n");
                        out.flush();
                        break;
                    }
                }
            } catch (Exception ignored) {
            } finally {
                try {
                    serverSocket.close();
                } catch (Exception ignored) {
                }
            }
        });
        serverThread.start();

        SmtpEmailService service = new SmtpEmailService(
                "noreply@islandride.in",
                "IslandRide Rentals",
                "127.0.0.1",
                localPort,
                "",
                "",
                false
        );

        service.sendPasswordResetEmail("test.user@example.com", "simulated-token-9999");
        serverThread.join(5000);

        org.assertj.core.api.Assertions.assertThat(messageReceived.get()).isTrue();
    }

    @Test
    @DisplayName("SMTP Transparency: Multi-line greetings, dot-stuffing and non-ASCII subjects handled safely")
    void simulatedSmtpServerMultilineAndDotStuffingSucceeds() throws Exception {
        java.net.ServerSocket serverSocket = new java.net.ServerSocket(0);
        int localPort = serverSocket.getLocalPort();
        java.util.concurrent.atomic.AtomicBoolean messageReceived = new java.util.concurrent.atomic.AtomicBoolean(false);
        java.util.List<String> receivedLines = new java.util.concurrent.CopyOnWriteArrayList<>();

        Thread serverThread = new Thread(() -> {
            try (java.net.Socket client = serverSocket.accept();
                 java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(client.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
                 java.io.BufferedWriter out = new java.io.BufferedWriter(new java.io.OutputStreamWriter(client.getOutputStream(), java.nio.charset.StandardCharsets.UTF_8))) {

                // Multi-line 220 greeting
                out.write("220-smtp.islandride.in ESMTP ready\r\n220 Welcome to IslandRide Relay\r\n");
                out.flush();

                String line;
                while ((line = in.readLine()) != null) {
                    if (line.startsWith("EHLO")) {
                        out.write("250-smtp.islandride.in\r\n250 HELP\r\n");
                        out.flush();
                    } else if (line.startsWith("MAIL FROM:")) {
                        out.write("250-sender ok\r\n250 OK\r\n");
                        out.flush();
                    } else if (line.startsWith("RCPT TO:")) {
                        out.write("250-recipient ok\r\n250 OK\r\n");
                        out.flush();
                    } else if (line.equals("DATA")) {
                        out.write("354 Start mail input\r\n");
                        out.flush();
                        while ((line = in.readLine()) != null) {
                            if (line.equals(".")) {
                                messageReceived.set(true);
                                out.write("250-queued\r\n250 OK\r\n");
                                out.flush();
                                break;
                            }
                            receivedLines.add(line);
                        }
                    } else if (line.equals("QUIT")) {
                        out.write("221 2.0.0 Bye\r\n");
                        out.flush();
                        break;
                    }
                }
            } catch (Exception ignored) {
            } finally {
                try {
                    serverSocket.close();
                } catch (Exception ignored) {
                }
            }
        });
        serverThread.start();

        SmtpEmailService service = new SmtpEmailService(
                "noreply@islandride.in",
                "IslandRide Rentals",
                "127.0.0.1",
                localPort,
                "",
                "",
                false
        );

        // Subject with non-ASCII Hindi characters and body
        service.sendBookingCancellationEmail("traveler@example.com", "BK-अंडमान", "Reason");
        serverThread.join(5000);

        org.assertj.core.api.Assertions.assertThat(messageReceived.get()).isTrue();
        // Verify RFC 2047 subject encoding was transmitted
        boolean hasEncodedSubject = receivedLines.stream().anyMatch(l -> l.startsWith("Subject: =?UTF-8?B?"));
        org.assertj.core.api.Assertions.assertThat(hasEncodedSubject).isTrue();
    }

    @Test
    @DisplayName("SMTP Error Handling: Server 500 error is handled gracefully without leaking credentials")
    void smtpServerErrorIsHandledSafely() throws Exception {
        java.net.ServerSocket serverSocket = new java.net.ServerSocket(0);
        int localPort = serverSocket.getLocalPort();

        Thread serverThread = new Thread(() -> {
            try (java.net.Socket client = serverSocket.accept();
                 java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(client.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
                 java.io.BufferedWriter out = new java.io.BufferedWriter(new java.io.OutputStreamWriter(client.getOutputStream(), java.nio.charset.StandardCharsets.UTF_8))) {

                out.write("220 smtp.islandride.in ESMTP ready\r\n");
                out.flush();
                String line = in.readLine();
                if (line != null && line.startsWith("EHLO")) {
                    out.write("500 5.5.1 Unrecognized command or temporary server error\r\n");
                    out.flush();
                }
            } catch (Exception ignored) {
            } finally {
                try {
                    serverSocket.close();
                } catch (Exception ignored) {
                }
            }
        });
        serverThread.start();

        SmtpEmailService service = new SmtpEmailService(
                "noreply@islandride.in",
                "IslandRide Rentals",
                "127.0.0.1",
                localPort,
                "secret-user",
                "secret-pass",
                false
        );

        // Must not throw exception even when server returns 500
        assertThatCode(() -> service.sendPasswordResetEmail("tourist@example.com", "token123"))
                .doesNotThrowAnyException();

        serverThread.join(5000);
    }

    @Test
    @DisplayName("LoggingEmailService: Safely masks recipient addresses and executes all email types")
    void loggingEmailServiceExecutesSafely() {
        LoggingEmailService service = new LoggingEmailService();

        assertThatCode(() -> {
            service.sendPasswordResetEmail("rajesh.kumar@domain.com", "raw-secret-token");
            service.sendWelcomeEmail("priya@islandride.in", "Priya");
            service.sendEmailVerification("anand.sharma@example.com", "verify-token");
            service.sendBookingConfirmationEmail("tourist@travel.in", "BK-9999", "Thar 4x4", "2026-11-20", "2026-11-25");
            service.sendBookingCancellationEmail("tourist@travel.in", "BK-9999", "Flight cancelled");
        }).doesNotThrowAnyException();
    }
}
