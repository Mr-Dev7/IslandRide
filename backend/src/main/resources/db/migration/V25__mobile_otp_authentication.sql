-- =============================================================================
-- IslandRide — Migration V25: Mobile OTP Authentication & Verification
-- Support for SMS OTP generation, cooldown throttling, attempt counters,
-- and instant mobile login / registration.
-- =============================================================================

CREATE TABLE IF NOT EXISTS mobile_otp_verifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    mobile_number VARCHAR(20) NOT NULL,
    country_code VARCHAR(10) NOT NULL DEFAULT '+91',
    otp_hash VARCHAR(255) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    cooldown_until DATETIME(6) NOT NULL,
    attempts_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    INDEX idx_otp_mobile_lookup (mobile_number, country_code, verified),
    INDEX idx_otp_expires_at (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

