-- =============================================================================
-- IslandRide — Migration V21: Relax primary_island_id to nullable for backward compatibility
-- Modules: com.islandride.partner
-- =============================================================================

ALTER TABLE businesses
    MODIFY COLUMN primary_island_id BIGINT UNSIGNED NULL;

