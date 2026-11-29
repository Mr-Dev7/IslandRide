package com.islandride.core.storage;

import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * Local filesystem implementation of MediaStorageService isolating public images,
 * private documents, and quarantined uploads under distinct directories with
 * path traversal protection and signed access tokens.
 */
@Service("localMediaStorageService")
@ConditionalOnProperty(name = "islandride.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalMediaStorageService implements MediaStorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalMediaStorageService.class);
    private static final String HMAC_ALG = "HmacSHA256";

    private final Path publicRoot;
    private final Path privateRoot;
    private final Path quarantineRoot;
    private final long maxImageBytes;
    private final long maxDocumentBytes;
    private final byte[] signingSecretBytes;

    public LocalMediaStorageService(
            @Value("${islandride.storage.local-root:./storage}") String localRoot,
            @Value("${islandride.storage.max-image-bytes:5242880}") long maxImageBytes,
            @Value("${islandride.storage.max-document-bytes:10485760}") long maxDocumentBytes,
            @Value("${islandride.storage.signing-secret:${islandride.security.jwt.secret:404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970}}") String signingSecret
    ) {
        Path base = Paths.get(localRoot).toAbsolutePath().normalize();
        this.publicRoot = base.resolve("public").normalize();
        this.privateRoot = base.resolve("private").normalize();
        this.quarantineRoot = base.resolve("quarantine").normalize();
        this.maxImageBytes = maxImageBytes;
        this.maxDocumentBytes = maxDocumentBytes;
        this.signingSecretBytes = signingSecret.getBytes(StandardCharsets.UTF_8);

        try {
            Files.createDirectories(this.publicRoot);
            Files.createDirectories(this.privateRoot);
            Files.createDirectories(this.quarantineRoot);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to initialize media storage directories", ex);
        }
    }

    @Override
    public String getProviderName() {
        return "LOCAL";
    }

    @Override
    public StoredMediaObject storeImage(String folderPrefix, MultipartFile file) {
        MediaValidationUtil.ValidatedFile validated = MediaValidationUtil.validateImage(file, maxImageBytes);
        return persistFile(MediaVisibility.PUBLIC, folderPrefix, file, validated);
    }

    @Override
    public StoredMediaObject storeDocument(String folderPrefix, MultipartFile file) {
        MediaValidationUtil.ValidatedFile validated = MediaValidationUtil.validateDocument(file, maxDocumentBytes);
        return persistFile(MediaVisibility.PRIVATE, folderPrefix, file, validated);
    }

    @Override
    public StoredMediaObject storeQuarantined(String folderPrefix, MultipartFile file) {
        // Quarantine accepts either images or documents subject to size limit
        long maxBytes = Math.max(maxImageBytes, maxDocumentBytes);
        String filename = MediaValidationUtil.sanitizeOriginalFilename(file.getOriginalFilename());
        String ext = filename.substring(filename.lastIndexOf('.') + 1);

        MediaValidationUtil.ValidatedFile validated;
        if ("pdf".equalsIgnoreCase(ext)) {
            validated = MediaValidationUtil.validateDocument(file, maxBytes);
        } else {
            validated = MediaValidationUtil.validateImage(file, maxBytes);
        }
        return persistFile(MediaVisibility.QUARANTINE, folderPrefix, file, validated);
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
        Path target = resolveSafePath(visibility, storageKey);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
        } catch (IOException ex) {
            throw new BusinessRuleException("Failed to persist byte content to storage.");
        }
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
        Path target = resolveSafePath(visibility, storageKey);
        if (!Files.exists(target) || !Files.isRegularFile(target)) {
            throw new ResourceNotFoundException("Stored media object not found.");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new BusinessRuleException("Failed to read stored media content.");
        }
    }

    @Override
    public InputStream openStream(MediaVisibility visibility, String storageKey) {
        Path target = resolveSafePath(visibility, storageKey);
        if (!Files.exists(target) || !Files.isRegularFile(target)) {
            throw new ResourceNotFoundException("Stored media object not found.");
        }
        try {
            return Files.newInputStream(target);
        } catch (IOException ex) {
            throw new BusinessRuleException("Failed to open stream for stored media object.");
        }
    }

    @Override
    public void promoteFromQuarantine(String quarantineKey, MediaVisibility targetVisibility, String targetKey) {
        Path source = resolveSafePath(MediaVisibility.QUARANTINE, quarantineKey);
        if (!Files.exists(source) || !Files.isRegularFile(source)) {
            throw new ResourceNotFoundException("Quarantine file not found: " + quarantineKey);
        }
        Path target = resolveSafePath(targetVisibility, targetKey);
        try {
            Files.createDirectories(target.getParent());
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
            log.info("Promoted file from quarantine {} to {} [{}]", quarantineKey, targetKey, targetVisibility);
        } catch (IOException ex) {
            throw new BusinessRuleException("Failed to promote file from quarantine: " + ex.getMessage());
        }
    }

    @Override
    public void deleteQuietly(MediaVisibility visibility, String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            Path target = resolveSafePath(visibility, storageKey);
            Files.deleteIfExists(target);
        } catch (Exception ex) {
            log.warn("Could not delete media object {}: {}", storageKey, ex.getMessage());
        }
    }

    @Override
    public boolean exists(MediaVisibility visibility, String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return false;
        }
        try {
            Path target = resolveSafePath(visibility, storageKey);
            return Files.exists(target) && Files.isRegularFile(target);
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public String createSignedAccessToken(MediaVisibility visibility, String storageKey, Long requesterId, Duration ttl) {
        long clampedSeconds = Math.min(Math.max(ttl.getSeconds(), 30L), 600L);
        long exp = Instant.now().plusSeconds(clampedSeconds).getEpochSecond();
        String payload = visibility.name() + "|" + storageKey + "|" + (requesterId != null ? requesterId : 0L) + "|" + exp;
        String encodedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String signature = sign(encodedPayload);
        return encodedPayload + "." + signature;
    }

    @Override
    public boolean verifySignedAccessToken(String token, MediaVisibility visibility, String storageKey, Long requesterId) {
        if (token == null || !token.contains(".")) {
            return false;
        }
        String[] parts = token.split("\\.", 2);
        if (parts.length != 2) {
            return false;
        }
        String expectedSig = sign(parts[0]);
        if (!MessageDigest.isEqual(parts[1].getBytes(StandardCharsets.UTF_8), expectedSig.getBytes(StandardCharsets.UTF_8))) {
            return false;
        }
        String decoded = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
        String[] fields = decoded.split("\\|");
        if (fields.length != 4) {
            return false;
        }
        if (!visibility.name().equals(fields[0]) || !storageKey.equals(fields[1])) {
            return false;
        }
        String expectedRequester = String.valueOf(requesterId != null ? requesterId : 0L);
        if (!expectedRequester.equals(fields[2])) {
            return false;
        }
        try {
            long exp = Long.parseLong(fields[3]);
            return Instant.now().getEpochSecond() <= exp;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    @Override
    public String generatePresignedDownloadUrl(MediaVisibility visibility, String storageKey, Duration ttl) {
        String token = createSignedAccessToken(visibility, storageKey, null, ttl);
        return "/api/v1/media/download?key=" + storageKey + "&visibility=" + visibility.name() + "&token=" + token;
    }

    private StoredMediaObject persistFile(MediaVisibility visibility,
                                          String folderPrefix,
                                          MultipartFile file,
                                          MediaValidationUtil.ValidatedFile validated) {
        String safePrefix = sanitizeFolderPrefix(folderPrefix);
        String storageKey = safePrefix + "/" + UUID.randomUUID() + "." + validated.extension();
        Path target = resolveSafePath(visibility, storageKey);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, file.getBytes());
        } catch (IOException ex) {
            throw new BusinessRuleException("Failed to persist uploaded file.");
        }
        return new StoredMediaObject(
                storageKey,
                validated.sanitizedFilename(),
                validated.contentType(),
                validated.sizeBytes(),
                visibility
        );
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

    private Path resolveSafePath(MediaVisibility visibility, String storageKey) {
        if (storageKey == null || storageKey.isBlank() || storageKey.contains("..")) {
            throw new BusinessRuleException("Invalid media storage key.");
        }
        Path base;
        if (visibility == MediaVisibility.PUBLIC) {
            base = publicRoot;
        } else if (visibility == MediaVisibility.PRIVATE) {
            base = privateRoot;
        } else {
            base = quarantineRoot;
        }
        Path resolved = base.resolve(storageKey).normalize();
        if (!resolved.startsWith(base)) {
            throw new BusinessRuleException("Illegal media path traversal attempt.");
        }
        return resolved;
    }

    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(signingSecretBytes, HMAC_ALG));
            byte[] raw = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
            throw new IllegalStateException("Failed to compute HMAC media signature", ex);
        }
    }
}
