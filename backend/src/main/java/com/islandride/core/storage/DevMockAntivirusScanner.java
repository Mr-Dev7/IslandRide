package com.islandride.core.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class DevMockAntivirusScanner implements AntivirusScanner {

    private static final Logger log = LoggerFactory.getLogger(DevMockAntivirusScanner.class);
    private static final String SCANNER_NAME = "DevMock-Scanner";

    public static final String EICAR_SIGNATURE = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";
    public static final String SIMULATED_FAILURE_KEYWORD = "SIMULATED_SCANNER_FAILURE";
    public static final String SIMULATED_FAILURE_FILENAME = "__FAIL_SCAN__";

    @Override
    public String getScannerName() {
        return SCANNER_NAME;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public ScanResult scan(byte[] fileBytes, String filename) {
        long start = System.currentTimeMillis();
        String safeName = filename != null ? filename : "unknown";

        if (fileBytes == null) {
            return ScanResult.failed(SCANNER_NAME, "Cannot scan null file content", 0);
        }

        if (safeName.contains(SIMULATED_FAILURE_FILENAME)) {
            return ScanResult.failed(SCANNER_NAME, "Simulated scanner network connection failure", System.currentTimeMillis() - start);
        }

        String content = new String(fileBytes, StandardCharsets.ISO_8859_1);
        if (content.contains(EICAR_SIGNATURE)) {
            log.warn("DevMock scanner identified EICAR test threat in {}", safeName);
            return ScanResult.infected(SCANNER_NAME, "Eicar-Test-Signature", System.currentTimeMillis() - start);
        }

        if (content.contains(SIMULATED_FAILURE_KEYWORD)) {
            return ScanResult.failed(SCANNER_NAME, "Simulated scanner crash error", System.currentTimeMillis() - start);
        }

        return ScanResult.clean(SCANNER_NAME, "Clean: No threats detected by simulated engine", System.currentTimeMillis() - start);
    }

    @Override
    public ScanResult scan(InputStream fileStream, String filename) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            fileStream.transferTo(baos);
            return scan(baos.toByteArray(), filename);
        } catch (Exception ex) {
            return ScanResult.failed(SCANNER_NAME, "Failed reading input stream for mock scan: " + ex.getMessage(), 0);
        }
    }
}

