-- Migration 001: Table des villes (ALL GO CM MVP)
-- Idempotente et sans privilège superutilisateur requis.

CREATE TABLE IF NOT EXISTS ville (
    id UUID PRIMARY KEY,
    nom VARCHAR(80) NOT NULL UNIQUE,
    region VARCHAR(80) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180)
);

CREATE INDEX IF NOT EXISTS idx_ville_nom ON ville (nom);
CREATE INDEX IF NOT EXISTS idx_ville_nom_lower ON ville (LOWER(nom));
CREATE INDEX IF NOT EXISTS idx_ville_coords ON ville (latitude, longitude);
