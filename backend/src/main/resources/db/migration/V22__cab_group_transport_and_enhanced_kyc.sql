-- =============================================================================
-- IslandRide — Migration V22: Cab & Group Transport, Enhanced KYC & Subadmin Permissions
-- Modules: com.islandride.cab, com.islandride.administration, com.islandride.partner
-- =============================================================================

-- 1. Cab Categories (Including Private Group Transport: Tempo Travellers, Minibuses & Tourist Buses)
CREATE TABLE cab_categories (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description TEXT NULL,
    min_seating_capacity INT NOT NULL,
    max_seating_capacity INT NOT NULL,
    luggage_capacity INT NOT NULL,
    display_order INT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_cab_categories_code (code),
    UNIQUE KEY uk_cab_categories_public_id (public_id),
    INDEX idx_cab_cat_active_order (is_active, display_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed Standard Cab and Group Transport Categories
INSERT INTO cab_categories (public_id, code, name, description, min_seating_capacity, max_seating_capacity, luggage_capacity, display_order, is_active)
VALUES
('cat-cab-001', 'HATCHBACK', 'Hatchback', 'Compact island cab for solo travelers and couples. E.g., Swift, WagonR.', 1, 4, 2, 1, TRUE),
('cat-cab-002', 'SEDAN', 'Sedan', 'Comfortable air-conditioned sedan for airport transfers and day trips. E.g., Dzire, Etios.', 1, 4, 3, 2, TRUE),
('cat-cab-003', 'SUV', 'SUV & MUV', 'Spacious vehicle for families and island sightseeing. E.g., Ertiga, Scorpio.', 4, 7, 4, 3, TRUE),
('cat-cab-004', 'PREMIUM_SUV', 'Premium SUV', 'Premium high-comfort vehicle for touring Andaman. E.g., Innova Crysta.', 4, 7, 5, 4, TRUE),
('cat-cab-005', 'TEMPO_TRAVELLER', 'Tempo Traveller', 'Dedicated private group transport for large families and tour groups (12-17 seats).', 8, 17, 12, 5, TRUE),
('cat-cab-006', 'MINIBUS', 'Minibus', 'Private charter minibus for weddings, excursions and tour groups (18-28 seats).', 15, 28, 20, 6, TRUE),
('cat-cab-007', 'TOURIST_BUS', 'Tourist Coach / Bus', 'Full-size private charter coach for large corporate groups and conferences (30-45 seats).', 25, 45, 40, 7, TRUE)
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- 2. Cab Vehicles (Fleet managed by Partners)
CREATE TABLE cab_vehicles (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    business_id BIGINT UNSIGNED NOT NULL,
    primary_island_id BIGINT UNSIGNED NOT NULL,
    category_id BIGINT UNSIGNED NOT NULL,
    title VARCHAR(150) NOT NULL,
    make VARCHAR(100) NOT NULL,
    model VARCHAR(100) NOT NULL,
    model_year INT NOT NULL,
    registration_number VARCHAR(30) NOT NULL,
    color VARCHAR(50) NULL,
    fuel_type VARCHAR(30) NOT NULL DEFAULT 'DIESEL',
    ac_type VARCHAR(30) NOT NULL DEFAULT 'AC',
    seating_capacity INT NOT NULL,
    luggage_capacity INT NOT NULL,
    base_daily_rate DECIMAL(10,2) NOT NULL,
    base_hourly_rate DECIMAL(10,2) NOT NULL,
    included_km_per_day INT NOT NULL DEFAULT 100,
    included_km_per_hour INT NOT NULL DEFAULT 15,
    extra_km_rate DECIMAL(10,2) NOT NULL DEFAULT 20.00,
    extra_hour_rate DECIMAL(10,2) NOT NULL DEFAULT 200.00,
    driver_allowance_per_day DECIMAL(10,2) NOT NULL DEFAULT 500.00,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'APPROVED',
    status VARCHAR(30) NOT NULL DEFAULT 'AVAILABLE',
    primary_image_url VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_cab_vehicles_public_id (public_id),
    UNIQUE KEY uk_cab_vehicles_reg (registration_number),
    INDEX idx_cab_vehicles_biz (business_id),
    INDEX idx_cab_vehicles_island_cat (primary_island_id, category_id, status, verification_status),
    CONSTRAINT fk_cab_vehicles_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE,
    CONSTRAINT fk_cab_vehicles_island FOREIGN KEY (primary_island_id) REFERENCES islands (id) ON DELETE RESTRICT,
    CONSTRAINT fk_cab_vehicles_category FOREIGN KEY (category_id) REFERENCES cab_categories (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Cab Drivers
CREATE TABLE cab_drivers (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    business_id BIGINT UNSIGNED NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    license_number VARCHAR(50) NOT NULL,
    license_expiry_date DATE NOT NULL,
    badge_number VARCHAR(50) NULL,
    languages_spoken VARCHAR(255) NULL,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'APPROVED',
    status VARCHAR(30) NOT NULL DEFAULT 'AVAILABLE',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_cab_drivers_public_id (public_id),
    UNIQUE KEY uk_cab_drivers_license (license_number),
    INDEX idx_cab_drivers_biz (business_id),
    INDEX idx_cab_drivers_status (status, verification_status),
    CONSTRAINT fk_cab_drivers_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Cab Driver Documents
CREATE TABLE cab_driver_documents (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    driver_id BIGINT UNSIGNED NOT NULL,
    document_type VARCHAR(50) NOT NULL,
    document_number VARCHAR(100) NULL,
    document_url VARCHAR(255) NOT NULL,
    issue_date DATE NULL,
    expiry_date DATE NULL,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    rejection_reason TEXT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_cab_driver_docs_pub (public_id),
    INDEX idx_cab_driver_docs_driver (driver_id, document_type),
    CONSTRAINT fk_cab_driver_docs_driver FOREIGN KEY (driver_id) REFERENCES cab_drivers (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Cab Vehicle Documents
CREATE TABLE cab_vehicle_documents (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    cab_vehicle_id BIGINT UNSIGNED NOT NULL,
    document_type VARCHAR(50) NOT NULL,
    document_number VARCHAR(100) NULL,
    document_url VARCHAR(255) NOT NULL,
    issue_date DATE NULL,
    expiry_date DATE NULL,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    rejection_reason TEXT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_cab_vehicle_docs_pub (public_id),
    INDEX idx_cab_veh_docs_vehicle (cab_vehicle_id, document_type),
    CONSTRAINT fk_cab_veh_docs_vehicle FOREIGN KEY (cab_vehicle_id) REFERENCES cab_vehicles (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Cab Bookings (With Authoritative Pricing Breakdown & Concurrency Versioning)
CREATE TABLE cab_bookings (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    booking_reference VARCHAR(50) NOT NULL,
    customer_user_id BIGINT UNSIGNED NOT NULL,
    business_id BIGINT UNSIGNED NOT NULL,
    vehicle_id BIGINT UNSIGNED NULL,
    driver_id BIGINT UNSIGNED NULL,
    category_id BIGINT UNSIGNED NOT NULL,
    island_id BIGINT UNSIGNED NOT NULL,
    trip_purpose VARCHAR(50) NOT NULL,
    duration_type VARCHAR(30) NOT NULL,
    pickup_time DATETIME(6) NOT NULL,
    return_time DATETIME(6) NOT NULL,
    duration_hours INT NOT NULL DEFAULT 4,
    duration_days INT NOT NULL DEFAULT 1,
    pickup_location_name VARCHAR(150) NOT NULL,
    pickup_address TEXT NULL,
    destination_name VARCHAR(150) NOT NULL,
    drop_address TEXT NULL,
    itinerary_notes TEXT NULL,
    passenger_count INT NOT NULL DEFAULT 1,
    luggage_count INT NOT NULL DEFAULT 1,
    customer_name VARCHAR(100) NOT NULL,
    customer_phone VARCHAR(20) NOT NULL,
    customer_email VARCHAR(100) NOT NULL,
    base_hire_amount DECIMAL(10,2) NOT NULL,
    duration_rate DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    included_km INT NOT NULL DEFAULT 50,
    extra_km_estimate_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    driver_allowance_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    applicable_taxes DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    platform_commission_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    total_amount DECIMAL(10,2) NOT NULL,
    payment_status VARCHAR(30) NOT NULL DEFAULT 'PAID',
    trip_status VARCHAR(30) NOT NULL DEFAULT 'CONFIRMED',
    cancellation_reason TEXT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_cab_bookings_pub (public_id),
    UNIQUE KEY uk_cab_bookings_ref (booking_reference),
    INDEX idx_cab_bookings_cust (customer_user_id),
    INDEX idx_cab_bookings_biz (business_id),
    INDEX idx_cab_bookings_veh_time (vehicle_id, pickup_time, return_time),
    INDEX idx_cab_bookings_drv_time (driver_id, pickup_time, return_time),
    CONSTRAINT fk_cab_bkg_customer FOREIGN KEY (customer_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_cab_bkg_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE RESTRICT,
    CONSTRAINT fk_cab_bkg_vehicle FOREIGN KEY (vehicle_id) REFERENCES cab_vehicles (id) ON DELETE SET NULL,
    CONSTRAINT fk_cab_bkg_driver FOREIGN KEY (driver_id) REFERENCES cab_drivers (id) ON DELETE SET NULL,
    CONSTRAINT fk_cab_bkg_category FOREIGN KEY (category_id) REFERENCES cab_categories (id) ON DELETE RESTRICT,
    CONSTRAINT fk_cab_bkg_island FOREIGN KEY (island_id) REFERENCES islands (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Subadmin Granular Permissions Matrix
CREATE TABLE subadmin_permissions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    permission_name VARCHAR(60) NOT NULL,
    granted_by_user_id BIGINT UNSIGNED NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_subadmin_perm (user_id, permission_name),
    INDEX idx_subadmin_perm_user (user_id),
    CONSTRAINT fk_subadmin_perm_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_subadmin_perm_grantor FOREIGN KEY (granted_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. Decoupled Partner Verification Cases (KYC, Vehicles, Drivers, Background Checks)
CREATE TABLE partner_verification_cases (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    business_id BIGINT UNSIGNED NOT NULL,
    target_entity_type VARCHAR(30) NOT NULL, -- BUSINESS, VEHICLE, DRIVER, GUIDE, EVENT
    target_entity_id BIGINT UNSIGNED NOT NULL,
    target_entity_name VARCHAR(150) NOT NULL,
    verification_type VARCHAR(40) NOT NULL, -- BUSINESS_IDENTITY, OWNER_IDENTITY, VEHICLE_COMPLIANCE, DRIVER_COMPLIANCE, GUIDE_CREDENTIALS, EVENT_SAFETY, BACKGROUND_CHECK
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING', -- PENDING, IN_REVIEW, APPROVED, REJECTED, EXPIRED
    consent_given BOOLEAN NOT NULL DEFAULT TRUE,
    consent_timestamp DATETIME(6) NULL,
    verification_provider_ref VARCHAR(100) NULL,
    reviewer_notes TEXT NULL,
    reviewed_by_user_id BIGINT UNSIGNED NULL,
    reviewed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_verif_cases_pub (public_id),
    INDEX idx_verif_cases_biz (business_id),
    INDEX idx_verif_cases_status_type (status, verification_type),
    INDEX idx_verif_cases_target (target_entity_type, target_entity_id),
    CONSTRAINT fk_verif_cases_biz FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE,
    CONSTRAINT fk_verif_cases_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

