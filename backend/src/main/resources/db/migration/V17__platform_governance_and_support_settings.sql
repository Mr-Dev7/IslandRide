-- =============================================================================
-- IslandRide — Migration V17: Platform Governance, Operational Settings & Audit Indexing
-- =============================================================================

-- 1. Indexing optimizations for audit logs and system settings
ALTER TABLE audit_logs
    ADD INDEX idx_audit_action (action);

-- 2. Seed default platform operational and policy parameters
INSERT IGNORE INTO system_settings (setting_key, setting_value, description, data_type, is_public) VALUES
    ('platform.display.name', 'IslandRide Andaman', 'Public brand name of the vehicle rental marketplace', 'STRING', TRUE),
    ('platform.support.email', 'support@islandride.in', 'Official tourist and partner support email', 'STRING', TRUE),
    ('platform.support.phone', '+91 98765 43210', 'Helpline phone number for island operations', 'STRING', TRUE),
    ('rental.operating.hours.start', '07:00', 'Daily operating start time for vehicle pickup and return (IST)', 'STRING', TRUE),
    ('rental.operating.hours.end', '21:00', 'Daily operating close time for vehicle pickup and return (IST)', 'STRING', TRUE),
    ('convenience.fee.flat', '99.00', 'Standard platform convenience fee per booking (INR)', 'NUMBER', TRUE),
    ('tax.gst.rate', '18.00', 'Goods & Services Tax rate percentage applied to rental fees', 'NUMBER', TRUE),
    ('cancellation.refund.tier1.hours', '48', 'Hours prior to pickup for 100% rental refund eligibility', 'NUMBER', FALSE),
    ('cancellation.refund.tier2.hours', '24', 'Hours prior to pickup for 50% rental refund eligibility', 'NUMBER', FALSE);

