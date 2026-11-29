package com.islandride.core.storage;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class ClamAvAndDevMockScannerTest {

    private static final String EICAR_TEST_STRING =
            "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";

    @Test
    @DisplayName("DevMock scanner flags clean content as CLEAN")
    void devMockCleanFile() {
        DevMockAntivirusScanner scanner = new DevMockAntivirusScanner();
        assertTrue(scanner.isAvailable());
        assertEquals("DevMock-Scanner", scanner.getScannerName());

        byte[] cleanContent = "Normal document content without any malware signatures".getBytes(StandardCharsets.UTF_8);
        ScanResult result = scanner.scan(cleanContent, "sample-doc.pdf");

        assertEquals(ScanStatus.CLEAN, result.status());
        assertTrue(result.isClean());
        assertNull(result.threatName());
        assertEquals("DevMock-Scanner", result.scannerName());
    }

    @Test
    @DisplayName("DevMock scanner detects EICAR standard test signature")
    void devMockDetectsEicar() {
        DevMockAntivirusScanner scanner = new DevMockAntivirusScanner();
        byte[] eicarBytes = EICAR_TEST_STRING.getBytes(StandardCharsets.US_ASCII);

        ScanResult result = scanner.scan(eicarBytes, "eicar-test.com");

        assertEquals(ScanStatus.INFECTED, result.status());
        assertFalse(result.isClean());
        assertEquals("Eicar-Test-Signature", result.threatName());
        assertTrue(result.message().contains("Eicar-Test-Signature"));
    }

    @Test
    @DisplayName("DevMock scanner simulates scanner failure on keyword in content")
    void devMockSimulatesFailureOnContent() {
        DevMockAntivirusScanner scanner = new DevMockAntivirusScanner();
        byte[] content = "SIMULATED_SCANNER_FAILURE".getBytes(StandardCharsets.UTF_8);

        ScanResult result = scanner.scan(content, "test.pdf");

        assertEquals(ScanStatus.FAILED, result.status());
        assertFalse(result.isClean());
        assertTrue(result.message().contains("Simulated scanner"));
    }

    @Test
    @DisplayName("DevMock scanner simulates scanner failure on filename")
    void devMockSimulatesFailureOnFilename() {
        DevMockAntivirusScanner scanner = new DevMockAntivirusScanner();
        byte[] content = new byte[]{1, 2, 3};

        ScanResult result = scanner.scan(content, "__FAIL_SCAN__.pdf");

        assertEquals(ScanStatus.FAILED, result.status());
        assertFalse(result.isClean());
        assertTrue(result.message().contains("Simulated scanner"));
    }

    @Test
    @DisplayName("ClamAV daemon scanner handles unreachable daemon gracefully")
    void clamAvDaemonUnreachableHandledGracefully() {
        // Point to an unreachable port
        ClamAvAntivirusScanner scanner = new ClamAvAntivirusScanner("127.0.0.1", 49151, 1000);

        // Ping should safely return false without throwing
        boolean available = scanner.isAvailable();
        assertFalse(available);

        // Scan should return FAILED without throwing
        byte[] bytes = new byte[]{1, 2, 3, 4};
        ScanResult result = scanner.scan(bytes, "test.pdf");

        assertEquals(ScanStatus.FAILED, result.status());
        assertFalse(result.isClean());
        assertTrue(result.message().contains("ClamAV"));
    }
}

