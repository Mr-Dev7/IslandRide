-- =============================================================================
-- IslandRide — Migration V19: Partner Settlements, Ledger & Payout Management
-- Modules: com.islandride.commission, com.islandride.partner, com.islandride.administration
-- =============================================================================

-- 1. Add public_id to partner_bank_accounts if missing for consistent API masking
ALTER TABLE partner_bank_accounts
    ADD COLUMN public_id VARCHAR(36) NULL AFTER id,
    ADD UNIQUE KEY uk_partner_bank_public_id (public_id);

-- 2. Partner Payout Requests
CREATE TABLE payout_requests (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    business_id BIGINT UNSIGNED NOT NULL,
    bank_account_id BIGINT UNSIGNED NOT NULL,
    amount DECIMAL(10,2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    rejection_reason TEXT NULL,
    failure_reason TEXT NULL,
    bank_utr_reference VARCHAR(100) NULL,
    admin_notes TEXT NULL,
    requested_by_user_id BIGINT UNSIGNED NOT NULL,
    processed_by_user_id BIGINT UNSIGNED NULL,
    idempotency_key VARCHAR(128) NULL,
    requested_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at DATETIME(6) NULL,
    completed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_payout_requests_public_id (public_id),
    UNIQUE KEY uk_payout_requests_idempotency (idempotency_key),
    INDEX idx_payout_requests_business (business_id),
    INDEX idx_payout_requests_status (status),
    INDEX idx_payout_requests_bank (bank_account_id),
    INDEX idx_payout_requests_requested_at (requested_at),
    CONSTRAINT fk_payout_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payout_bank FOREIGN KEY (bank_account_id) REFERENCES partner_bank_accounts (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payout_requester FOREIGN KEY (requested_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payout_processor FOREIGN KEY (processed_by_user_id) REFERENCES users (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Immutable Partner Financial Ledger Entries
CREATE TABLE partner_ledger_entries (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    business_id BIGINT UNSIGNED NOT NULL,
    booking_id BIGINT UNSIGNED NULL,
    payout_request_id BIGINT UNSIGNED NULL,
    settlement_id BIGINT UNSIGNED NULL,
    entry_type VARCHAR(40) NOT NULL,
    direction VARCHAR(10) NOT NULL,
    gross_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    commission_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    commission_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    net_amount DECIMAL(10,2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    description VARCHAR(255) NOT NULL,
    reference_id VARCHAR(100) NULL,
    reversal_of_id BIGINT UNSIGNED NULL,
    idempotency_key VARCHAR(128) NULL,
    created_by VARCHAR(100) NOT NULL DEFAULT 'SYSTEM',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_partner_ledger_public_id (public_id),
    UNIQUE KEY uk_partner_ledger_idempotency (idempotency_key),
    INDEX idx_ledger_business (business_id),
    INDEX idx_ledger_booking (booking_id),
    INDEX idx_ledger_payout (payout_request_id),
    INDEX idx_ledger_settlement (settlement_id),
    INDEX idx_ledger_type (entry_type),
    INDEX idx_ledger_created_at (created_at),
    CONSTRAINT fk_ledger_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ledger_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ledger_payout FOREIGN KEY (payout_request_id) REFERENCES payout_requests (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ledger_settlement FOREIGN KEY (settlement_id) REFERENCES settlements (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ledger_reversal FOREIGN KEY (reversal_of_id) REFERENCES partner_ledger_entries (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Seed system settings for payout thresholds
INSERT IGNORE INTO system_settings (setting_key, setting_value, description, data_type, is_public) VALUES
    ('partner.payout.minimum_amount', '500.00', 'Minimum partner payout request amount in INR', 'NUMBER', TRUE),
    ('partner.payout.auto_offset_negative_balance', 'true', 'Whether new earnings automatically offset any existing negative balances', 'BOOLEAN', FALSE),
    ('platform.commission.default_percentage', '4.00', 'Standard default platform commission rate percentage', 'NUMBER', FALSE);

