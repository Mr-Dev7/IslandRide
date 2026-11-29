package com.islandride.core.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public class ClamAvAntivirusScanner implements AntivirusScanner {

    private static final Logger log = LoggerFactory.getLogger(ClamAvAntivirusScanner.class);
    private static final String SCANNER_NAME = "ClamAV-Daemon";
    private static final byte[] INSTREAM_COMMAND = "zINSTREAM\0".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PING_COMMAND = "zPING\0".getBytes(StandardCharsets.US_ASCII);

    private final String host;
    private final int port;
    private final int connectionTimeoutMs;
    private final int readTimeoutMs;
    private final int maxChunkSize;

    public ClamAvAntivirusScanner(String host, int port, int connectionTimeoutMs) {
        this(host, port, connectionTimeoutMs, 10000, 8192);
    }

    public ClamAvAntivirusScanner(String host, int port, int connectionTimeoutMs, int readTimeoutMs, int maxChunkSize) {
        this.host = host != null && !host.isBlank() ? host.trim() : "localhost";
        this.port = port > 0 ? port : 3310;
        this.connectionTimeoutMs = connectionTimeoutMs > 0 ? connectionTimeoutMs : 3000;
        this.readTimeoutMs = readTimeoutMs > 0 ? readTimeoutMs : 10000;
        this.maxChunkSize = maxChunkSize > 0 ? maxChunkSize : 8192;
    }

    @Override
    public String getScannerName() {
        return SCANNER_NAME;
    }

    @Override
    public boolean isAvailable() {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), connectionTimeoutMs);
            socket.setSoTimeout(readTimeoutMs);
            OutputStream out = socket.getOutputStream();
            out.write(PING_COMMAND);
            out.flush();

            byte[] buffer = new byte[32];
            int read = socket.getInputStream().read(buffer);
            if (read > 0) {
                String response = new String(buffer, 0, read, StandardCharsets.US_ASCII).trim();
                return response.contains("PONG");
            }
            return false;
        } catch (Exception ex) {
            log.debug("ClamAV daemon at {}:{} is not reachable: {}", host, port, ex.getMessage());
            return false;
        }
    }

    @Override
    public ScanResult scan(byte[] fileBytes, String filename) {
        if (fileBytes == null) {
            return ScanResult.failed(SCANNER_NAME, "Cannot scan null file content", 0);
        }
        return scan(new ByteArrayInputStream(fileBytes), filename);
    }

    @Override
    public ScanResult scan(InputStream fileStream, String filename) {
        long start = System.currentTimeMillis();
        String safeFilename = filename != null ? filename : "unknown_file";

        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), connectionTimeoutMs);
            socket.setSoTimeout(readTimeoutMs);

            OutputStream out = socket.getOutputStream();
            InputStream in = socket.getInputStream();

            // Send INSTREAM command
            out.write(INSTREAM_COMMAND);
            out.flush();

            // Stream chunks with 4-byte big-endian length prefix
            byte[] buffer = new byte[maxChunkSize];
            int read;
            ByteBuffer lengthBuffer = ByteBuffer.allocate(4);

            while ((read = fileStream.read(buffer)) != -1) {
                if (read > 0) {
                    lengthBuffer.clear();
                    lengthBuffer.putInt(read);
                    out.write(lengthBuffer.array());
                    out.write(buffer, 0, read);
                }
            }

            // Zero-length chunk indicates EOF
            lengthBuffer.clear();
            lengthBuffer.putInt(0);
            out.write(lengthBuffer.array());
            out.flush();

            // Read ClamAV response
            ByteArrayOutputStream responseBuffer = new ByteArrayOutputStream();
            int respByte;
            while ((respByte = in.read()) != -1) {
                if (respByte == 0 || respByte == '\n') {
                    break;
                }
                responseBuffer.write(respByte);
            }

            String response = responseBuffer.toString(StandardCharsets.US_ASCII).trim();
            long duration = System.currentTimeMillis() - start;
            log.debug("ClamAV scan response for {}: '{}' ({} ms)", safeFilename, response, duration);

            if (response.endsWith("OK")) {
                return ScanResult.clean(SCANNER_NAME, "Clean: No virus detected", duration);
            } else if (response.contains("FOUND")) {
                String threat = extractThreatName(response);
                log.warn("ClamAV detected threat in {}: {}", safeFilename, threat);
                return ScanResult.infected(SCANNER_NAME, threat, duration);
            } else {
                log.error("ClamAV unexpected response for {}: {}", safeFilename, response);
                return ScanResult.failed(SCANNER_NAME, "ClamAV error response: " + response, duration);
            }
        } catch (Exception ex) {
            long duration = System.currentTimeMillis() - start;
            log.error("ClamAV daemon scan failure for {} at {}:{}: {}", safeFilename, host, port, ex.getMessage());
            return ScanResult.failed(SCANNER_NAME, "ClamAV daemon unreachable or timed out: " + ex.getMessage(), duration);
        }
    }

    private String extractThreatName(String response) {
        // Form: "stream: Win.Test.EICAR_HDB-1 FOUND"
        int colonIdx = response.indexOf(':');
        int foundIdx = response.lastIndexOf("FOUND");
        if (colonIdx >= 0 && foundIdx > colonIdx) {
            return response.substring(colonIdx + 1, foundIdx).trim();
        }
        return "Unknown-Threat";
    }
}

