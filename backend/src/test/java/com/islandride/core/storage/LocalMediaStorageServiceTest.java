package com.islandride.core.storage;

import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class LocalMediaStorageServiceTest {

    @TempDir
    Path tempDir;

    private LocalMediaStorageService storageService;
    private static final String TEST_SECRET = "super-secret-key-for-local-storage-tests-1234567890";

    @BeforeEach
    void setUp() {
        storageService = new LocalMediaStorageService(
                tempDir.toString(),
                5242880L,
                5242880L,
                TEST_SECRET
        );
    }

    private static final byte[] VALID_JPEG = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F', 0, 1, 1, 0, 0, 1};
    private static final byte[] VALID_PDF = "%PDF-1.4\n%sample valid pdf content\n%%EOF".getBytes(java.nio.charset.StandardCharsets.UTF_8);

    @Test
    @DisplayName("Provider name is LOCAL")
    void providerName() {
        assertEquals("LOCAL", storageService.getProviderName());
    }

    @Test
    @DisplayName("Store and retrieve public image")
    void storeAndRetrievePublicImage() {
        MockMultipartFile file = new MockMultipartFile(
                "image", "photo.jpg", "image/jpeg", VALID_JPEG
        );

        StoredMediaObject stored = storageService.storeImage("vehicles/veh-100", file);
        assertNotNull(stored);
        assertNotNull(stored.storageKey());
        assertTrue(stored.storageKey().startsWith("vehicles/veh-100/"));
        assertEquals("photo.jpg", stored.originalFilename());

        byte[] loaded = storageService.loadBytes(MediaVisibility.PUBLIC, stored.storageKey());
        assertArrayEquals(VALID_JPEG, loaded);
    }

    @Test
    @DisplayName("Store and retrieve private document")
    void storeAndRetrievePrivateDocument() {
        MockMultipartFile file = new MockMultipartFile(
                "document", "rc.pdf", "application/pdf", VALID_PDF
        );

        StoredMediaObject stored = storageService.storeDocument("vehicle-docs/veh-100", file);
        assertNotNull(stored);
        assertTrue(stored.storageKey().startsWith("vehicle-docs/veh-100/"));

        byte[] loaded = storageService.loadBytes(MediaVisibility.PRIVATE, stored.storageKey());
        assertArrayEquals(VALID_PDF, loaded);
    }

    @Test
    @DisplayName("Store in quarantine and promote to private storage")
    void storeQuarantineAndPromote() {
        MockMultipartFile file = new MockMultipartFile(
                "doc", "pending.pdf", "application/pdf", VALID_PDF
        );

        StoredMediaObject quarantined = storageService.storeQuarantined("quarantine-test", file);
        assertNotNull(quarantined);

        byte[] loadedQuarantine = storageService.loadBytes(MediaVisibility.QUARANTINE, quarantined.storageKey());
        assertArrayEquals(VALID_PDF, loadedQuarantine);

        String promotedKey = "vehicle-docs/veh-100/clean.pdf";
        storageService.promoteFromQuarantine(quarantined.storageKey(), MediaVisibility.PRIVATE, promotedKey);

        byte[] loadedPromoted = storageService.loadBytes(MediaVisibility.PRIVATE, promotedKey);
        assertArrayEquals(VALID_PDF, loadedPromoted);

        // Original in quarantine should no longer exist
        assertThrows(ResourceNotFoundException.class, () ->
                storageService.loadBytes(MediaVisibility.QUARANTINE, quarantined.storageKey()));
    }

    @Test
    @DisplayName("Reject path traversal attacks with ../")
    void rejectPathTraversalAttacks() {
        assertThrows(BusinessRuleException.class, () ->
                storageService.loadBytes(MediaVisibility.PUBLIC, "../../../etc/passwd"));

        assertThrows(BusinessRuleException.class, () ->
                storageService.loadBytes(MediaVisibility.PRIVATE, "sub/../../secret.txt"));

        assertThrows(BusinessRuleException.class, () ->
                storageService.loadBytes(MediaVisibility.QUARANTINE, "..\\windows\\system32"));
    }

    @Test
    @DisplayName("Signed access token generation and validation")
    void signedAccessTokenValidation() {
        String key = "vehicle-docs/veh-1/contract.pdf";
        String token = storageService.createSignedAccessToken(MediaVisibility.PRIVATE, key, 100L, Duration.ofMinutes(10));
        assertNotNull(token);
        assertTrue(token.contains("."));

        // Valid token
        assertTrue(storageService.verifySignedAccessToken(token, MediaVisibility.PRIVATE, key, 100L));

        // Tampered token (wrong key)
        assertFalse(storageService.verifySignedAccessToken(token, MediaVisibility.PRIVATE, "other.pdf", 100L));

        // Tampered token (wrong requester)
        assertFalse(storageService.verifySignedAccessToken(token, MediaVisibility.PRIVATE, key, 999L));

        // Presigned download URL contains token
        String presignedUrl = storageService.generatePresignedDownloadUrl(MediaVisibility.PRIVATE, key, Duration.ofMinutes(10));
        assertNotNull(presignedUrl);
        assertTrue(presignedUrl.contains("key="));
        assertTrue(presignedUrl.contains("token="));
    }

    @Test
    @DisplayName("Delete quietly removes file without throwing")
    void deleteQuietly() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "del.jpg", "image/jpeg", VALID_JPEG
        );
        StoredMediaObject stored = storageService.storeImage("temp", file);
        assertDoesNotThrow(() -> storageService.deleteQuietly(MediaVisibility.PUBLIC, stored.storageKey()));
        assertDoesNotThrow(() -> storageService.deleteQuietly(MediaVisibility.PUBLIC, "non-existent-key"));
    }
}
