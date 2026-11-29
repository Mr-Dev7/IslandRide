package com.islandride.core.storage;

import java.time.Instant;

public record ScanResult(
        ScanStatus status,
        String scannerName,
        String threatName,
        String message,
        Instant scannedAt,
        long scanDurationMs
) {
    public static ScanResult clean(String scannerName, String message, long durationMs) {
        return new ScanResult(ScanStatus.CLEAN, scannerName, null, message, Instant.now(), durationMs);
    }

    public static ScanResult infected(String scannerName, String threatName, long durationMs) {
        return new ScanResult(ScanStatus.INFECTED, scannerName, threatName, "Threat detected: " + threatName, Instant.now(), durationMs);
    }

    public static ScanResult failed(String scannerName, String errorMessage, long durationMs) {
        return new ScanResult(ScanStatus.FAILED, scannerName, null, errorMessage, Instant.now(), durationMs);
    }

    public boolean isClean() {
        return status == ScanStatus.CLEAN;
    }
}

