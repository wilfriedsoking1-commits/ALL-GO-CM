-- Migration 003: Trajets, departs programmes et tarifs (ALL GO CM MVP)

CREATE TABLE IF NOT EXISTS trajet (
    id UUID PRIMARY KEY,
    origine_ville_id UUID NOT NULL REFERENCES ville(id),
    destination_ville_id UUID NOT NULL REFERENCES ville(id),
    nom_affiche VARCHAR(80) NOT NULL,
    CHECK (origine_ville_id <> destination_ville_id),
    UNIQUE (origine_ville_id, destination_ville_id)
);

CREATE INDEX IF NOT EXISTS idx_trajet_origine ON trajet (origine_ville_id);
CREATE INDEX IF NOT EXISTS idx_trajet_destination ON trajet (destination_ville_id);

CREATE TABLE IF NOT EXISTS depart_programme (
    id UUID PRIMARY KEY,
    agence_id UUID NOT NULL REFERENCES agence(id),
    trajet_id UUID NOT NULL REFERENCES trajet(id),
    type_service VARCHAR(10) NOT NULL
        CHECK (type_service IN ('TAXI', 'MOTO', 'BUS', 'TRAIN', 'AVION')),
    date_depart DATE NOT NULL,
    heure_depart TIME NOT NULL,
    capacite_totale INTEGER NOT NULL CHECK (capacite_totale > 0 AND capacite_totale <= 500),
    places_dispo INTEGER NOT NULL DEFAULT 0
        CHECK (places_dispo >= 0 AND places_dispo <= capacite_totale),
    statut VARCHAR(10) NOT NULL DEFAULT 'OPEN'
        CHECK (statut IN ('OPEN', 'DEPARTED', 'CANCELLED', 'FULL')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (agence_id, date_depart, heure_depart, type_service)
);

CREATE INDEX IF NOT EXISTS idx_depart_trajet_date ON depart_programme (trajet_id, date_depart);
CREATE INDEX IF NOT EXISTS idx_depart_agence_date ON depart_programme (agence_id, date_depart);
CREATE INDEX IF NOT EXISTS idx_depart_statut ON depart_programme (statut);

CREATE TABLE IF NOT EXISTS tarif (
    id UUID PRIMARY KEY,
    depart_id UUID NOT NULL REFERENCES depart_programme(id) ON DELETE CASCADE,
    categorie VARCHAR(20) NOT NULL
        CHECK (categorie IN ('STANDARD', 'VIP', 'AFFAIRE', 'TOURISTE')),
    prix_xaf INTEGER NOT NULL CHECK (prix_xaf >= 0 AND prix_xaf <= 10000000),
    UNIQUE (depart_id, categorie)
);

CREATE INDEX IF NOT EXISTS idx_tarif_depart ON tarif (depart_id);
