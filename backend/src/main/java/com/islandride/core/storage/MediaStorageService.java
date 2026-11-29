package com.islandride.core.storage;

import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.Duration;

/**
 * Storage abstraction decoupling domain services from underlying file persistence
 * (local filesystem in dev, S3-compatible private/public object storage in production).
 */
public interface MediaStorageService {

    String getProviderName();

    StoredMediaObject storeImage(String folderPrefix, MultipartFile file);

    StoredMediaObject storeDocument(String folderPrefix, MultipartFile file);

    StoredMediaObject storeQuarantined(String folderPrefix, MultipartFile file);

    StoredMediaObject store(MediaVisibility visibility, String folderPrefix, MultipartFile file);

    StoredMediaObject storeBytes(MediaVisibility visibility, String storageKey, byte[] content, String contentType, String originalFilename);

    byte[] loadBytes(MediaVisibility visibility, String storageKey);

    InputStream openStream(MediaVisibility visibility, String storageKey);

    void promoteFromQuarantine(String quarantineKey, MediaVisibility targetVisibility, String targetKey);

    void deleteQuietly(MediaVisibility visibility, String storageKey);

    boolean exists(MediaVisibility visibility, String storageKey);

    String createSignedAccessToken(MediaVisibility visibility, String storageKey, Long requesterId, Duration ttl);

    boolean verifySignedAccessToken(String token, MediaVisibility visibility, String storageKey, Long requesterId);

    String generatePresignedDownloadUrl(MediaVisibility visibility, String storageKey, Duration ttl);
}
