package com.islandride.core.storage;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class AwsSigV4Signer {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final DateTimeFormatter DATE_STAMP_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter AMZ_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private AwsSigV4Signer() {}

    public static String computeSha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = (data != null) ? md.digest(data) : md.digest(new byte[0]);
            return toHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed computing SHA-256 hash", ex);
        }
    }

    public static Map<String, String> signHeaders(
            String httpMethod,
            String host,
            String path,
            String query,
            byte[] payload,
            String accessKey,
            String secretKey,
            String region,
            String service,
            Instant requestTime
    ) {
        String dateStamp = DATE_STAMP_FORMAT.format(requestTime);
        String amzDate = AMZ_DATE_FORMAT.format(requestTime);
        String payloadHash = computeSha256Hex(payload);

        Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        headers.put("host", host);
        headers.put("x-amz-date", amzDate);
        headers.put("x-amz-content-sha256", payloadHash);

        StringBuilder canonicalHeaders = new StringBuilder();
        StringBuilder signedHeaders = new StringBuilder();
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            String lower = entry.getKey().toLowerCase(Locale.ROOT);
            canonicalHeaders.append(lower).append(":").append(entry.getValue().trim()).append("\n");
            if (!signedHeaders.isEmpty()) {
                signedHeaders.append(";");
            }
            signedHeaders.append(lower);
        }

        String canonicalRequest = httpMethod.toUpperCase(Locale.ROOT) + "\n"
                + normalizePath(path) + "\n"
                + (query != null ? query : "") + "\n"
                + canonicalHeaders
                + "\n"
                + signedHeaders
                + "\n"
                + payloadHash;

        String credentialScope = dateStamp + "/" + region + "/" + service + "/aws4_request";
        String stringToSign = "AWS4-HMAC-SHA256\n"
                + amzDate + "\n"
                + credentialScope + "\n"
                + computeSha256Hex(canonicalRequest.getBytes(StandardCharsets.UTF_8));

        byte[] signingKey = deriveSigningKey(secretKey, dateStamp, region, service);
        byte[] signature = hmacSha256(signingKey, stringToSign);
        String signatureHex = toHex(signature);

        String authorization = "AWS4-HMAC-SHA256 "
                + "Credential=" + accessKey + "/" + credentialScope + ", "
                + "SignedHeaders=" + signedHeaders + ", "
                + "Signature=" + signatureHex;

        Map<String, String> result = new LinkedHashMap<>();
        result.put("Host", host);
        result.put("x-amz-date", amzDate);
        result.put("x-amz-content-sha256", payloadHash);
        result.put("Authorization", authorization);
        return result;
    }

    public static String generatePresignedUrl(
            String httpMethod,
            String endpointUrl,
            String bucketName,
            String objectKey,
            String accessKey,
            String secretKey,
            String region,
            long expirySeconds,
            boolean pathStyle,
            Instant requestTime
    ) {
        String dateStamp = DATE_STAMP_FORMAT.format(requestTime);
        String amzDate = AMZ_DATE_FORMAT.format(requestTime);
        String credentialScope = dateStamp + "/" + region + "/s3/aws4_request";

        String host;
        String canonicalPath;
        String baseEndpoint = endpointUrl.replaceAll("/+$", "");

        if (pathStyle || bucketName == null || bucketName.isBlank()) {
            host = extractHost(baseEndpoint);
            canonicalPath = "/" + (bucketName != null && !bucketName.isBlank() ? bucketName + "/" : "") + urlEncodePath(objectKey);
        } else {
            String bareHost = extractHost(baseEndpoint);
            host = bucketName + "." + bareHost;
            canonicalPath = "/" + urlEncodePath(objectKey);
        }

        Map<String, String> queryParams = new TreeMap<>();
        queryParams.put("X-Amz-Algorithm", "AWS4-HMAC-SHA256");
        queryParams.put("X-Amz-Credential", urlEncode(accessKey + "/" + credentialScope));
        queryParams.put("X-Amz-Date", amzDate);
        queryParams.put("X-Amz-Expires", String.valueOf(expirySeconds));
        queryParams.put("X-Amz-SignedHeaders", "host");

        StringBuilder canonicalQuery = new StringBuilder();
        for (Map.Entry<String, String> entry : queryParams.entrySet()) {
            if (!canonicalQuery.isEmpty()) {
                canonicalQuery.append("&");
            }
            canonicalQuery.append(entry.getKey()).append("=").append(entry.getValue());
        }

        String canonicalHeaders = "host:" + host + "\n";
        String signedHeaders = "host";
        String payloadHash = "UNSIGNED-PAYLOAD";

        String canonicalRequest = httpMethod.toUpperCase(Locale.ROOT) + "\n"
                + canonicalPath + "\n"
                + canonicalQuery + "\n"
                + canonicalHeaders + "\n"
                + signedHeaders + "\n"
                + payloadHash;

        String stringToSign = "AWS4-HMAC-SHA256\n"
                + amzDate + "\n"
                + credentialScope + "\n"
                + computeSha256Hex(canonicalRequest.getBytes(StandardCharsets.UTF_8));

        byte[] signingKey = deriveSigningKey(secretKey, dateStamp, region, "s3");
        String signature = toHex(hmacSha256(signingKey, stringToSign));

        String scheme = baseEndpoint.startsWith("http://") ? "http://" : "https://";
        return scheme + host + canonicalPath + "?" + canonicalQuery + "&X-Amz-Signature=" + signature;
    }

    private static String extractHost(String endpoint) {
        String cleaned = endpoint.replaceFirst("^[a-zA-Z]+://", "");
        int slash = cleaned.indexOf('/');
        return slash >= 0 ? cleaned.substring(0, slash) : cleaned;
    }

    private static String normalizePath(String path) {
        if (path == null || path.isBlank()) {
            return "/";
        }
        return path.startsWith("/") ? path : "/" + path;
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String urlEncodePath(String path) {
        if (path == null || path.isBlank()) {
            return "";
        }
        String[] segments = path.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < segments.length; i++) {
            if (i > 0) sb.append("/");
            sb.append(urlEncode(segments[i]));
        }
        return sb.toString();
    }

    private static byte[] deriveSigningKey(String secretKey, String dateStamp, String region, String service) {
        byte[] kSecret = ("AWS4" + secretKey).getBytes(StandardCharsets.UTF_8);
        byte[] kDate = hmacSha256(kSecret, dateStamp);
        byte[] kRegion = hmacSha256(kDate, region);
        byte[] kService = hmacSha256(kRegion, service);
        return hmacSha256(kService, "aws4_request");
    }

    private static byte[] hmacSha256(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(key, HMAC_SHA256));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed calculating HMAC-SHA256", ex);
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b & 0xFF));
        }
        return sb.toString();
    }
}

