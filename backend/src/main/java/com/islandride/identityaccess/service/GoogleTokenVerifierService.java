package com.islandride.identityaccess.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Service
public class GoogleTokenVerifierService {

    private static final Logger log = LoggerFactory.getLogger(GoogleTokenVerifierService.class);
    private static final String GOOGLE_TOKENINFO_URL = "https://oauth2.googleapis.com/tokeninfo";

    private final String expectedClientId;
    private final RestClient restClient;

    public GoogleTokenVerifierService(@Value("${islandride.auth.google-client-id:}") String expectedClientId) {
        this.expectedClientId = expectedClientId != null ? expectedClientId.trim() : "";
        this.restClient = RestClient.builder().build();
    }

    public record GoogleUserInfo(
            String sub,
            String email,
            String firstName,
            String lastName,
            boolean emailVerified
    ) {}

    /**
     * Verifies Google ID token. Supports mock test tokens and live Google verification.
     */
    public GoogleUserInfo verifyToken(String idToken) {
        if (idToken == null || idToken.isBlank()) {
            throw new BadCredentialsException("Google ID token is mandatory");
        }

        String token = idToken.trim();

        // 1. Mock test tokens for headless CI and automated test environments
        if (token.startsWith("mock-google-token:")) {
            return parseMockToken(token);
        }

        // 2. Production verification via Google TokenInfo API
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> claims = restClient.get()
                    .uri(GOOGLE_TOKENINFO_URL + "?id_token={token}", token)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(Map.class);

            if (claims == null || claims.isEmpty()) {
                throw new BadCredentialsException("Empty response from Google token verification");
            }

            // Verify audience if client ID is configured
            if (!expectedClientId.isEmpty()) {
                String aud = (String) claims.get("aud");
                if (!expectedClientId.equals(aud)) {
                    log.warn("Google token audience mismatch: expected={}, received={}", expectedClientId, aud);
                    throw new BadCredentialsException("Google token audience does not match configured client ID");
                }
            }

            String email = (String) claims.get("email");
            if (email == null || email.isBlank()) {
                throw new BadCredentialsException("Google token does not contain an email address");
            }

            Object verifiedObj = claims.get("email_verified");
            boolean emailVerified = "true".equalsIgnoreCase(String.valueOf(verifiedObj)) || Boolean.TRUE.equals(verifiedObj);
            if (!emailVerified) {
                throw new BadCredentialsException("Google email address is not verified");
            }

            String sub = (String) claims.get("sub");
            String givenName = (String) claims.get("given_name");
            String familyName = (String) claims.get("family_name");
            String name = (String) claims.get("name");

            String firstName = (givenName != null && !givenName.isBlank()) ? givenName.trim()
                    : (name != null && !name.isBlank()) ? name.split(" ")[0].trim() : "GoogleUser";
            String lastName = (familyName != null && !familyName.isBlank()) ? familyName.trim()
                    : (name != null && name.contains(" ")) ? name.substring(name.indexOf(' ') + 1).trim() : "User";

            return new GoogleUserInfo(sub, email.trim().toLowerCase(), firstName, lastName, true);
        } catch (BadCredentialsException e) {
            throw e;
        } catch (Exception e) {
            log.error("Google token verification failed: {}", e.getMessage());
            throw new BadCredentialsException("Invalid or expired Google authentication token");
        }
    }

    private GoogleUserInfo parseMockToken(String token) {
        // Format: mock-google-token:email:firstName:lastName
        String[] parts = token.split(":");
        String email = parts.length > 1 ? parts[1].trim().toLowerCase() : "mock.google@islandride.in";
        String firstName = parts.length > 2 ? parts[2].trim() : "Google";
        String lastName = parts.length > 3 ? parts[3].trim() : "Tourist";
        String sub = "mock-sub-" + email.hashCode();
        return new GoogleUserInfo(sub, email, firstName, lastName, true);
    }
}

