-- Phase 3 Migration V6: Composite analytics indexes, finalized-only statistics views, and schema phase update.

CREATE INDEX idx_contracts_completed_analytics
    ON property_contracts (contract_type, status, completed_at)
    WHERE status IN ('ACTIVE', 'COMPLETED');

CREATE INDEX idx_payments_confirmed_analytics
    ON payment_transactions (contract_id, confirmed_at)
    WHERE status = 'CONFIRMED';

CREATE INDEX idx_commissions_analytics
    ON commission_records (status, transaction_type, created_at)
    WHERE status <> 'CANCELLED';

-- Strict view of truly finalized transactions only (never counts PENDING/ACCEPTED inquiries or DRAFT contracts)
CREATE OR REPLACE VIEW v_finalized_transactions_summary AS
SELECT
    pc.id AS contract_id,
    pc.contract_reference,
    pc.property_id,
    pc.owner_id,
    pc.agent_id,
    pc.client_user_id,
    pc.contract_type,
    pc.amount AS contract_amount_mga,
    p.status AS property_status,
    pc.status AS contract_status,
    pc.client_confirmed_at,
    pc.completed_at,
    COALESCE(SUM(pt.amount_mga) FILTER (WHERE pt.status = 'CONFIRMED'), 0.00)::NUMERIC(18, 2) AS confirmed_paid_mga,
    COUNT(pt.id) FILTER (WHERE pt.status = 'CONFIRMED') AS confirmed_payments_count
FROM property_contracts pc
INNER JOIN properties p ON p.id = pc.property_id
LEFT JOIN payment_transactions pt ON pt.contract_id = pc.id
WHERE p.deleted_at IS NULL
  AND pc.client_confirmed_at IS NOT NULL
  AND (
      (pc.contract_type = 'SALE' AND pc.status = 'COMPLETED' AND p.status = 'SOLD')
      OR (pc.contract_type = 'RENT' AND pc.status IN ('ACTIVE', 'COMPLETED') AND p.status = 'RENTED')
  )
GROUP BY
    pc.id, pc.contract_reference, pc.property_id, pc.owner_id, pc.agent_id,
    pc.client_user_id, pc.contract_type, pc.amount, p.status, pc.status,
    pc.client_confirmed_at, pc.completed_at
HAVING COUNT(pt.id) FILTER (WHERE pt.status = 'CONFIRMED') >= 1
   AND (
       pc.contract_type <> 'SALE'
       OR COALESCE(SUM(pt.amount_mga) FILTER (WHERE pt.status = 'CONFIRMED'), 0.00) >= pc.amount
   );

CREATE OR REPLACE VIEW v_property_lifecycle_stats AS
SELECT
    p.owner_id,
    p.managed_by_agent_id,
    p.property_type,
    p.transaction_type,
    p.status,
    COUNT(*)::BIGINT AS properties_count,
    COALESCE(SUM(p.view_count), 0)::BIGINT AS total_views
FROM properties p
WHERE p.deleted_at IS NULL
GROUP BY p.owner_id, p.managed_by_agent_id, p.property_type, p.transaction_type, p.status;

CREATE OR REPLACE VIEW v_agent_commission_summary AS
SELECT
    cr.agent_id,
    cr.owner_id,
    cr.transaction_type,
    cr.status,
    COUNT(*)::BIGINT AS records_count,
    COALESCE(SUM(cr.total_commission_mga), 0.00)::NUMERIC(18, 2) AS total_commission_mga,
    COALESCE(SUM(cr.agent_amount_mga), 0.00)::NUMERIC(18, 2) AS agent_amount_mga,
    COALESCE(SUM(cr.platform_amount_mga), 0.00)::NUMERIC(18, 2) AS platform_amount_mga
FROM commission_records cr
WHERE cr.status <> 'CANCELLED'
GROUP BY cr.agent_id, cr.owner_id, cr.transaction_type, cr.status;

UPDATE backend_bootstrap_metadata
SET schema_phase = 'PHASE_3_POSTGRES_SCHEMA'
WHERE id = 1;
