-- =============================================================================
-- IslandRide — Migration V23: Dynamic Partner Registration & Document Verification Engine
-- Modules: com.islandride.partner, com.islandride.administration
-- =============================================================================

-- 1. Dynamic Registration Forms (Versioned per Service Type)
CREATE TABLE dynamic_registration_forms (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    service_type VARCHAR(30) NOT NULL, -- RENTAL, CAB, GUIDE, EVENT_VENUE
    title VARCHAR(150) NOT NULL,
    description TEXT NULL,
    version INT NOT NULL DEFAULT 1,
    is_published BOOLEAN NOT NULL DEFAULT FALSE,
    published_at DATETIME(6) NULL,
    published_by_user_id BIGINT UNSIGNED NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_dyn_form_pub (public_id),
    UNIQUE KEY uk_dyn_form_svc_ver (service_type, version),
    INDEX idx_dyn_form_pub_svc (service_type, is_published),
    CONSTRAINT fk_dyn_form_publisher FOREIGN KEY (published_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Dynamic Form Fields (Configured by Super Admin / Subadmins)
CREATE TABLE dynamic_form_fields (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    form_id BIGINT UNSIGNED NOT NULL,
    field_key VARCHAR(60) NOT NULL,
    label VARCHAR(150) NOT NULL,
    field_type VARCHAR(30) NOT NULL, -- TEXT, NUMBER, DATE, SELECT, CHECKBOX, TEXTAREA
    section VARCHAR(50) NOT NULL DEFAULT 'BUSINESS_INFO', -- BUSINESS_INFO, OWNER_INFO, OPERATIONAL_INFO, COMPLIANCE_INFO
    is_mandatory BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 0,
    placeholder VARCHAR(200) NULL,
    help_text TEXT NULL,
    options_json TEXT NULL, -- Dropdown options array for SELECT or CHECKBOX
    validation_regex VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_dyn_field_pub (public_id),
    UNIQUE KEY uk_dyn_field_form_key (form_id, field_key),
    INDEX idx_dyn_field_order (form_id, display_order),
    CONSTRAINT fk_dyn_field_form FOREIGN KEY (form_id) REFERENCES dynamic_registration_forms (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Dynamic Document Requirements (Configured by Super Admin / Subadmins)
CREATE TABLE dynamic_document_requirements (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    form_id BIGINT UNSIGNED NOT NULL,
    document_code VARCHAR(60) NOT NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT NULL,
    scope VARCHAR(30) NOT NULL DEFAULT 'BUSINESS', -- BUSINESS, OWNER, VEHICLE, DRIVER, GUIDE, EVENT
    is_mandatory BOOLEAN NOT NULL DEFAULT TRUE,
    requires_expiry_date BOOLEAN NOT NULL DEFAULT FALSE,
    accepted_formats VARCHAR(100) NOT NULL DEFAULT 'PDF,JPG,PNG',
    max_file_size_bytes BIGINT NOT NULL DEFAULT 10485760, -- 10MB default
    display_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_dyn_doc_req_pub (public_id),
    UNIQUE KEY uk_dyn_doc_req_form_code (form_id, document_code),
    INDEX idx_dyn_doc_req_order (form_id, display_order),
    CONSTRAINT fk_dyn_doc_req_form FOREIGN KEY (form_id) REFERENCES dynamic_registration_forms (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Partner Onboarding Applications (Snapshotting Exact Form Version Used)
CREATE TABLE partner_onboarding_applications (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    application_reference VARCHAR(50) NOT NULL,
    applicant_user_id BIGINT UNSIGNED NOT NULL,
    business_id BIGINT UNSIGNED NULL,
    service_type VARCHAR(30) NOT NULL, -- RENTAL, CAB, GUIDE, EVENT_VENUE
    form_version_id BIGINT UNSIGNED NOT NULL,
    form_version_number INT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED', -- DRAFT, SUBMITTED, UNDER_REVIEW, ADDITIONAL_INFO_REQUIRED, PARTIALLY_VERIFIED, APPROVED, REJECTED, SUSPENDED
    submitted_fields_json LONGTEXT NULL,
    rejection_reason TEXT NULL,
    reviewer_notes TEXT NULL,
    reviewed_by_user_id BIGINT UNSIGNED NULL,
    submitted_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reviewed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_ptnr_app_pub (public_id),
    UNIQUE KEY uk_ptnr_app_ref (application_reference),
    INDEX idx_ptnr_app_status_svc (status, service_type),
    INDEX idx_ptnr_app_user (applicant_user_id),
    INDEX idx_ptnr_app_biz (business_id),
    CONSTRAINT fk_ptnr_app_user FOREIGN KEY (applicant_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ptnr_app_biz FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE SET NULL,
    CONSTRAINT fk_ptnr_app_form FOREIGN KEY (form_version_id) REFERENCES dynamic_registration_forms (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ptnr_app_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Partner Onboarding Documents
CREATE TABLE partner_onboarding_documents (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    application_id BIGINT UNSIGNED NOT NULL,
    document_requirement_id BIGINT UNSIGNED NULL,
    document_code VARCHAR(60) NOT NULL,
    document_title VARCHAR(150) NOT NULL,
    file_url VARCHAR(255) NOT NULL,
    file_name VARCHAR(150) NULL,
    file_size_bytes BIGINT NULL,
    content_type VARCHAR(100) NULL,
    issue_date DATE NULL,
    expiry_date DATE NULL,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'PENDING', -- PENDING, APPROVED, REJECTED, REPLACEMENT_REQUESTED
    rejection_reason TEXT NULL,
    replacement_instructions TEXT NULL,
    reviewed_by_user_id BIGINT UNSIGNED NULL,
    reviewed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_ptnr_doc_pub (public_id),
    INDEX idx_ptnr_doc_app (application_id),
    INDEX idx_ptnr_doc_status (verification_status),
    CONSTRAINT fk_ptnr_doc_app FOREIGN KEY (application_id) REFERENCES partner_onboarding_applications (id) ON DELETE CASCADE,
    CONSTRAINT fk_ptnr_doc_req FOREIGN KEY (document_requirement_id) REFERENCES dynamic_document_requirements (id) ON DELETE SET NULL,
    CONSTRAINT fk_ptnr_doc_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- SEED INITIAL PUBLISHED FORMS (VERSION 1) FOR ALL FOUR SERVICES
-- =============================================================================

-- 1. VEHICLE RENTALS FORM
INSERT INTO dynamic_registration_forms (id, public_id, service_type, title, description, version, is_published, published_at)
VALUES (1, 'form_rental_v1', 'RENTAL', 'Self-Drive Vehicle Rental Partner Registration', 'Onboarding for scooter, motorcycle and car rental operators in Andaman.', 1, TRUE, CURRENT_TIMESTAMP(6))
ON DUPLICATE KEY UPDATE title = VALUES(title);

INSERT INTO dynamic_form_fields (public_id, form_id, field_key, label, field_type, section, is_mandatory, display_order, placeholder, help_text)
VALUES
('fld_rent_01', 1, 'business_years', 'Years in Vehicle Rental Business', 'NUMBER', 'BUSINESS_INFO', TRUE, 1, 'e.g. 5', 'Number of completed years in rental operations in Andaman'),
('fld_rent_02', 1, 'emergency_phone', 'Emergency Roadside Assistance Contact', 'TEXT', 'OPERATIONAL_INFO', TRUE, 2, '+91 98765 43210', '24x7 emergency helpline for tourists in distress'),
('fld_rent_03', 1, 'operating_hubs', 'Primary Island Delivery Hubs', 'SELECT', 'OPERATIONAL_INFO', TRUE, 3, NULL, 'Select primary operating island and hubs')
ON DUPLICATE KEY UPDATE label = VALUES(label);

UPDATE dynamic_form_fields SET options_json = '["Port Blair Airport & Jetty","Havelock Govind Nagar Jetty","Neil Bharatpur Jetty","Diglipur Sub-Hub"]' WHERE public_id = 'fld_rent_03';

INSERT INTO dynamic_document_requirements (public_id, form_id, document_code, title, description, scope, is_mandatory, requires_expiry_date, display_order)
VALUES
('doc_rent_01', 1, 'PAN_CARD', 'Business / Owner PAN Card', 'Permanent Account Number card for Indian tax verification', 'OWNER', TRUE, FALSE, 1),
('doc_rent_02', 1, 'TRADE_LICENSE', 'Panchayat / Municipal Trade License', 'Commercial vehicle rental trade permit issued by Andaman administration', 'BUSINESS', TRUE, TRUE, 2),
('doc_rent_03', 1, 'GST_CERTIFICATE', 'GST Registration Certificate', 'GSTIN certificate (optional if annual turnover below threshold)', 'BUSINESS', FALSE, FALSE, 3),
('doc_rent_04', 1, 'SHOP_FRONT_PHOTO', 'Rental Shopfront Photograph', 'Clear exterior photo of your rental shop showing signage and fleet parking', 'BUSINESS', TRUE, FALSE, 4)
ON DUPLICATE KEY UPDATE title = VALUES(title);

-- 2. PRE-BOOKED CABS & GROUP TRANSPORT FORM
INSERT INTO dynamic_registration_forms (id, public_id, service_type, title, description, version, is_published, published_at)
VALUES (2, 'form_cab_v1', 'CAB', 'Pre-Booked Cab & Group Transport Operator Registration', 'Onboarding for private chauffeurs, cab fleets, tempo travellers and minibus operators.', 1, TRUE, CURRENT_TIMESTAMP(6))
ON DUPLICATE KEY UPDATE title = VALUES(title);

INSERT INTO dynamic_form_fields (public_id, form_id, field_key, label, field_type, section, is_mandatory, display_order, placeholder, help_text)
VALUES
('fld_cab_01', 2, 'fleet_size', 'Total Commercial Vehicle Fleet Size', 'NUMBER', 'OPERATIONAL_INFO', TRUE, 1, 'e.g. 8', 'Total number of active commercial cabs, tempo travellers and buses in your fleet'),
('fld_cab_02', 2, 'dispatch_phone', '24x7 Chauffeur Dispatch Hotline', 'TEXT', 'OPERATIONAL_INFO', TRUE, 2, '+91 98765 00001', 'Direct hotline for airport and jetty pickup coordination'),
('fld_cab_03', 2, 'primary_service_island', 'Primary Operating Island', 'SELECT', 'OPERATIONAL_INFO', TRUE, 3, NULL, 'Base island for vehicle dispatch')
ON DUPLICATE KEY UPDATE label = VALUES(label);

UPDATE dynamic_form_fields SET options_json = '["South Andaman (Port Blair)","Swaraj Dweep (Havelock)","Shaheed Dweep (Neil)","North Andaman (Diglipur)"]' WHERE public_id = 'fld_cab_03';

INSERT INTO dynamic_document_requirements (public_id, form_id, document_code, title, description, scope, is_mandatory, requires_expiry_date, display_order)
VALUES
('doc_cab_01', 2, 'COMMERCIAL_PERMIT', 'All-Andaman Commercial Permit', 'State Transport Department Tourist Taxi / Coach Commercial Permit', 'BUSINESS', TRUE, TRUE, 1),
('doc_cab_02', 2, 'OPERATOR_GOVT_ID', 'Operator Identity Proof (Aadhaar / Voter ID)', 'Identity verification of the fleet owner or managing partner', 'OWNER', TRUE, FALSE, 2),
('doc_cab_03', 2, 'VEHICLE_RC', 'Sample Commercial Vehicle RC (Smart Card)', 'Registration certificate showing commercial taxi/maxi-cab registration', 'VEHICLE', TRUE, FALSE, 3),
('doc_cab_04', 2, 'VEHICLE_FITNESS', 'Commercial Vehicle Fitness Certificate', 'Annual fitness inspection certificate issued by Andaman RTO', 'VEHICLE', TRUE, TRUE, 4),
('doc_cab_05', 2, 'DRIVER_COMMERCIAL_LICENSE', 'Chauffeur Commercial Driving License', 'Valid commercial driving license with public transport passenger badge', 'DRIVER', TRUE, TRUE, 5)
ON DUPLICATE KEY UPDATE title = VALUES(title);

-- 3. LOCAL GUIDES FORM
INSERT INTO dynamic_registration_forms (id, public_id, service_type, title, description, version, is_published, published_at)
VALUES (3, 'form_guide_v1', 'GUIDE', 'Certified Local Island Guide Registration', 'Onboarding for certified tour guides, coral reef experts and heritage historians.', 1, TRUE, CURRENT_TIMESTAMP(6))
ON DUPLICATE KEY UPDATE title = VALUES(title);

INSERT INTO dynamic_form_fields (public_id, form_id, field_key, label, field_type, section, is_mandatory, display_order, placeholder, help_text)
VALUES
('fld_gui_01', 3, 'guiding_years', 'Years of Guiding Experience', 'NUMBER', 'BUSINESS_INFO', TRUE, 1, 'e.g. 4', 'Years of active experience escorting visitors across Andaman'),
('fld_gui_02', 3, 'spoken_languages', 'Languages Fluent in', 'TEXT', 'OPERATIONAL_INFO', TRUE, 2, 'e.g. English, Hindi, Bengali, Tamil', 'Comma-separated languages you can comfortably guide in'),
('fld_gui_03', 3, 'specialization', 'Primary Guide Specialization', 'SELECT', 'OPERATIONAL_INFO', TRUE, 3, NULL, 'Your primary domain expertise')
ON DUPLICATE KEY UPDATE label = VALUES(label);

UPDATE dynamic_form_fields SET options_json = '["Cellular Jail & Island History","Coral Reef Snorkeling & Marine Biology","Trekking & Tropical Flora/Fauna","Bird Watching & Nature Photography"]' WHERE public_id = 'fld_gui_03';

INSERT INTO dynamic_document_requirements (public_id, form_id, document_code, title, description, scope, is_mandatory, requires_expiry_date, display_order)
VALUES
('doc_gui_01', 3, 'TOURISM_GUIDE_BADGE', 'Andaman Tourism Guide License / Badge', 'Official guide badge issued by the Directorate of Tourism or Ministry of Tourism', 'GUIDE', TRUE, TRUE, 1),
('doc_gui_02', 3, 'GOVT_ID', 'Government Identity Proof', 'Aadhaar card or passport for identity verification', 'OWNER', TRUE, FALSE, 2),
('doc_gui_03', 3, 'POLICE_CLEARANCE', 'Police Verification Certificate', 'Character and antecedents verification certificate issued by Andaman Police', 'GUIDE', TRUE, TRUE, 3),
('doc_gui_04', 3, 'FIRST_AID_CERT', 'First Aid / CPR Certification', 'Recognized emergency first aid certificate for guest safety', 'GUIDE', FALSE, TRUE, 4)
ON DUPLICATE KEY UPDATE title = VALUES(title);

-- 4. ISLAND EVENTS & VENUES FORM
INSERT INTO dynamic_registration_forms (id, public_id, service_type, title, description, version, is_published, published_at)
VALUES (4, 'form_event_v1', 'EVENT_VENUE', 'Island Event Organizer & Venue Partner Registration', 'Onboarding for beach resorts, gala event organizers and banquet venues in Andaman.', 1, TRUE, CURRENT_TIMESTAMP(6))
ON DUPLICATE KEY UPDATE title = VALUES(title);

INSERT INTO dynamic_form_fields (public_id, form_id, field_key, label, field_type, section, is_mandatory, display_order, placeholder, help_text)
VALUES
('fld_eve_01', 4, 'venue_title', 'Venue or Property Name', 'TEXT', 'BUSINESS_INFO', TRUE, 1, 'e.g. Radhanagar Beach Amphitheater', 'Official name of the venue or event production enterprise'),
('fld_eve_02', 4, 'max_guest_capacity', 'Maximum Guest Capacity', 'NUMBER', 'OPERATIONAL_INFO', TRUE, 2, 'e.g. 250', 'Maximum permitted audience / guest capacity'),
('fld_eve_03', 4, 'venue_type', 'Venue Category', 'SELECT', 'OPERATIONAL_INFO', TRUE, 3, NULL, 'Type of venue or event capability')
ON DUPLICATE KEY UPDATE label = VALUES(label);

UPDATE dynamic_form_fields SET options_json = '["Beachfront Resort Lawn","Banquet & Conference Hall","Open Amphitheater","Yacht & Catamaran Charter Venue"]' WHERE public_id = 'fld_eve_03';

INSERT INTO dynamic_document_requirements (public_id, form_id, document_code, title, description, scope, is_mandatory, requires_expiry_date, display_order)
VALUES
('doc_eve_01', 4, 'VENUE_OWNERSHIP_OR_LEASE', 'Venue Ownership Deed or Lease Authorization', 'Property registration deed or notarized long-term commercial lease', 'EVENT', TRUE, FALSE, 1),
('doc_eve_02', 4, 'FIRE_SAFETY_NOC', 'Fire & Safety Clearance Certificate', 'Fire service inspection certificate for event gatherings', 'EVENT', TRUE, TRUE, 2),
('doc_eve_03', 4, 'PBT_EVENT_PERMIT', 'Municipal / Coastal Zone Assembly Permit', 'Permit for hosting beach gatherings and amplified sound', 'EVENT', TRUE, TRUE, 3),
('doc_eve_04', 4, 'VENUE_HIGHRES_PHOTOS', 'Venue High-Resolution Photographs', 'Interior, exterior, stage layout and emergency exit photos', 'EVENT', TRUE, FALSE, 4)
ON DUPLICATE KEY UPDATE title = VALUES(title);

