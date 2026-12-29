-- Migration 002: Entreprises de transport et agences (ALL GO CM MVP)

CREATE TABLE IF NOT EXISTS entreprise_transport (
    id UUID PRIMARY KEY,
    nom VARCHAR(100) NOT NULL,
    siren VARCHAR(20) UNIQUE,
    description VARCHAR(200),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS agence (
    id UUID PRIMARY KEY,
    entreprise_id UUID NOT NULL REFERENCES entreprise_transport(id),
    nom VARCHAR(100) NOT NULL,
    ville_id UUID NOT NULL REFERENCES ville(id),
    district VARCHAR(80),
    adresse VARCHAR(160),
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    services VARCHAR(10)[] NOT NULL DEFAULT '{}'
        CHECK (services <@ ARRAY['TAXI','MOTO','BUS','TRAIN','AVION']::VARCHAR(10)[]),
    active BOOLEAN NOT NULL DEFAULT true,
    manager_user_id UUID NULL
);

CREATE INDEX IF NOT EXISTS idx_agence_ville ON agence (ville_id);
CREATE INDEX IF NOT EXISTS idx_agence_entreprise ON agence (entreprise_id);
CREATE INDEX IF NOT EXISTS idx_agence_active ON agence (active) WHERE active = true;
CREATE INDEX IF NOT EXISTS idx_agence_services_gin ON agence USING GIN (services);
