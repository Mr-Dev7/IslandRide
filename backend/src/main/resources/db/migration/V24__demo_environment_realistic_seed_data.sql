-- =============================================================================
-- IslandRide — Migration V24: Realistic Demo Environment & Seed Data
-- 10 Core Demo Personas, Verified Businesses, Multi-Service Capabilities,
-- Cab Fleet, Drivers, Rental Vehicles, Bookings, Payments, and Reviews.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. SEED 10 CORE DEMO USERS
-- Password for all accounts: IslandRide@2026
-- Standard BCrypt Hash: $2a$10$e0MYzXyjpJS7Pd0RVvHwHe11Tq0E/hP6QzI125kUjW.4uFk.f3Cka
-- -----------------------------------------------------------------------------

INSERT INTO users (id, public_id, email, phone, password_hash, first_name, last_name, status, version, created_at, updated_at)
VALUES
-- 1. Super Admin
(1001, 'usr_demo_super_admin_001', 'superadmin@islandride.in', '+91 94342 00001', '$2a$10$e0MYzXyjpJS7Pd0RVvHwHe11Tq0E/hP6QzI125kUjW.4uFk.f3Cka', 'Vikram', 'Singhania', 'ACTIVE', 0, NOW(6), NOW(6)),
-- 2. Verification Subadmin (Operations Admin with KYC focus)
(1002, 'usr_demo_verif_admin_002', 'verification.admin@islandride.in', '+91 94342 00002', '$2a$10$e0MYzXyjpJS7Pd0RVvHwHe11Tq0E/hP6QzI125kUjW.4uFk.f3Cka', 'Priya', 'Nair', 'ACTIVE', 0, NOW(6), NOW(6)),
-- 3. Support Agent Subadmin
(1003, 'usr_demo_supp_agent_003', 'support.agent@islandride.in', '+91 94342 00003', '$2a$10$e0MYzXyjpJS7Pd0RVvHwHe11Tq0E/hP6QzI125kUjW.4uFk.f3Cka', 'Rahul', 'Menon', 'ACTIVE', 0, NOW(6), NOW(6)),
-- 4. Approved Rental Partner (Havelock)
(1004, 'usr_demo_ptnr_rental_004', 'rental.partner@islandride.in', '+91 94742 12345', '$2a$10$e0MYzXyjpJS7Pd0RVvHwHe11Tq0E/hP6QzI125kUjW.4uFk.f3Cka', 'Rajesh', 'Sharma', 'ACTIVE', 0, NOW(6), NOW(6)),
-- 5. Approved Cab Partner (Port Blair)
(1005, 'usr_demo_ptnr_cab_005', 'cab.partner@islandride.in', '+91 94342 98765', '$2a$10$e0MYzXyjpJS7Pd0RVvHwHe11Tq0E/hP6QzI125kUjW.4uFk.f3Cka', 'Sunil', 'Verma', 'ACTIVE', 0, NOW(6), NOW(6)),
-- 6. Approved Guide Partner (Havelock)
(1006, 'usr_demo_ptnr_guide_006', 'guide.partner@islandride.in', '+91 99332 55501', '$2a$10$e0MYzXyjpJS7Pd0RVvHwHe11Tq0E/hP6QzI125kUjW.4uFk.f3Cka', 'Ananya', 'Ghosh', 'ACTIVE', 0, NOW(6), NOW(6)),
-- 7. Approved Event Partner (Havelock)
(1007, 'usr_demo_ptnr_event_007', 'event.partner@islandride.in', '+91 94742 77702', '$2a$10$e0MYzXyjpJS7Pd0RVvHwHe11Tq0E/hP6QzI125kUjW.4uFk.f3Cka', 'Karan', 'Deshmukh', 'ACTIVE', 0, NOW(6), NOW(6)),
-- 8. Approved Multi-Service Partner (Rentals + Cabs in Port Blair)
(1008, 'usr_demo_ptnr_multi_008', 'multiservice.partner@islandride.in', '+91 94342 33311', '$2a$10$e0MYzXyjpJS7Pd0RVvHwHe11Tq0E/hP6QzI125kUjW.4uFk.f3Cka', 'Manoj', 'Biswas', 'ACTIVE', 0, NOW(6), NOW(6)),
-- 9. Pending Partner (Neil Island application under review)
(1009, 'usr_demo_ptnr_pend_009', 'pending.partner@islandride.in', '+91 99332 88822', '$2a$10$e0MYzXyjpJS7Pd0RVvHwHe11Tq0E/hP6QzI125kUjW.4uFk.f3Cka', 'Tanvi', 'Roy', 'ACTIVE', 0, NOW(6), NOW(6)),
-- 10. Normal Tourist / Customer
(1010, 'usr_demo_tourist_010', 'tourist@islandride.in', '+91 98111 22334', '$2a$10$e0MYzXyjpJS7Pd0RVvHwHe11Tq0E/hP6QzI125kUjW.4uFk.f3Cka', 'Arjun', 'Mehta', 'ACTIVE', 0, NOW(6), NOW(6))
ON DUPLICATE KEY UPDATE 
    password_hash = VALUES(password_hash),
    status = VALUES(status),
    first_name = VALUES(first_name),
    last_name = VALUES(last_name);

-- -----------------------------------------------------------------------------
-- 2. ASSIGN SYSTEM ROLES
-- -----------------------------------------------------------------------------

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'superadmin@islandride.in' AND r.name = 'ROLE_SUPER_ADMIN'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'verification.admin@islandride.in' AND r.name = 'ROLE_OPERATIONS_ADMIN'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'support.agent@islandride.in' AND r.name = 'ROLE_SUPPORT_AGENT'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'rental.partner@islandride.in' AND r.name = 'ROLE_PARTNER_OWNER'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'cab.partner@islandride.in' AND r.name = 'ROLE_PARTNER_OWNER'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'guide.partner@islandride.in' AND r.name = 'ROLE_PARTNER_OWNER'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'event.partner@islandride.in' AND r.name = 'ROLE_PARTNER_OWNER'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'multiservice.partner@islandride.in' AND r.name = 'ROLE_PARTNER_OWNER'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'pending.partner@islandride.in' AND r.name = 'ROLE_PARTNER_OWNER'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'tourist@islandride.in' AND r.name = 'ROLE_TOURIST'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

-- Also give tourist role to partners so they can book as tourists if they choose
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email IN ('rental.partner@islandride.in', 'cab.partner@islandride.in', 'guide.partner@islandride.in', 'event.partner@islandride.in', 'multiservice.partner@islandride.in', 'pending.partner@islandride.in')
  AND r.name = 'ROLE_TOURIST'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

-- -----------------------------------------------------------------------------
-- 3. ADMIN PROFILES & SUBADMIN PERMISSIONS
-- -----------------------------------------------------------------------------

INSERT INTO admin_profiles (user_id, department, designation, employee_id)
VALUES
(1001, 'Executive Platform Governance', 'Chief Technology & Governance Officer', 'IR-ADM-001'),
(1002, 'Operations & Partner Compliance', 'Lead KYC & Verification Administrator', 'IR-OPS-002'),
(1003, 'Customer Success & Support', 'Senior Tourist Support Specialist', 'IR-SUP-003')
ON DUPLICATE KEY UPDATE designation = VALUES(designation);

INSERT INTO subadmin_permissions (user_id, permission_name, granted_by_user_id)
VALUES
(1002, 'KYC_VERIFICATION', 1001),
(1002, 'ONBOARDING_APPROVAL', 1001),
(1002, 'VEHICLE_VERIFICATION', 1001),
(1002, 'DRIVER_VERIFICATION', 1001),
(1003, 'TICKET_RESOLUTION', 1001),
(1003, 'BOOKING_INSPECTION', 1001)
ON DUPLICATE KEY UPDATE permission_name = VALUES(permission_name);

-- Tourist Profiles
INSERT INTO tourist_profiles (user_id, driving_license_number, driving_license_expiry, emergency_contact_name, emergency_contact_phone, nationality, verification_status)
VALUES
(1010, 'DL-04-20220098765', '2035-12-31', 'Sneha Mehta (Spouse)', '+91 98111 99887', 'Indian', 'VERIFIED')
ON DUPLICATE KEY UPDATE driving_license_number = VALUES(driving_license_number);

-- -----------------------------------------------------------------------------
-- 4. PARTNER BUSINESSES & SERVICE CAPABILITIES
-- -----------------------------------------------------------------------------

INSERT INTO businesses (id, public_id, owner_user_id, primary_island_id, legal_name, trade_name, gstin, pan_number, address, contact_phone, contact_email, description, logo_url, banner_image_url, is_active, verification_status, commission_rate, version)
VALUES
-- 1. Ocean Breeze Rentals (Havelock)
(2001, 'biz_demo_ocean_breeze_2001', 1004, 2, 'Ocean Breeze Rentals & Tours LLP', 'Ocean Breeze Rentals', '35ABCDE1234F1Z5', 'ABCDE1234F', 'Govind Nagar Beach No. 3, Swaraj Dweep (Havelock), A&N Islands 744211', '+91 94742 12345', 'contact@oceanbreezerentals.in', 'Premier self-drive scooter, motorcycle and 4x4 SUV rental operator on Swaraj Dweep (Havelock) since 2018. Full maintenance, roadside assistance, and sanitized helmets included.', 'https://images.unsplash.com/photo-1558981806-ec527fa84c39?w=300', 'https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=1200', 1, 'APPROVED', 4.00, 0),

-- 2. Andaman Island Cabs (Port Blair)
(2002, 'biz_demo_andaman_cabs_2002', 1005, 1, 'Andaman Island Chauffeur Services Pvt Ltd', 'Andaman Island Cabs', '35FGHIJ5678K1Z2', 'FGHIJ5678K', 'VIP Road, Near Veer Savarkar Airport Gate, Sri Vijaya Puram (Port Blair), A&N Islands 744103', '+91 94342 98765', 'dispatch@andamanislandcabs.com', 'Authoritative private cab and group transfer operator. Fixed transparent island pricing, punctual airport and jetty transfers, and experienced island chauffeurs.', 'https://images.unsplash.com/photo-1549317661-bd32c8ce0db2?w=300', 'https://images.unsplash.com/photo-1449965408869-eaa3f722e40d?w=1200', 1, 'APPROVED', 4.00, 0),

-- 3. Emerald Trails Guiding Co. (Havelock)
(2003, 'biz_demo_emerald_guide_2003', 1006, 2, 'Emerald Trails Marine & Eco Tours', 'Emerald Trails Guiding Co.', NULL, 'KLMNO9012P', 'Radhanagar Road, Swaraj Dweep, A&N Islands 744211', '+91 99332 55501', 'ananya@emeraldtrails.in', 'Certified Directorate of Tourism local guides offering private coral reef marine biology tours, rainforest treks, and historical commentary.', 'https://images.unsplash.com/photo-1534447677768-be436bb09401?w=300', 'https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=1200', 1, 'APPROVED', 4.00, 0),

-- 4. Swaraj Beach Events & Banquets (Havelock)
(2004, 'biz_demo_swaraj_events_2004', 1007, 2, 'Swaraj Dweep Hospitality & Event Management', 'Swaraj Beach Events & Banquets', '35PQRST3456L1Z9', 'PQRST3456L', 'Vijayanagar Beach 5, Swaraj Dweep, A&N Islands 744211', '+91 94742 77702', 'events@swarajbeachevents.com', 'Exclusive beachfront event venues, gala sunset dinners, cultural festivals, and corporate team offsite hosting on Swaraj Dweep.', 'https://images.unsplash.com/photo-1511795409834-ef04bbd61622?w=300', 'https://images.unsplash.com/photo-1469854523086-cc02fe5d8800?w=1200', 1, 'APPROVED', 4.00, 0),

-- 5. Bay Island Transports & Rentals (Port Blair - Multi-service)
(2005, 'biz_demo_bay_island_2005', 1008, 1, 'Bay Island Multi-Service Logistics & Tours', 'Bay Island Transports & Rentals', '35UVWXY7890M1Z4', 'UVWXY7890M', 'Aberdeen Bazaar Commercial Complex, Sri Vijaya Puram, A&N Islands 744101', '+91 94342 33311', 'fleet@bayislandtours.in', 'Integrated island mobility enterprise delivering self-drive rentals and private pre-booked chauffeur vehicles across South Andaman.', 'https://images.unsplash.com/photo-1568605117036-5fe5e7bab0b7?w=300', 'https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=1200', 1, 'APPROVED', 4.00, 0),

-- 6. Neil Eco Rentals (Neil Island - Application Under Review)
(2006, 'biz_demo_neil_eco_2006', 1009, 3, 'Neil Island Eco Mobility Services', 'Neil Eco Rentals', NULL, 'ZABCD4567N', 'Bharatpur Village Market, Shaheed Dweep (Neil), A&N Islands 744104', '+91 99332 88822', 'tanvi@neilecorentals.in', 'Eco-friendly scooter and electric bicycle rental specialist situated near Bharatpur Jetty on Neil Island.', 'https://images.unsplash.com/photo-1558981403-c5f9899a28bc?w=300', 'https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=1200', 1, 'UNDER_REVIEW', 4.00, 0)
ON DUPLICATE KEY UPDATE 
    trade_name = VALUES(trade_name),
    verification_status = VALUES(verification_status),
    primary_island_id = VALUES(primary_island_id);

-- Connect Businesses to Service Capabilities
INSERT INTO business_services (business_id, service_type, status)
VALUES
(2001, 'RENTAL', 'ACTIVE'),
(2002, 'CAB', 'ACTIVE'),
(2003, 'GUIDE', 'ACTIVE'),
(2004, 'EVENT_VENUE', 'ACTIVE'),
(2005, 'RENTAL', 'ACTIVE'),
(2005, 'CAB', 'ACTIVE'),
(2006, 'RENTAL', 'PENDING_REVIEW')
ON DUPLICATE KEY UPDATE status = VALUES(status);

-- Connect Businesses to Hub Locations
INSERT INTO business_locations (business_id, location_id, is_primary, is_pickup_available, is_return_available)
VALUES
(2001, 3, 1, 1, 1), -- Ocean Breeze at Havelock Jetty Hub
(2001, 6, 0, 1, 1), -- Ocean Breeze at Radhanagar Road Hub
(2002, 1, 1, 1, 1), -- Andaman Cabs at Port Blair Airport Hub
(2002, 2, 0, 1, 1), -- Andaman Cabs at Phoenix Bay Jetty Hub
(2003, 6, 1, 1, 1), -- Emerald Trails at Radhanagar Road
(2004, 6, 1, 1, 1), -- Swaraj Events at Radhanagar Road
(2005, 5, 1, 1, 1), -- Bay Island at Aberdeen Bazaar Hub
(2005, 1, 0, 1, 1), -- Bay Island at Port Blair Airport Hub
(2006, 4, 1, 1, 1)  -- Neil Eco Rentals at Neil Island Jetty Hub
ON DUPLICATE KEY UPDATE is_primary = VALUES(is_primary);

-- -----------------------------------------------------------------------------
-- 5. SELF-DRIVE VEHICLE FLEET (OCEAN BREEZE RENTALS & BAY ISLAND)
-- -----------------------------------------------------------------------------

INSERT INTO vehicles (
    id, public_id, business_id, island_id, pickup_location_id, return_location_id,
    allow_different_return_same_island, category_id, title, make, model, model_year,
    description, registration_number, color, transmission_type, fuel_type,
    seating_capacity, vehicle_condition, daily_rate, security_deposit, turnaround_buffer_minutes,
    booking_mode, status, version
)
VALUES
-- 1. Honda Activa 6G (Scooter - 2-Wheeler)
(3001, 'veh_demo_activa_3001', 2001, 2, 3, 3, 1, 1, 'Honda Activa 6G 110cc Scooter', 'Honda', 'Activa 6G', 2024,
 'Smooth, fuel-efficient scooter ideal for exploring Havelock beaches and cafe hopping. Comes with two sanitized helmets.',
 'AN-01-E-2041', 'Pearl White', 'AUTOMATIC', 'PETROL', 2, 'EXCELLENT', 550.00, 1000.00, 60, 'INSTANT', 'ACTIVE', 0),

-- 2. Royal Enfield Classic 350 (Motorcycle - 2-Wheeler)
(3002, 'veh_demo_bullet_3002', 2001, 2, 3, 3, 1, 2, 'Royal Enfield Classic 350cc Reborn', 'Royal Enfield', 'Classic 350', 2023,
 'Iconic cruiser bike for leisurely coastal cruising along Radhanagar and Kalapathar roads. Includes helmet and phone mount.',
 'AN-01-E-3502', 'Gunmetal Grey', 'MANUAL', 'PETROL', 2, 'EXCELLENT', 1200.00, 2000.00, 60, 'INSTANT', 'ACTIVE', 0),

-- 3. Mahindra Thar 4x4 (Jeep - 4-Seater)
(3003, 'veh_demo_thar_3003', 2001, 2, 3, 3, 1, 6, 'Mahindra Thar 4x4 Hardtop Convertible', 'Mahindra', 'Thar 4x4', 2024,
 'Rugged 4x4 convertible SUV for the ultimate island road adventure. High ground clearance and premium sound system.',
 'AN-01-H-4410', 'Rocky Beige', 'MANUAL', 'DIESEL', 4, 'EXCELLENT', 4500.00, 5000.00, 90, 'INSTANT', 'ACTIVE', 0),

-- 4. Toyota Innova Crysta (SUV - 7-Seater)
(3004, 'veh_demo_innova_3004', 2001, 2, 3, 3, 1, 5, 'Toyota Innova Crysta 2.4 VX 7-Seater', 'Toyota', 'Innova Crysta', 2023,
 'Comfortable 7-seater MPV with dual AC, captain seats, and generous luggage capacity for family groups in Havelock.',
 'AN-01-J-7801', 'Silver Metallic', 'MANUAL', 'DIESEL', 7, 'EXCELLENT', 4200.00, 5000.00, 90, 'INSTANT', 'ACTIVE', 0),

-- 5. Force Urbania 12-Seater (Group Transport / Van)
(3005, 'veh_demo_urbania_3005', 2001, 2, 3, 3, 0, 7, 'Force Urbania Luxury Van 12-Seater', 'Force', 'Urbania 12S', 2024,
 'Executive 12-seater touring van with panoramic windows, reclining push-back seats, USB chargers and individual AC louvers.',
 'AN-01-G-1205', 'Arctic White', 'MANUAL', 'DIESEL', 12, 'EXCELLENT', 6800.00, 8000.00, 120, 'INSTANT', 'ACTIVE', 0),

-- 6. Maruti Suzuki Swift Dzire (Sedan - Bay Island in Port Blair)
(3006, 'veh_demo_dzire_3006', 2005, 1, 5, 1, 1, 4, 'Maruti Suzuki Swift Dzire ZXi', 'Maruti Suzuki', 'Swift Dzire', 2024,
 'Economical and comfortable self-drive sedan for Port Blair sightseeing, Cellular Jail and Chidiyatapu sunset drives.',
 'AN-01-F-1109', 'Magma Grey', 'MANUAL', 'PETROL', 5, 'EXCELLENT', 2400.00, 3000.00, 60, 'INSTANT', 'ACTIVE', 0)
ON DUPLICATE KEY UPDATE 
    status = VALUES(status),
    daily_rate = VALUES(daily_rate),
    title = VALUES(title);

-- Vehicle Pricing Configs
INSERT INTO vehicle_pricing_configs (
    vehicle_id, public_id, currency, hourly_rate, daily_rate, weekly_rate, security_deposit,
    min_rental_hours, max_rental_days, included_km_per_day, extra_km_charge, extra_hour_charge,
    is_active, version
)
VALUES
(3001, 'vpc_demo_3001', 'INR', 80.00, 550.00, 3500.00, 1000.00, 6, 30, 100, 5.00, 50.00, 1, 0),
(3002, 'vpc_demo_3002', 'INR', 150.00, 1200.00, 7500.00, 2000.00, 6, 30, 120, 8.00, 100.00, 1, 0),
(3003, 'vpc_demo_3003', 'INR', 500.00, 4500.00, 28000.00, 5000.00, 12, 30, 150, 25.00, 350.00, 1, 0),
(3004, 'vpc_demo_3004', 'INR', 450.00, 4200.00, 26000.00, 5000.00, 12, 30, 150, 22.00, 300.00, 1, 0),
(3005, 'vpc_demo_3005', 'INR', 750.00, 6800.00, 42000.00, 8000.00, 12, 30, 200, 35.00, 500.00, 1, 0),
(3006, 'vpc_demo_3006', 'INR', 300.00, 2400.00, 15000.00, 3000.00, 8, 30, 120, 15.00, 200.00, 1, 0)
ON DUPLICATE KEY UPDATE daily_rate = VALUES(daily_rate);

-- Vehicle Images
INSERT INTO vehicle_images (public_id, vehicle_id, image_url, storage_key, original_filename, content_type, file_size_bytes, scan_status, is_primary, display_order)
VALUES
('vimg_demo_3001', 3001, 'https://images.unsplash.com/photo-1558981806-ec527fa84c39?w=800', 'vehicles/3001/activa.jpg', 'activa_6g_white.jpg', 'image/jpeg', 245000, 'CLEAN', 1, 1),
('vimg_demo_3002', 3002, 'https://images.unsplash.com/photo-1558981403-c5f9899a28bc?w=800', 'vehicles/3002/re_classic.jpg', 're_classic_350.jpg', 'image/jpeg', 312000, 'CLEAN', 1, 1),
('vimg_demo_3003', 3003, 'https://images.unsplash.com/photo-1533473359331-0135ef1b58bf?w=800', 'vehicles/3003/thar_4x4.jpg', 'thar_4x4_convertible.jpg', 'image/jpeg', 420000, 'CLEAN', 1, 1),
('vimg_demo_3004', 3004, 'https://images.unsplash.com/photo-1549317661-bd32c8ce0db2?w=800', 'vehicles/3004/innova.jpg', 'innova_crysta_7s.jpg', 'image/jpeg', 380000, 'CLEAN', 1, 1),
('vimg_demo_3005', 3005, 'https://images.unsplash.com/photo-1464219789935-c2d9d9aba644?w=800', 'vehicles/3005/urbania.jpg', 'force_urbania_12s.jpg', 'image/jpeg', 480000, 'CLEAN', 1, 1),
('vimg_demo_3006', 3006, 'https://images.unsplash.com/photo-1568605117036-5fe5e7bab0b7?w=800', 'vehicles/3006/dzire.jpg', 'swift_dzire_sedan.jpg', 'image/jpeg', 290000, 'CLEAN', 1, 1)
ON DUPLICATE KEY UPDATE is_primary = VALUES(is_primary);

-- -----------------------------------------------------------------------------
-- 6. CAB & PRIVATE GROUP TRANSPORT FLEET (ANDAMAN ISLAND CABS)
-- -----------------------------------------------------------------------------

INSERT INTO cab_drivers (
    id, public_id, business_id, first_name, last_name, phone, license_number,
    license_expiry_date, badge_number, languages_spoken, verification_status, status
)
VALUES
(4001, 'drv_demo_amit_4001', 2002, 'Amit', 'Kumar', '+91 94342 11001', 'AN-DL-2018001099',
 '2029-08-15', 'PB-TAXI-042', 'Hindi, English, Bengali', 'APPROVED', 'AVAILABLE'),
(4002, 'drv_demo_deepak_4002', 2002, 'Deepak', 'Mondal', '+91 94342 11002', 'AN-DL-2020042881',
 '2030-03-20', 'PB-TAXI-088', 'Hindi, Bengali, Tamil', 'APPROVED', 'AVAILABLE')
ON DUPLICATE KEY UPDATE status = VALUES(status);

INSERT INTO cab_vehicles (
    id, public_id, business_id, primary_island_id, category_id, title, make, model, model_year,
    registration_number, color, fuel_type, ac_type, seating_capacity, luggage_capacity,
    base_daily_rate, base_hourly_rate, included_km_per_day, included_km_per_hour,
    extra_km_rate, extra_hour_rate, driver_allowance_per_day, verification_status, status, primary_image_url
)
VALUES
-- Sedan Cab (Swift Dzire)
(5001, 'cab_demo_dzire_5001', 2002, 1, 2, 'Swift Dzire AC Chauffeur Cab', 'Maruti Suzuki', 'Swift Dzire Tour', 2024,
 'AN-01-T-5501', 'White', 'PETROL', 'AC', 4, 3, 3200.00, 450.00, 100, 15, 20.00, 200.00, 500.00, 'APPROVED', 'AVAILABLE',
 'https://images.unsplash.com/photo-1549317661-bd32c8ce0db2?w=600'),

-- Premium SUV (Innova Crysta)
(5002, 'cab_demo_innova_5002', 2002, 1, 4, 'Toyota Innova Crysta Chauffeur Driven', 'Toyota', 'Innova Crysta VX', 2023,
 'AN-01-T-7702', 'Silver', 'DIESEL', 'AC', 7, 5, 5200.00, 700.00, 120, 20, 25.00, 300.00, 600.00, 'APPROVED', 'AVAILABLE',
 'https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=600'),

-- Tempo Traveller (12-Seater Group Transport)
(5003, 'cab_demo_tempo_5003', 2002, 1, 5, 'Force Tempo Traveller 12-Seater AC Coach', 'Force Motors', 'Tempo Traveller 3350', 2024,
 'AN-01-T-9903', 'Yellow/White', 'DIESEL', 'AC', 12, 12, 7500.00, 1000.00, 150, 25, 35.00, 450.00, 800.00, 'APPROVED', 'AVAILABLE',
 'https://images.unsplash.com/photo-1464219789935-c2d9d9aba644?w=600')
ON DUPLICATE KEY UPDATE status = VALUES(status);

-- -----------------------------------------------------------------------------
-- 7. PARTNER ONBOARDING APPLICATION (NEIL ECO RENTALS - MULTI-STATE REVIEW)
-- -----------------------------------------------------------------------------

INSERT INTO partner_onboarding_applications (
    id, public_id, application_reference, applicant_user_id, business_id, service_type,
    form_version_id, form_version_number, status, submitted_fields_json, reviewer_notes,
    reviewed_by_user_id, submitted_at, reviewed_at
)
VALUES
(6001, 'app_demo_neil_6001', 'APP-NEIL-2026-001', 1009, 2006, 'RENTAL', 1, 1, 'UNDER_REVIEW',
 '{"business_years": 3, "emergency_phone": "+91 99332 88822", "operating_hubs": "Neil Bharatpur Jetty"}',
 'Preliminary review completed by Priya Nair. PAN Card verified successfully. Trade License renewal document required before final activation.',
 1002, NOW(6) - INTERVAL 2 DAY, NOW(6) - INTERVAL 4 HOUR)
ON DUPLICATE KEY UPDATE status = VALUES(status);

INSERT INTO partner_onboarding_documents (
    id, public_id, application_id, document_requirement_id, document_code, document_title,
    file_url, file_name, file_size_bytes, content_type, issue_date, expiry_date,
    verification_status, rejection_reason, replacement_instructions, reviewed_by_user_id, reviewed_at
)
VALUES
-- 1. PAN Card: APPROVED
(7001, 'doc_demo_pan_7001', 6001, 1, 'PAN_CARD', 'Business / Owner PAN Card',
 '/api/v1/admin/verification/documents/doc_demo_pan_7001/view', 'neil_pan_card.pdf', 342100, 'application/pdf',
 '2019-04-10', NULL, 'APPROVED', NULL, NULL, 1002, NOW(6) - INTERVAL 4 HOUR),

-- 2. Trade License: REPLACEMENT_REQUESTED
(7002, 'doc_demo_lic_7002', 6001, 2, 'TRADE_LICENSE', 'Panchayat / Municipal Trade License',
 '/api/v1/admin/verification/documents/doc_demo_lic_7002/view', 'panchayat_permit_scan.pdf', 512000, 'application/pdf',
 '2023-04-01', '2026-03-31', 'REPLACEMENT_REQUESTED', 'Uploaded trade permit expired on 31 March 2026.',
 'Please provide the renewed 2026-2027 commercial rental trade permit issued by the Shaheed Dweep Gram Panchayat.', 1002, NOW(6) - INTERVAL 4 HOUR),

-- 3. Shop Front Photo: PENDING
(7003, 'doc_demo_shop_7003', 6001, 4, 'SHOP_FRONT_PHOTO', 'Rental Shopfront Photograph',
 '/api/v1/admin/verification/documents/doc_demo_shop_7003/view', 'neil_shopfront_exterior.pdf', 840000, 'application/pdf',
 '2026-05-01', NULL, 'PENDING', NULL, NULL, NULL, NULL)
ON DUPLICATE KEY UPDATE verification_status = VALUES(verification_status);

-- -----------------------------------------------------------------------------
-- 8. COMPLETED RENTAL BOOKING, PAYMENT & EVALUATION REVIEW
-- Customer: Arjun Mehta (tourist@islandride.in)
-- -----------------------------------------------------------------------------

INSERT INTO bookings (
    id, public_id, booking_reference, idempotency_key, user_id, vehicle_id, business_id,
    pickup_location_id, return_location_id, start_time, end_time, total_days, total_hours,
    currency, daily_rate, base_rental_amount, seasonal_multiplier, tax_amount, gst_percentage,
    commission_rate_snapshot, security_deposit_amount, total_payable_amount, advance_paid_amount,
    pickup_balance_due, status, payment_summary_status, payment_mode, booking_mode,
    customer_dl_number, dl_confirmed, completed_at
)
VALUES
(8001, 'bkg_demo_arjun_8001', 'BK-2026-DEMO-01', 'idemp_demo_bkg_8001', 1010, 3001, 2001,
 3, 3, NOW(6) - INTERVAL 5 DAY, NOW(6) - INTERVAL 3 DAY, 2, 48,
 'INR', 550.00, 1100.00, 1.00, 55.00, 5.00,
 4.00, 1000.00, 1155.00, 1155.00,
 0.00, 'COMPLETED', 'PAID_IN_FULL', 'FULL', 'INSTANT',
 'DL-04-20220098765', 1, NOW(6) - INTERVAL 3 DAY)
ON DUPLICATE KEY UPDATE status = VALUES(status);

INSERT INTO payments (
    id, public_id, booking_id, amount, currency, payment_type, is_deposit,
    payment_method, gateway_provider, gateway_order_id, gateway_payment_id,
    status, captured_at, idempotency_key
)
VALUES
(9001, 'pay_demo_8001_advance', 8001, 1155.00, 'INR', 'RENTAL_ADVANCE', 0,
 'GATEWAY', 'RAZORPAY', 'order_demo_rzp_8001', 'pay_demo_rzp_8001',
 'CAPTURED', NOW(6) - INTERVAL 5 DAY, 'idemp_demo_pay_8001')
ON DUPLICATE KEY UPDATE status = VALUES(status);

INSERT INTO reviews (
    id, public_id, booking_id, user_id, vehicle_id, business_id, rating,
    review_text, partner_reply, partner_replied_at, status
)
VALUES
(10001, 'rev_demo_arjun_10001', 8001, 1010, 3001, 2001, 5,
 '[VERIFIED DEMO REVIEW - FICTIONAL SAMPLE FOR SYSTEM EVALUATION] Immaculate scooter in pristine condition! Picked it up directly at Havelock Jetty within 5 minutes of disembarking the ferry. Smooth ride all the way to Radhanagar and Kalapathar beach.',
 'Thank you Arjun! Glad you enjoyed your ride across Swaraj Dweep. We look forward to hosting you again on your next island holiday!',
 NOW(6) - INTERVAL 2 DAY, 'PUBLISHED')
ON DUPLICATE KEY UPDATE rating = VALUES(rating);

-- -----------------------------------------------------------------------------
-- 9. CAB BOOKING FOR DEMO EVALUATION
-- -----------------------------------------------------------------------------

INSERT INTO cab_bookings (
    id, public_id, booking_reference, customer_user_id, business_id, vehicle_id, driver_id,
    category_id, island_id, trip_purpose, duration_type, pickup_time, return_time,
    duration_hours, duration_days, pickup_location_name, destination_name,
    passenger_count, luggage_count, customer_name, customer_phone, customer_email,
    base_hire_amount, duration_rate, included_km, driver_allowance_amount,
    applicable_taxes, platform_commission_amount, total_amount, payment_status, trip_status
)
VALUES
(11001, 'cab_bkg_demo_11001', 'CAB-2026-DEMO-01', 1010, 2002, 5001, 4001,
 2, 1, 'AIRPORT_TRANSFER', 'HOURLY', NOW(6) + INTERVAL 1 DAY, NOW(6) + INTERVAL 1 DAY + INTERVAL 4 HOUR,
 4, 1, 'Veer Savarkar International Airport (IXZ)', 'Corbyns Cove Beach Resort, Port Blair',
 2, 2, 'Arjun Mehta', '+91 98111 22334', 'tourist@islandride.in',
 1800.00, 450.00, 40, 0.00,
 90.00, 72.00, 1890.00, 'PAID', 'CONFIRMED')
ON DUPLICATE KEY UPDATE trip_status = VALUES(trip_status);

