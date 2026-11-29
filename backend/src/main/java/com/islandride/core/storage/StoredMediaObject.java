package com.islandride.core.storage;

public record StoredMediaObject(
        String storageKey,
        String originalFilename,
        String contentType,
        long fileSizeBytes,
        MediaVisibility visibility
) {}

