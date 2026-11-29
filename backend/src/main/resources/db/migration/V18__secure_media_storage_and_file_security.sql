-- ============================================================================
-- IslandRide — Migration V18: Secure Media Storage, Antivirus & File Security
-- Module: com.islandride.core.storage, com.islandride.partner, com.islandride.inventory
-- ============================================================================

-- 1. Extend business_documents with scan metadata and quarantine tracking
ALTER TABLE business_documents
    ADD COLUMN scan_status VARCHAR(30) NOT NULL DEFAULT 'CLEAN' AFTER verification_status,
    ADD COLUMN scanned_at DATETIME(6) NULL AFTER scan_status,
    ADD COLUMN scan_result VARCHAR(255) NULL AFTER scanned_at,
    ADD COLUMN quarantine_key VARCHAR(255) NULL AFTER scan_result,
    ADD INDEX idx_bus_docs_scan_status (scan_status);

-- 2. Extend vehicle_documents with scan metadata and quarantine tracking
ALTER TABLE vehicle_documents
    ADD COLUMN scan_status VARCHAR(30) NOT NULL DEFAULT 'CLEAN' AFTER verification_status,
    ADD COLUMN scanned_at DATETIME(6) NULL AFTER scan_status,
    ADD COLUMN scan_result VARCHAR(255) NULL AFTER scanned_at,
    ADD COLUMN quarantine_key VARCHAR(255) NULL AFTER scan_result,
    ADD INDEX idx_veh_docs_scan_status (scan_status);

-- 3. Extend vehicle_images with scan metadata and quarantine tracking
ALTER TABLE vehicle_images
    ADD COLUMN scan_status VARCHAR(30) NOT NULL DEFAULT 'CLEAN' AFTER file_size_bytes,
    ADD COLUMN scanned_at DATETIME(6) NULL AFTER scan_status,
    ADD COLUMN scan_result VARCHAR(255) NULL AFTER scanned_at,
    ADD COLUMN quarantine_key VARCHAR(255) NULL AFTER scan_result,
    ADD INDEX idx_veh_images_scan_status (scan_status);

-- 4. Audit trail table for all antivirus and malware file inspection events
CREATE TABLE file_scan_logs (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_public_id VARCHAR(36) NOT NULL,
    storage_key VARCHAR(255) NOT NULL,
    scan_status VARCHAR(30) NOT NULL,
    scan_result VARCHAR(255) NULL,
    scanner_name VARCHAR(100) NOT NULL,
    file_size_bytes BIGINT UNSIGNED NOT NULL,
    scanned_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_file_scan_logs_public_id (public_id),
    INDEX idx_scan_logs_entity (entity_type, entity_public_id),
    INDEX idx_scan_logs_status (scan_status),
    INDEX idx_scan_logs_scanned_at (scanned_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

