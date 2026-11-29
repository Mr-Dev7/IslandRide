package com.islandride.core.storage;

import com.islandride.administration.service.AuditLogService;
import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.inventory.domain.DocumentVerificationStatus;
import com.islandride.inventory.domain.VehicleDocument;
import com.islandride.inventory.domain.VehicleImage;
import com.islandride.inventory.repository.VehicleDocumentRepository;
import com.islandride.inventory.repository.VehicleImageRepository;
import com.islandride.partner.domain.BusinessDocument;
import com.islandride.partner.repository.BusinessDocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
public class AntivirusScanningService {

    private static final Logger log = LoggerFactory.getLogger(AntivirusScanningService.class);

    private final AntivirusScanner scanner;
    private final MediaStorageService mediaStorageService;
    private final FileScanLogRepository scanLogRepository;
    private final BusinessDocumentRepository businessDocumentRepository;
    private final VehicleDocumentRepository vehicleDocumentRepository;
    private final VehicleImageRepository vehicleImageRepository;
    private final AuditLogService auditLogService;
    private final boolean failOpen;

    public AntivirusScanningService(
            AntivirusScanner scanner,
            MediaStorageService mediaStorageService,
            FileScanLogRepository scanLogRepository,
            BusinessDocumentRepository businessDocumentRepository,
            VehicleDocumentRepository vehicleDocumentRepository,
            VehicleImageRepository vehicleImageRepository,
            AuditLogService auditLogService,
            @Value("${islandride.storage.antivirus.fail-open:false}") boolean failOpen
    ) {
        this.scanner = scanner;
        this.mediaStorageService = mediaStorageService;
        this.scanLogRepository = scanLogRepository;
        this.businessDocumentRepository = businessDocumentRepository;
        this.vehicleDocumentRepository = vehicleDocumentRepository;
        this.vehicleImageRepository = vehicleImageRepository;
        this.auditLogService = auditLogService;
        this.failOpen = failOpen;
    }

    public AntivirusScanner getScanner() {
        return scanner;
    }

    public Map<String, Object> getStorageAndScannerHealth() {
        boolean scannerAvailable = scanner.isAvailable();
        return Map.of(
                "scannerName", scanner.getScannerName(),
                "scannerAvailable", scannerAvailable,
                "storageProvider", mediaStorageService.getProviderName()
        );
    }

    public ScanResult rescan(String entityType, String publicId) {
        if ("BUSINESS_DOCUMENT".equalsIgnoreCase(entityType)) {
            BusinessDocument doc = businessDocumentRepository.findByPublicId(publicId)
                    .orElseThrow(() -> new ResourceNotFoundException("Business document not found: " + publicId));
            doc.setScanStatus(ScanStatus.PENDING);
            businessDocumentRepository.save(doc);
            return scanBusinessDocument(publicId);
        } else if ("VEHICLE_DOCUMENT".equalsIgnoreCase(entityType)) {
            VehicleDocument doc = vehicleDocumentRepository.findByPublicId(publicId)
                    .orElseThrow(() -> new ResourceNotFoundException("Vehicle document not found: " + publicId));
            doc.setScanStatus(ScanStatus.PENDING);
            vehicleDocumentRepository.save(doc);
            return scanVehicleDocument(publicId);
        } else if ("VEHICLE_IMAGE".equalsIgnoreCase(entityType)) {
            VehicleImage img = vehicleImageRepository.findByPublicId(publicId)
                    .orElseThrow(() -> new ResourceNotFoundException("Vehicle image not found: " + publicId));
            img.setScanStatus(ScanStatus.PENDING);
            vehicleImageRepository.save(img);
            return scanVehicleImage(publicId);
        } else {
            throw new BusinessRuleException("Unsupported entity type for scan retry: " + entityType);
        }
    }

    // -------------------------------------------------------------------------
    // Asynchronous scan triggers
    // -------------------------------------------------------------------------

    @Async
    public CompletableFuture<ScanResult> scanBusinessDocumentAsync(String publicId) {
        return CompletableFuture.completedFuture(scanBusinessDocument(publicId));
    }

    @Async
    public CompletableFuture<ScanResult> scanVehicleDocumentAsync(String publicId) {
        return CompletableFuture.completedFuture(scanVehicleDocument(publicId));
    }

    @Async
    public CompletableFuture<ScanResult> scanVehicleImageAsync(String publicId) {
        return CompletableFuture.completedFuture(scanVehicleImage(publicId));
    }

    // -------------------------------------------------------------------------
    // Synchronous execution (also used by async triggers & tests)
    // -------------------------------------------------------------------------

    public ScanResult scanBusinessDocument(String publicId) {
        BusinessDocument doc = businessDocumentRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Business document not found: " + publicId));

        if (doc.getScanStatus() == ScanStatus.CLEAN) {
            return ScanResult.clean(scanner.getScannerName(), "Already scanned and verified clean", 0);
        }

        updateScanStatus(doc, ScanStatus.SCANNING, null, null);

        String quarantineKey = doc.getQuarantineKey() != null ? doc.getQuarantineKey() : doc.getDocumentUrl();
        byte[] fileBytes;
        try {
            fileBytes = mediaStorageService.loadBytes(MediaVisibility.QUARANTINE, quarantineKey);
        } catch (Exception ex) {
            log.error("Failed loading quarantine file for business doc {}: {}", publicId, ex.getMessage());
            ScanResult fail = ScanResult.failed(scanner.getScannerName(), "Cannot read quarantine file: " + ex.getMessage(), 0);
            recordScanLog("BUSINESS_DOCUMENT", publicId, quarantineKey, fail, 0L);
            updateScanStatus(doc, ScanStatus.FAILED, fail.message(), null);
            return fail;
        }

        ScanResult result = scanner.scan(fileBytes, doc.getFileName());
        recordScanLog("BUSINESS_DOCUMENT", publicId, quarantineKey, result, (long) fileBytes.length);

        if (result.isClean()) {
            String targetKey = "business-docs/" + doc.getBusiness().getPublicId() + "/" + extractFilename(quarantineKey);
            try {
                mediaStorageService.promoteFromQuarantine(quarantineKey, MediaVisibility.PRIVATE, targetKey);
                updateScanStatus(doc, ScanStatus.CLEAN, result.message(), targetKey);
                log.info("Business document {} scanned clean and promoted to private storage.", publicId);
            } catch (Exception ex) {
                log.error("Promotion from quarantine failed for business doc {}: {}", publicId, ex.getMessage());
                updateScanStatus(doc, ScanStatus.FAILED, "Storage promotion failed: " + ex.getMessage(), null);
                return ScanResult.failed(scanner.getScannerName(), "Storage promotion failed: " + ex.getMessage(), 0);
            }
        } else if (result.status() == ScanStatus.INFECTED) {
            updateScanStatus(doc, ScanStatus.INFECTED, result.message(), null);
            auditLogService.record(
                    null,
                    "MALWARE_DETECTED",
                    "BusinessDocument",
                    publicId,
                    null,
                    Map.of("threatName", result.threatName(), "filename", doc.getFileName() != null ? doc.getFileName() : "")
            );
            log.warn("MALWARE DETECTED: Business document {} contains threat {}", publicId, result.threatName());
        } else {
            updateScanStatus(doc, ScanStatus.FAILED, result.message(), null);
            log.error("Antivirus scan failed for business document {}: {}", publicId, result.message());
        }

        return result;
    }

    public ScanResult scanVehicleDocument(String publicId) {
        VehicleDocument doc = vehicleDocumentRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle document not found: " + publicId));

        if (doc.getScanStatus() == ScanStatus.CLEAN) {
            return ScanResult.clean(scanner.getScannerName(), "Already scanned and verified clean", 0);
        }

        updateScanStatus(doc, ScanStatus.SCANNING, null, null);

        String quarantineKey = doc.getQuarantineKey() != null ? doc.getQuarantineKey() : doc.getStorageKey();
        byte[] fileBytes;
        try {
            fileBytes = mediaStorageService.loadBytes(MediaVisibility.QUARANTINE, quarantineKey);
        } catch (Exception ex) {
            log.error("Failed loading quarantine file for vehicle doc {}: {}", publicId, ex.getMessage());
            ScanResult fail = ScanResult.failed(scanner.getScannerName(), "Cannot read quarantine file: " + ex.getMessage(), 0);
            recordScanLog("VEHICLE_DOCUMENT", publicId, quarantineKey, fail, 0L);
            updateScanStatus(doc, ScanStatus.FAILED, fail.message(), null);
            return fail;
        }

        ScanResult result = scanner.scan(fileBytes, doc.getOriginalFilename());
        recordScanLog("VEHICLE_DOCUMENT", publicId, quarantineKey, result, (long) fileBytes.length);

        if (result.isClean()) {
            String targetKey = "vehicle-docs/" + doc.getVehicle().getPublicId() + "/" + extractFilename(quarantineKey);
            try {
                mediaStorageService.promoteFromQuarantine(quarantineKey, MediaVisibility.PRIVATE, targetKey);
                updateScanStatus(doc, ScanStatus.CLEAN, result.message(), targetKey);
                log.info("Vehicle document {} scanned clean and promoted to private storage.", publicId);
            } catch (Exception ex) {
                log.error("Promotion from quarantine failed for vehicle doc {}: {}", publicId, ex.getMessage());
                updateScanStatus(doc, ScanStatus.FAILED, "Storage promotion failed: " + ex.getMessage(), null);
                return ScanResult.failed(scanner.getScannerName(), "Storage promotion failed: " + ex.getMessage(), 0);
            }
        } else if (result.status() == ScanStatus.INFECTED) {
            updateScanStatus(doc, ScanStatus.INFECTED, result.message(), null);
            auditLogService.record(
                    null,
                    "MALWARE_DETECTED",
                    "VehicleDocument",
                    publicId,
                    null,
                    Map.of("threatName", result.threatName(), "filename", doc.getOriginalFilename() != null ? doc.getOriginalFilename() : "")
            );
            log.warn("MALWARE DETECTED: Vehicle document {} contains threat {}", publicId, result.threatName());
        } else {
            updateScanStatus(doc, ScanStatus.FAILED, result.message(), null);
            log.error("Antivirus scan failed for vehicle document {}: {}", publicId, result.message());
        }

        return result;
    }

    public ScanResult scanVehicleImage(String publicId) {
        VehicleImage image = vehicleImageRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle image not found: " + publicId));

        if (image.getScanStatus() == ScanStatus.CLEAN) {
            return ScanResult.clean(scanner.getScannerName(), "Already scanned and verified clean", 0);
        }

        updateScanStatus(image, ScanStatus.SCANNING, null, null);

        String quarantineKey = image.getQuarantineKey() != null ? image.getQuarantineKey() : image.getStorageKey();
        byte[] fileBytes;
        try {
            fileBytes = mediaStorageService.loadBytes(MediaVisibility.QUARANTINE, quarantineKey);
        } catch (Exception ex) {
            log.error("Failed loading quarantine file for vehicle image {}: {}", publicId, ex.getMessage());
            ScanResult fail = ScanResult.failed(scanner.getScannerName(), "Cannot read quarantine file: " + ex.getMessage(), 0);
            recordScanLog("VEHICLE_IMAGE", publicId, quarantineKey, fail, 0L);
            updateScanStatus(image, ScanStatus.FAILED, fail.message(), null);
            return fail;
        }

        ScanResult result = scanner.scan(fileBytes, image.getOriginalFilename());
        recordScanLog("VEHICLE_IMAGE", publicId, quarantineKey, result, (long) fileBytes.length);

        if (result.isClean()) {
            String targetKey = "vehicles/" + image.getVehicle().getPublicId() + "/" + extractFilename(quarantineKey);
            try {
                mediaStorageService.promoteFromQuarantine(quarantineKey, MediaVisibility.PUBLIC, targetKey);
                updateScanStatus(image, ScanStatus.CLEAN, result.message(), targetKey);
                log.info("Vehicle image {} scanned clean and promoted to public storage.", publicId);
            } catch (Exception ex) {
                log.error("Promotion from quarantine failed for vehicle image {}: {}", publicId, ex.getMessage());
                updateScanStatus(image, ScanStatus.FAILED, "Storage promotion failed: " + ex.getMessage(), null);
                return ScanResult.failed(scanner.getScannerName(), "Storage promotion failed: " + ex.getMessage(), 0);
            }
        } else if (result.status() == ScanStatus.INFECTED) {
            updateScanStatus(image, ScanStatus.INFECTED, result.message(), null);
            auditLogService.record(
                    null,
                    "MALWARE_DETECTED",
                    "VehicleImage",
                    publicId,
                    null,
                    Map.of("threatName", result.threatName(), "filename", image.getOriginalFilename() != null ? image.getOriginalFilename() : "")
            );
            log.warn("MALWARE DETECTED: Vehicle image {} contains threat {}", publicId, result.threatName());
        } else {
            updateScanStatus(image, ScanStatus.FAILED, result.message(), null);
            log.error("Antivirus scan failed for vehicle image {}: {}", publicId, result.message());
        }

        return result;
    }

    public ScanResult retryScan(String entityType, String publicId) {
        if (entityType == null) {
            throw new BusinessRuleException("Entity type is required for scan retry.");
        }
        return switch (entityType.toUpperCase()) {
            case "BUSINESS_DOCUMENT" -> scanBusinessDocument(publicId);
            case "VEHICLE_DOCUMENT" -> scanVehicleDocument(publicId);
            case "VEHICLE_IMAGE" -> scanVehicleImage(publicId);
            default -> throw new BusinessRuleException("Unsupported entity type: " + entityType);
        };
    }

    // -------------------------------------------------------------------------
    // Isolated Transactional status updates
    // -------------------------------------------------------------------------

    @Transactional
    public void updateScanStatus(BusinessDocument doc, ScanStatus status, String resultMessage, String promotedKey) {
        BusinessDocument managed = businessDocumentRepository.findById(doc.getId()).orElse(doc);
        managed.setScanStatus(status);
        managed.setScannedAt(Instant.now());
        managed.setScanResult(resultMessage);
        if (promotedKey != null) {
            managed.setDocumentUrl(promotedKey);
            managed.setQuarantineKey(null);
        }
        if (status == ScanStatus.INFECTED) {
            managed.setVerificationStatus("REJECTED");
            managed.setRejectionReason(resultMessage);
        }
        businessDocumentRepository.save(managed);
    }

    @Transactional
    public void updateScanStatus(VehicleDocument doc, ScanStatus status, String resultMessage, String promotedKey) {
        VehicleDocument managed = vehicleDocumentRepository.findById(doc.getId()).orElse(doc);
        managed.setScanStatus(status);
        managed.setScannedAt(Instant.now());
        managed.setScanResult(resultMessage);
        if (promotedKey != null) {
            managed.setStorageKey(promotedKey);
            managed.setQuarantineKey(null);
        }
        if (status == ScanStatus.INFECTED) {
            managed.setVerificationStatus(DocumentVerificationStatus.REJECTED);
            managed.setRejectionReason(resultMessage);
        }
        vehicleDocumentRepository.save(managed);
    }

    @Transactional
    public void updateScanStatus(VehicleImage image, ScanStatus status, String resultMessage, String promotedKey) {
        VehicleImage managed = vehicleImageRepository.findById(image.getId()).orElse(image);
        managed.setScanStatus(status);
        managed.setScannedAt(Instant.now());
        managed.setScanResult(resultMessage);
        if (promotedKey != null) {
            managed.setStorageKey(promotedKey);
            managed.setQuarantineKey(null);
        }
        vehicleImageRepository.save(managed);
    }

    private void recordScanLog(String entityType, String publicId, String storageKey, ScanResult result, Long fileSizeBytes) {
        try {
            FileScanLog logEntry = new FileScanLog();
            logEntry.setEntityType(entityType);
            logEntry.setEntityPublicId(publicId);
            logEntry.setStorageKey(storageKey != null ? storageKey : "unknown");
            logEntry.setScanStatus(result.status());
            logEntry.setScanResult(result.message());
            logEntry.setScannerName(result.scannerName());
            logEntry.setFileSizeBytes(fileSizeBytes != null ? fileSizeBytes : 0L);
            logEntry.setScannedAt(result.scannedAt());
            scanLogRepository.save(logEntry);
        } catch (Exception ex) {
            log.error("Failed recording file scan log: {}", ex.getMessage());
        }
    }

    private String extractFilename(String key) {
        if (key == null) return "file";
        int idx = key.lastIndexOf('/');
        return idx >= 0 ? key.substring(idx + 1) : key;
    }
}
