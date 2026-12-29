-- Migration 004: Utilisateurs, roles, et tables d'idempotence persistante (ALL GO CM MVP)

CREATE TABLE IF NOT EXISTS users (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(90) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    role VARCHAR(16) NOT NULL DEFAULT 'TRAVELER'
        CHECK (role IN ('TRAVELER', 'AGENCY_MANAGER', 'PLATFORM_ADMIN')),
    agency_id UUID NULL REFERENCES agence(id),
    enabled BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (email = LOWER(BTRIM(email))),
    CHECK (role <> 'AGENCY_MANAGER' OR agency_id IS NOT NULL)
);

CREATE INDEX IF NOT EXISTS idx_users_agency ON users (agency_id);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_agence_manager_user'
    ) THEN
        ALTER TABLE agence
            ADD CONSTRAINT fk_agence_manager_user
            FOREIGN KEY (manager_user_id) REFERENCES users(id);
    END IF;
END $$;

-- Idempotence persistante des mutations authentifiees (CREATE_BOOKING, CANCEL_BOOKING)
CREATE TABLE IF NOT EXISTS request_results (
    user_id UUID NOT NULL REFERENCES users(id),
    request_id UUID NOT NULL,
    action VARCHAR(40) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    result_json JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, request_id)
);

CREATE INDEX IF NOT EXISTS idx_reqres_user_reqid ON request_results (user_id, request_id);
CREATE INDEX IF NOT EXISTS idx_reqres_created_at ON request_results (created_at);

-- Idempotence persistante de REGISTER (evite la creation d'un second compte sur rejeu UDP)
CREATE TABLE IF NOT EXISTS registration_requests (
    request_id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    user_id UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_regreq_created_at ON registration_requests (created_at);
