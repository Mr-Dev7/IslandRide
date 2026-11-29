-- ============================================================================
-- V16: Partner Workflows, Business Documents, Offline Rentals, and Extensions
-- ============================================================================

-- 1. Extend business_documents with public identifier, metadata, and audit tracking
ALTER TABLE business_documents
    ADD COLUMN public_id VARCHAR(36) NULL AFTER id,
    ADD COLUMN file_name VARCHAR(255) NULL AFTER document_url,
    ADD COLUMN mime_type VARCHAR(100) NULL AFTER file_name,
    ADD COLUMN file_size_bytes BIGINT UNSIGNED NULL AFTER mime_type;

UPDATE business_documents
SET public_id = CONCAT('bdoc_', REPLACE(UUID(), '-', ''))
WHERE public_id IS NULL;

ALTER TABLE business_documents
    MODIFY COLUMN public_id VARCHAR(36) NOT NULL,
    ADD UNIQUE KEY uk_bus_docs_public_id (public_id);

-- 2. Extend vehicle_unavailability for offline rentals outside the platform
ALTER TABLE vehicle_unavailability
    ADD COLUMN customer_name VARCHAR(120) NULL AFTER restriction_details,
    ADD COLUMN customer_phone VARCHAR(30) NULL AFTER customer_name,
    ADD COLUMN offline_booking_reference VARCHAR(60) NULL AFTER customer_phone;

-- 3. Create booking_extension_requests table for rental duration extensions
CREATE TABLE booking_extension_requests (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    booking_id BIGINT UNSIGNED NOT NULL,
    requested_end_time DATETIME(6) NOT NULL,
    original_end_time DATETIME(6) NOT NULL,
    additional_hours INT NOT NULL DEFAULT 0,
    additional_price DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    notes TEXT NULL,
    rejection_reason TEXT NULL,
    created_by_user_id BIGINT UNSIGNED NOT NULL,
    decided_by_user_id BIGINT UNSIGNED NULL,
    decided_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_booking_ext_public_id (public_id),
    INDEX idx_booking_ext_booking (booking_id, status),
    INDEX idx_booking_ext_status (status),
    CONSTRAINT fk_booking_ext_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE CASCADE,
    CONSTRAINT fk_booking_ext_creator FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_booking_ext_decider FOREIGN KEY (decided_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Extend notifications with optional category and reference fields
ALTER TABLE notifications
    ADD COLUMN category VARCHAR(50) NULL AFTER channel,
    ADD COLUMN reference_id VARCHAR(100) NULL AFTER category;
