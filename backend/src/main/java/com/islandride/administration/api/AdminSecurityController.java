package com.islandride.administration.api;

import com.islandride.core.storage.AntivirusScanningService;
import com.islandride.core.storage.FileScanLog;
import com.islandride.core.storage.FileScanLogRepository;
import com.islandride.core.storage.ScanResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/security")
@Tag(name = "Platform Security & Storage", description = "Endpoints for managing file security, antivirus scan logs, and storage provider health")
public class AdminSecurityController {

    private final AntivirusScanningService scanningService;
    private final FileScanLogRepository scanLogRepository;

    public AdminSecurityController(
            AntivirusScanningService scanningService,
            FileScanLogRepository scanLogRepository
    ) {
        this.scanningService = scanningService;
        this.scanLogRepository = scanLogRepository;
    }

    @GetMapping("/scans/logs")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "Get paginated antivirus scan logs")
    public ResponseEntity<Page<FileScanLogDto>> getScanLogs(
            @PageableDefault(size = 20, sort = "scannedAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<FileScanLog> page = scanLogRepository.findAllByOrderByScannedAtDesc(pageable);
        return ResponseEntity.ok(page.map(this::toDto));
    }

    @GetMapping("/scans/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "Get current storage provider and antivirus scanner health status")
    public ResponseEntity<Map<String, Object>> getScanStatus() {
        return ResponseEntity.ok(scanningService.getStorageAndScannerHealth());
    }

    @PostMapping("/scans/retry/{entityType}/{publicId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "Trigger a security scan retry on an entity file")
    public ResponseEntity<ScanResultDto> retryScan(
            @PathVariable String entityType,
            @PathVariable String publicId
    ) {
        ScanResult result = scanningService.rescan(entityType, publicId);
        return ResponseEntity.ok(new ScanResultDto(
                result.status().name(),
                result.scannerName(),
                result.message(),
                result.scannedAt(),
                result.scanDurationMs(),
                result.threatName()
        ));
    }

    private FileScanLogDto toDto(FileScanLog log) {
        return new FileScanLogDto(
                log.getPublicId(),
                log.getEntityType(),
                log.getEntityPublicId(),
                log.getStorageKey(),
                log.getScanStatus().name(),
                log.getScanResult(),
                log.getScannerName(),
                log.getFileSizeBytes(),
                log.getScannedAt()
        );
    }

    public record FileScanLogDto(
            String publicId,
            String entityType,
            String entityPublicId,
            String storageKey,
            String scanStatus,
            String scanResult,
            String scannerName,
            Long fileSizeBytes,
            Instant scannedAt
    ) {}

    public record ScanResultDto(
            String scanStatus,
            String scannerName,
            String message,
            Instant scannedAt,
            long durationMs,
            String threatName
    ) {}
}
