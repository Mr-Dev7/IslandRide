package com.islandride.core.storage;

import com.islandride.core.exception.BusinessRuleException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Strict media validation enforcing extension whitelists, declared MIME types,
 * size ceilings, and magic-byte header verification to block disguised payloads.
 */
public final class MediaValidationUtil {

    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> DOCUMENT_EXTENSIONS = Set.of("pdf", "jpg", "jpeg", "png");

    private static final Map<String, String> EXTENSION_TO_CANONICAL_MIME = Map.of(
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png",
            "webp", "image/webp",
            "pdf", "application/pdf"
    );

    private MediaValidationUtil() {}

    public static ValidatedFile validateImage(MultipartFile file, long maxBytes) {
        return validate(file, IMAGE_EXTENSIONS, maxBytes, "image");
    }

    public static ValidatedFile validateDocument(MultipartFile file, long maxBytes) {
        return validate(file, DOCUMENT_EXTENSIONS, maxBytes, "document");
    }

    private static ValidatedFile validate(MultipartFile file, Set<String> allowedExtensions, long maxBytes, String kind) {
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException("Uploaded " + kind + " file must not be empty.");
        }
        if (file.getSize() <= 0 || file.getSize() > maxBytes) {
            throw new BusinessRuleException("Uploaded " + kind + " file size must be between 1 byte and " + maxBytes + " bytes.");
        }

        String sanitizedName = sanitizeOriginalFilename(file.getOriginalFilename());
        String ext = extractExtension(sanitizedName);
        if (!allowedExtensions.contains(ext)) {
            throw new BusinessRuleException("Unsupported " + kind + " file extension '." + ext + "'. Allowed: " + allowedExtensions);
        }

        String expectedMime = EXTENSION_TO_CANONICAL_MIME.get(ext);
        String rawContentType = file.getContentType();
        if (rawContentType != null && !rawContentType.isBlank()) {
            String normalizedMime = rawContentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
            if (!isCompatibleMime(normalizedMime, expectedMime)) {
                throw new BusinessRuleException("Declared MIME type '" + normalizedMime + "' does not match allowed " + kind + " type.");
            }
        }

        byte[] header = readHeaderBytes(file);
        if (!matchesMagicBytes(header, ext)) {
            throw new BusinessRuleException("Uploaded " + kind + " content failed file signature verification.");
        }

        return new ValidatedFile(sanitizedName, ext, expectedMime, file.getSize());
    }

    public static String sanitizeOriginalFilename(String rawFilename) {
        if (rawFilename == null || rawFilename.isBlank()) {
            throw new BusinessRuleException("Uploaded filename is missing.");
        }
        String baseName = rawFilename.replace("\\", "/");
        int slashIdx = baseName.lastIndexOf('/');
        if (slashIdx >= 0) {
            baseName = baseName.substring(slashIdx + 1);
        }
        baseName = baseName.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (baseName.isBlank() || baseName.startsWith(".") || !baseName.contains(".")) {
            throw new BusinessRuleException("Uploaded filename must include a valid file extension.");
        }
        return baseName.length() > 200 ? baseName.substring(baseName.length() - 200) : baseName;
    }

    private static String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot <= 0 || dot == filename.length() - 1) {
            throw new BusinessRuleException("Invalid filename extension.");
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean isCompatibleMime(String declared, String canonical) {
        if (canonical.equals(declared)) {
            return true;
        }
        // Standardize image/jpg alias to image/jpeg
        return canonical.equals("image/jpeg") && declared.equals("image/jpg");
    }

    private static byte[] readHeaderBytes(MultipartFile file) {
        byte[] buf = new byte[16];
        try (InputStream is = file.getInputStream()) {
            int read = is.read(buf);
            if (read <= 0) {
                throw new BusinessRuleException("Unable to read uploaded file content.");
            }
            if (read < buf.length) {
                byte[] truncated = new byte[read];
                System.arraycopy(buf, 0, truncated, 0, read);
                return truncated;
            }
            return buf;
        } catch (IOException ex) {
            throw new BusinessRuleException("Failed to inspect uploaded file bytes.");
        }
    }

    private static boolean matchesMagicBytes(byte[] bytes, String ext) {
        return switch (ext) {
            case "jpg", "jpeg" -> bytes.length >= 3
                    && (bytes[0] & 0xFF) == 0xFF
                    && (bytes[1] & 0xFF) == 0xD8
                    && (bytes[2] & 0xFF) == 0xFF;
            case "png" -> bytes.length >= 8
                    && (bytes[0] & 0xFF) == 0x89
                    && bytes[1] == 'P'
                    && bytes[2] == 'N'
                    && bytes[3] == 'G'
                    && (bytes[4] & 0xFF) == 0x0D
                    && (bytes[5] & 0xFF) == 0x0A
                    && (bytes[6] & 0xFF) == 0x1A
                    && (bytes[7] & 0xFF) == 0x0A;
            case "webp" -> bytes.length >= 12
                    && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
            case "pdf" -> bytes.length >= 5
                    && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-';
            default -> false;
        };
    }

    public record ValidatedFile(String sanitizedFilename, String extension, String contentType, long sizeBytes) {}
}

