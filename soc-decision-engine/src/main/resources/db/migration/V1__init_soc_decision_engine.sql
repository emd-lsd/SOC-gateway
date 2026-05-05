CREATE TABLE IF NOT EXISTS roles (
    id INTEGER PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE,
    permissions JSONB NOT NULL
);

CREATE TABLE IF NOT EXISTS users (
    id UUID PRIMARY KEY,
    username VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role_id INTEGER NOT NULL REFERENCES roles(id),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS tpp_registry (
    id UUID PRIMARY KEY,
    client_id VARCHAR(255) NOT NULL UNIQUE,
    org_name VARCHAR(255),
    status VARCHAR(50) NOT NULL,
    registered_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS tpp_historical_profiles (
    id UUID PRIMARY KEY,
    tpp_id UUID NOT NULL REFERENCES tpp_registry(id),
    profile_date DATE NOT NULL,
    metric_name VARCHAR(100) NOT NULL,
    agg_median NUMERIC(10,4),
    agg_mad NUMERIC(10,4),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS incidents (
    id UUID PRIMARY KEY,
    incident_id VARCHAR(255) NOT NULL UNIQUE,
    tpp_id UUID NOT NULL REFERENCES tpp_registry(id),
    event_timestamp TIMESTAMPTZ NOT NULL,
    window_start TIMESTAMPTZ,
    window_end TIMESTAMPTZ,
    tripped_metric VARCHAR(100) NOT NULL,
    baseline_median NUMERIC(10,4),
    baseline_mad NUMERIC(10,4),
    current_window_value NUMERIC(10,4),
    calculated_robust_z_score NUMERIC(10,4),
    threshold NUMERIC(10,4),
    algorithm VARCHAR(100),
    history_windows_count INTEGER,
    recent_endpoints_accessed JSONB,
    raw_incident JSONB NOT NULL,
    status VARCHAR(50) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS ai_verdicts (
    id UUID PRIMARY KEY,
    incident_id UUID NOT NULL UNIQUE REFERENCES incidents(id),
    provider VARCHAR(100) NOT NULL,
    model VARCHAR(150) NOT NULL,
    risk_level VARCHAR(50) NOT NULL,
    confidence_score NUMERIC(5,4) NOT NULL,
    attack_type VARCHAR(50),
    recommended_action VARCHAR(50) NOT NULL,
    block_ttl_seconds INTEGER,
    reasoning_text TEXT,
    reasoning_summary TEXT,
    operator_note TEXT,
    raw_prompt TEXT,
    structured_output JSONB NOT NULL,
    raw_response JSONB,
    is_processed_by_soc BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS automated_responses (
    id UUID PRIMARY KEY,
    incident_id UUID NOT NULL UNIQUE REFERENCES incidents(id),
    action_taken VARCHAR(50) NOT NULL,
    redis_key VARCHAR(255),
    block_ttl_sec INTEGER,
    source VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    reason TEXT,
    executed_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS soc_audit_logs (
    id UUID PRIMARY KEY,
    incident_id UUID REFERENCES incidents(id),
    user_id UUID REFERENCES users(id),
    tpp_id UUID REFERENCES tpp_registry(id),
    manual_action VARCHAR(50) NOT NULL,
    resolution_comment TEXT,
    details JSONB,
    logged_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_incidents_tpp_timestamp ON incidents(tpp_id, event_timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_incidents_status_timestamp ON incidents(status, event_timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_ai_verdicts_risk_confidence ON ai_verdicts(risk_level, confidence_score);
CREATE INDEX IF NOT EXISTS idx_automated_responses_status_expires ON automated_responses(status, expires_at);
CREATE INDEX IF NOT EXISTS idx_soc_audit_incident_logged ON soc_audit_logs(incident_id, logged_at DESC);

INSERT INTO roles(id, name, permissions)
VALUES
    (1, 'ADMIN', '{"incidents":["read","write"],"tpp":["read","write"],"settings":["read","write"],"users":["read","write"]}'::jsonb),
    (2, 'SOC_ANALYST', '{"incidents":["read","write"],"tpp":["read"],"settings":["read"],"users":["read"]}'::jsonb)
ON CONFLICT (id) DO NOTHING;
