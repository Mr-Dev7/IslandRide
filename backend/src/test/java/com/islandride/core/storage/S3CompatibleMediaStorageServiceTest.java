package com.islandride.core.storage;

import com.islandride.core.exception.BusinessRuleException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class S3CompatibleMediaStorageServiceTest {

    private S3CompatibleMediaStorageService s3Service;

    @BeforeEach
    void setUp() {
        org.springframework.web.client.RestClient restClient = org.springframework.web.client.RestClient.builder()
                .requestFactory(new org.springframework.http.client.SimpleClientHttpRequestFactory())
                .baseUrl("http://localhost:9000")
                .build();

        s3Service = new S3CompatibleMediaStorageService(
                "http://localhost:9000",
                "test-bucket",
                "us-east-1",
                "AKIAIOSFODNN7EXAMPLE",
                "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY",
                true,
                5242880L,
                5242880L,
                "test-media-signing-secret",
                restClient
        );
    }

    @Test
    @DisplayName("Provider name is S3")
    void providerName() {
        assertEquals("S3", s3Service.getProviderName());
    }

    @Test
    @DisplayName("AwsSigV4Signer builds proper Authorization header")
    void sigV4AuthHeader() {
        Instant testTime = Instant.parse("2026-01-01T12:00:00Z");

        Map<String, String> signed = AwsSigV4Signer.signHeaders(
                "GET",
                "localhost:9000",
                "/test-bucket/test-key.jpg",
                "",
                new byte[0],
                "AKIAIOSFODNN7EXAMPLE",
                "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY",
                "us-east-1",
                "s3",
                testTime
        );

        assertNotNull(signed);
        String authHeader = signed.get("Authorization");
        assertNotNull(authHeader);
        assertTrue(authHeader.startsWith("AWS4-HMAC-SHA256"));
        assertTrue(authHeader.contains("Credential=AKIAIOSFODNN7EXAMPLE/20260101/us-east-1/s3/aws4_request"));
        assertTrue(authHeader.contains("SignedHeaders="));
        assertTrue(authHeader.contains("Signature="));
    }

    @Test
    @DisplayName("AwsSigV4Signer builds pre-signed query string URL")
    void sigV4PreSignedQueryString() {
        Instant testTime = Instant.parse("2026-01-01T12:00:00Z");
        String preSignedUrl = AwsSigV4Signer.generatePresignedUrl(
                "GET",
                "http://localhost:9000",
                "test-bucket",
                "private/docs/doc-1.pdf",
                "AKIAIOSFODNN7EXAMPLE",
                "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY",
                "us-east-1",
                900L,
                true,
                testTime
        );

        assertNotNull(preSignedUrl);
        assertTrue(preSignedUrl.startsWith("http://localhost:9000/test-bucket/private/docs/doc-1.pdf?"));
        assertTrue(preSignedUrl.contains("X-Amz-Algorithm=AWS4-HMAC-SHA256"));
        assertTrue(preSignedUrl.contains("X-Amz-Credential="));
        assertTrue(preSignedUrl.contains("X-Amz-Expires=900"));
        assertTrue(preSignedUrl.contains("X-Amz-Signature="));
    }

    @Test
    @DisplayName("Pre-signed URL generation uses S3 signer")
    void s3PreSignedUrl() {
        String url = s3Service.generatePresignedDownloadUrl(MediaVisibility.PRIVATE, "vehicle-docs/doc-10.pdf", Duration.ofMinutes(30));
        assertNotNull(url);
        assertTrue(url.contains("X-Amz-Signature="));
        assertTrue(url.contains("private/vehicle-docs/doc-10.pdf"));
    }

    @Test
    @DisplayName("Rejects path traversal in S3 storage key")
    void rejectsPathTraversal() {
        assertThrows(BusinessRuleException.class, () ->
                s3Service.generatePresignedDownloadUrl(MediaVisibility.PRIVATE, "../secret.pdf", Duration.ofMinutes(5)));

        assertThrows(BusinessRuleException.class, () ->
                s3Service.generatePresignedDownloadUrl(MediaVisibility.PUBLIC, "foo/../../bar.jpg", Duration.ofMinutes(5)));
    }
}
