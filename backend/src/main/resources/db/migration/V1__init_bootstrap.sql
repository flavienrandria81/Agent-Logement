-- Phase 2 Bootstrap Migration: verifies PostgreSQL & Flyway readiness.
-- Full domain tables (users, properties, offers, contracts, payments, etc.) will be introduced in Phase 3.

CREATE TABLE IF NOT EXISTS backend_bootstrap_metadata (
    id SMALLINT PRIMARY KEY,
    service_name VARCHAR(64) NOT NULL,
    schema_phase VARCHAR(32) NOT NULL,
    initialized_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO backend_bootstrap_metadata (id, service_name, schema_phase)
VALUES (1, 'madaimmo-backend', 'PHASE_2_BOOTSTRAP')
ON CONFLICT (id) DO UPDATE
SET schema_phase = EXCLUDED.schema_phase;
