package com.islandride.core.storage;

import java.io.InputStream;

public interface AntivirusScanner {

    ScanResult scan(byte[] fileBytes, String filename);

    ScanResult scan(InputStream fileStream, String filename);

    boolean isAvailable();

    String getScannerName();
}

