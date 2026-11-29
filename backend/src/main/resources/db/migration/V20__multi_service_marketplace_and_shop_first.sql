-- =============================================================================
-- IslandRide — Migration V20: Multi-Service Tourism Marketplace & Shop-First Foundation
-- Modules: com.islandride.partner, com.islandride.inventory, com.islandride.geography
-- =============================================================================

-- 1. Extend businesses with shop storefront attributes and primary island
ALTER TABLE businesses
    ADD COLUMN primary_island_id BIGINT UNSIGNED NULL AFTER owner_user_id,
    ADD COLUMN address TEXT NULL AFTER pan_number,
    ADD COLUMN contact_phone VARCHAR(20) NULL AFTER address,
    ADD COLUMN contact_email VARCHAR(100) NULL AFTER contact_phone,
    ADD COLUMN description TEXT NULL AFTER contact_email,
    ADD COLUMN logo_url VARCHAR(255) NULL AFTER description,
    ADD COLUMN banner_image_url VARCHAR(255) NULL AFTER logo_url,
    ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE AFTER banner_image_url;

-- 2. Backfill primary_island_id for existing businesses safely
UPDATE businesses b
JOIN business_locations bl ON bl.business_id = b.id AND bl.is_primary = TRUE
JOIN locations l ON bl.location_id = l.id
SET b.primary_island_id = l.island_id
WHERE b.primary_island_id IS NULL;

UPDATE businesses b
JOIN vehicles v ON v.business_id = b.id
SET b.primary_island_id = v.island_id
WHERE b.primary_island_id IS NULL;

-- Safe fallback to Port Blair (id=1) for any remaining businesses
UPDATE businesses b
SET b.primary_island_id = 1
WHERE b.primary_island_id IS NULL;

-- Set NOT NULL and foreign key constraint
ALTER TABLE businesses
    MODIFY COLUMN primary_island_id BIGINT UNSIGNED NOT NULL,
    ADD CONSTRAINT fk_businesses_primary_island FOREIGN KEY (primary_island_id) REFERENCES islands (id) ON DELETE RESTRICT,
    ADD INDEX idx_businesses_shop_catalog (primary_island_id, verification_status, is_active, deleted_at);

-- 3. Business Service Capabilities (Multi-Service Provider Support)
CREATE TABLE business_services (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    business_id BIGINT UNSIGNED NOT NULL,
    service_type VARCHAR(30) NOT NULL, -- RENTAL, CAB, BUS, GUIDE, EVENT_VENUE
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, PENDING_REVIEW, SUSPENDED
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_business_services (business_id, service_type),
    INDEX idx_business_services_type (service_type, status),
    CONSTRAINT fk_business_services_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed existing businesses with RENTAL capability
INSERT INTO business_services (business_id, service_type, status)
SELECT b.id, 'RENTAL', 'ACTIVE'
FROM businesses b
ON DUPLICATE KEY UPDATE status = VALUES(status);

-- 4. Extend business_documents with issue & expiry dates for compliance tracking
ALTER TABLE business_documents
    ADD COLUMN issue_date DATE NULL AFTER file_size_bytes,
    ADD COLUMN expiry_date DATE NULL AFTER issue_date,
    ADD INDEX idx_bus_docs_expiry (expiry_date);

