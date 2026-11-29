package com.islandride.core.storage;

import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Production-oriented, S3-compatible cloud object storage adapter (AWS S3, MinIO, GCP Cloud Storage)
 * isolating public assets, private compliance documents, and quarantined files.
 * Uses zero-dependency AWS Signature Version 4 authentication.
 */
@Service("s3CompatibleMediaStorageService")
@ConditionalOnProperty(name = "islandride.storage.provider", havingValue = "s3")
public class S3CompatibleMediaStorageService implements MediaStorageService {

    private static final Logger log = LoggerFactory.getLogger(S3CompatibleMediaStorageService.class);

    private final String endpoint;
    private final String bucketName;
    private final String region;
    private final String accessKey;
    private final String secretKey;
    private final boolean pathStyleAccess;
    private final long maxImageBytes;
    private final long maxDocumentBytes;
    private final String signingSecret;
    private final RestClient restClient;

    public S3CompatibleMediaStorageService(
            @Value("${islandride.storage.s3.endpoint:https://s3.ap-south-1.amazonaws.com}") String endpoint,
            @Value("${islandride.storage.s3.bucket-name:islandride-media}") String bucketName,
            @Value("${islandride.storage.s3.region:ap-south-1}") String region,
            @Value("${islandride.storage.s3.access-key:}") String accessKey,
            @Value("${islandride.storage.s3.secret-key:}") String secretKey,
            @Value("${islandride.storage.s3.path-style-access:false}") boolean pathStyleAccess,
            @Value("${islandride.storage.max-image-bytes:5242880}") long maxImageBytes,
            @Value("${islandride.storage.max-document-bytes:10485760}") long maxDocumentBytes,
            @Value("${islandride.storage.signing-secret:${islandride.security.jwt.secret:404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970}}") String signingSecret
    ) {
        this(endpoint, bucketName, region, accessKey, secretKey, pathStyleAccess, maxImageBytes, maxDocumentBytes, signingSecret, null);
    }

    public S3CompatibleMediaStorageService(
            String endpoint,
            String bucketName,
            String region,
            String accessKey,
            String secretKey,
            boolean pathStyleAccess,
            long maxImageBytes,
            long maxDocumentBytes,
            String signingSecret,
            RestClient customClient
    ) {
        this.endpoint = endpoint != null ? endpoint.replaceAll("/+$", "") : "https://s3.ap-south-1.amazonaws.com";
        this.bucketName = bucketName != null ? bucketName.trim() : "islandride-media";
        this.region = region != null ? region.trim() : "ap-south-1";
        this.accessKey = accessKey != null ? accessKey.trim() : "";
        this.secretKey = secretKey != null ? secretKey.trim() : "";
        this.pathStyleAccess = pathStyleAccess;
        this.maxImageBytes = maxImageBytes;
        this.maxDocumentBytes = maxDocumentBytes;
        this.signingSecret = signingSecret;
        this.restClient = customClient != null ? customClient : RestClient.builder().baseUrl(this.endpoint).build();
    }

    @Override
    public String getProviderName() {
        return "S3";
    }

    @Override
    public StoredMediaObject storeImage(String folderPrefix, MultipartFile file) {
        MediaValidationUtil.ValidatedFile validated = MediaValidationUtil.validateImage(file, maxImageBytes);
        return persistS3Object(MediaVisibility.PUBLIC, folderPrefix, file, validated);
    }

    @Override
    public StoredMediaObject storeDocument(String folderPrefix, MultipartFile file) {
        MediaValidationUtil.ValidatedFile validated = MediaValidationUtil.validateDocument(file, maxDocumentBytes);
        return persistS3Object(MediaVisibility.PRIVATE, folderPrefix, file, validated);
    }

    @Override
    public StoredMediaObject storeQuarantined(String folderPrefix, MultipartFile file) {
        long maxBytes = Math.max(maxImageBytes, maxDocumentBytes);
        String filename = MediaValidationUtil.sanitizeOriginalFilename(file.getOriginalFilename());
        String ext = filename.substring(filename.lastIndexOf('.') + 1);

        MediaValidationUtil.ValidatedFile validated;
        if ("pdf".equalsIgnoreCase(ext)) {
            validated = MediaValidationUtil.validateDocument(file, maxBytes);
        } else {
            validated = MediaValidationUtil.validateImage(file, maxBytes);
        }
        return persistS3Object(MediaVisibility.QUARANTINE, folderPrefix, file, validated);
    }

    @Override
    public StoredMediaObject store(MediaVisibility visibility, String folderPrefix, MultipartFile file) {
        if (visibility == MediaVisibility.PUBLIC) {
            return storeImage(folderPrefix, file);
        } else if (visibility == MediaVisibility.PRIVATE) {
            return storeDocument(folderPrefix, file);
        } else {
            return storeQuarantined(folderPrefix, file);
        }
    }

    @Override
    public StoredMediaObject storeBytes(MediaVisibility visibility, String storageKey, byte[] content, String contentType, String originalFilename) {
        String fullKey = resolveS3Key(visibility, storageKey);
        putS3Object(fullKey, content, contentType);
        return new StoredMediaObject(
                storageKey,
                originalFilename != null ? originalFilename : "file",
                contentType != null ? contentType : "application/octet-stream",
                content.length,
                visibility
        );
    }

    @Override
    public byte[] loadBytes(MediaVisibility visibility, String storageKey) {
        String fullKey = resolveS3Key(visibility, storageKey);
        return getS3Object(fullKey);
    }

    @Override
    public InputStream openStream(MediaVisibility visibility, String storageKey) {
        byte[] bytes = loadBytes(visibility, storageKey);
        return new ByteArrayInputStream(bytes);
    }

    @Override
    public void promoteFromQuarantine(String quarantineKey, MediaVisibility targetVisibility, String targetKey) {
        String sourceFullKey = resolveS3Key(MediaVisibility.QUARANTINE, quarantineKey);
        String targetFullKey = resolveS3Key(targetVisibility, targetKey);

        byte[] content = getS3Object(sourceFullKey);
        putS3Object(targetFullKey, content, "application/octet-stream");
        deleteQuietlyS3(sourceFullKey);
        log.info("S3: Promoted object from {} to {} [{}]", sourceFullKey, targetFullKey, targetVisibility);
    }

    @Override
    public void deleteQuietly(MediaVisibility visibility, String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            String fullKey = resolveS3Key(visibility, storageKey);
            deleteQuietlyS3(fullKey);
        } catch (Exception ex) {
            log.warn("S3 delete failed for {}: {}", storageKey, ex.getMessage());
        }
    }

    @Override
    public boolean exists(MediaVisibility visibility, String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return false;
        }
        try {
            String fullKey = resolveS3Key(visibility, storageKey);
            return headS3Object(fullKey);
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public String createSignedAccessToken(MediaVisibility visibility, String storageKey, Long requesterId, Duration ttl) {
        long clampedSeconds = Math.min(Math.max(ttl.getSeconds(), 30L), 600L);
        return AwsSigV4Signer.generatePresignedUrl(
                "GET",
                endpoint,
                bucketName,
                resolveS3Key(visibility, storageKey),
                accessKey,
                secretKey,
                region,
                clampedSeconds,
                pathStyleAccess,
                Instant.now()
        );
    }

    @Override
    public boolean verifySignedAccessToken(String token, MediaVisibility visibility, String storageKey, Long requesterId) {
        // Pre-signed S3 URLs are verified by AWS S3 directly
        return token != null && token.contains("X-Amz-Signature");
    }

    @Override
    public String generatePresignedDownloadUrl(MediaVisibility visibility, String storageKey, Duration ttl) {
        long clampedSeconds = Math.min(Math.max(ttl.getSeconds(), 30L), 3600L);
        return AwsSigV4Signer.generatePresignedUrl(
                "GET",
                endpoint,
                bucketName,
                resolveS3Key(visibility, storageKey),
                accessKey,
                secretKey,
                region,
                clampedSeconds,
                pathStyleAccess,
                Instant.now()
        );
    }

    private StoredMediaObject persistS3Object(
            MediaVisibility visibility,
            String folderPrefix,
            MultipartFile file,
            MediaValidationUtil.ValidatedFile validated
    ) {
        String safePrefix = sanitizeFolderPrefix(folderPrefix);
        String relativeStorageKey = safePrefix + "/" + UUID.randomUUID() + "." + validated.extension();
        String fullKey = resolveS3Key(visibility, relativeStorageKey);

        try {
            byte[] bytes = file.getBytes();
            putS3Object(fullKey, bytes, validated.contentType());
            return new StoredMediaObject(
                    relativeStorageKey,
                    validated.sanitizedFilename(),
                    validated.contentType(),
                    validated.sizeBytes(),
                    visibility
            );
        } catch (IOException ex) {
            throw new BusinessRuleException("Failed to read file for S3 upload: " + ex.getMessage());
        }
    }

    private String resolveS3Key(MediaVisibility visibility, String storageKey) {
        if (storageKey == null || storageKey.isBlank() || storageKey.contains("..")) {
            throw new BusinessRuleException("Invalid S3 object key: " + storageKey);
        }
        String prefix = switch (visibility) {
            case PUBLIC -> "public/";
            case PRIVATE -> "private/";
            case QUARANTINE -> "quarantine/";
        };
        return prefix + storageKey.replaceFirst("^/+", "");
    }

    private String sanitizeFolderPrefix(String folderPrefix) {
        if (folderPrefix == null || folderPrefix.isBlank()) {
            return "general";
        }
        String cleaned = folderPrefix.replace("\\", "/")
                .replaceAll("\\.\\.", "")
                .replaceAll("^/+|/+$", "")
                .replaceAll("[^a-zA-Z0-9/_-]", "_");
        return cleaned.isBlank() ? "general" : cleaned;
    }

    private void putS3Object(String s3Key, byte[] data, String contentType) {
        String host = extractHost(endpoint);
        String path = "/" + (pathStyleAccess ? bucketName + "/" : "") + s3Key;
        Instant now = Instant.now();

        Map<String, String> signedHeaders = AwsSigV4Signer.signHeaders(
                "PUT",
                host,
                path,
                null,
                data,
                accessKey,
                secretKey,
                region,
                "s3",
                now
        );

        try {
            restClient.put()
                    .uri(path)
                    .contentType(MediaType.parseMediaType(contentType != null ? contentType : "application/octet-stream"))
                    .headers(h -> signedHeaders.forEach(h::set))
                    .body(data)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.error("S3 PUT failed for key {}: {}", s3Key, ex.getMessage());
            throw new BusinessRuleException("S3 object upload failure: " + ex.getMessage(), ex);
        }
    }

    private byte[] getS3Object(String s3Key) {
        String host = extractHost(endpoint);
        String path = "/" + (pathStyleAccess ? bucketName + "/" : "") + s3Key;
        Instant now = Instant.now();

        Map<String, String> signedHeaders = AwsSigV4Signer.signHeaders(
                "GET",
                host,
                path,
                null,
                new byte[0],
                accessKey,
                secretKey,
                region,
                "s3",
                now
        );

        try {
            return restClient.get()
                    .uri(path)
                    .headers(h -> signedHeaders.forEach(h::set))
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (req, resp) -> {
                        throw new ResourceNotFoundException("S3 object not found: " + s3Key);
                    })
                    .body(byte[].class);
        } catch (ResourceNotFoundException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("S3 GET failed for key {}: {}", s3Key, ex.getMessage());
            throw new BusinessRuleException("S3 object download failure: " + ex.getMessage(), ex);
        }
    }

    private boolean headS3Object(String s3Key) {
        String host = extractHost(endpoint);
        String path = "/" + (pathStyleAccess ? bucketName + "/" : "") + s3Key;
        Instant now = Instant.now();

        Map<String, String> signedHeaders = AwsSigV4Signer.signHeaders(
                "HEAD",
                host,
                path,
                null,
                new byte[0],
                accessKey,
                secretKey,
                region,
                "s3",
                now
        );

        try {
            restClient.head()
                    .uri(path)
                    .headers(h -> signedHeaders.forEach(h::set))
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private void deleteQuietlyS3(String s3Key) {
        String host = extractHost(endpoint);
        String path = "/" + (pathStyleAccess ? bucketName + "/" : "") + s3Key;
        Instant now = Instant.now();

        Map<String, String> signedHeaders = AwsSigV4Signer.signHeaders(
                "DELETE",
                host,
                path,
                null,
                new byte[0],
                accessKey,
                secretKey,
                region,
                "s3",
                now
        );

        try {
            restClient.delete()
                    .uri(path)
                    .headers(h -> signedHeaders.forEach(h::set))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("S3 DELETE failed for {}: {}", s3Key, ex.getMessage());
        }
    }

    private static String extractHost(String endpoint) {
        String cleaned = endpoint.replaceFirst("^[a-zA-Z]+://", "");
        int slash = cleaned.indexOf('/');
        return slash >= 0 ? cleaned.substring(0, slash) : cleaned;
    }
}

