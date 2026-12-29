-- Migration 005: Reservations et billets (ALL GO CM MVP)

CREATE TABLE IF NOT EXISTS reservation (
    id UUID PRIMARY KEY,
    reference VARCHAR(16) NOT NULL UNIQUE,
    user_id UUID NOT NULL REFERENCES users(id),
    depart_id UUID NOT NULL REFERENCES depart_programme(id),
    tarif_id UUID NOT NULL REFERENCES tarif(id),
    prix_xaf INTEGER NOT NULL CHECK (prix_xaf >= 0),
    date_depart_fige TIMESTAMPTZ NOT NULL,
    statut VARCHAR(12) NOT NULL DEFAULT 'CONFIRMED'
        CHECK (statut IN ('CONFIRMED', 'CANCELLED', 'DEPARTED')),
    payment_state VARCHAR(12) NOT NULL DEFAULT 'UNPAID'
        CHECK (payment_state IN ('UNPAID', 'PAID', 'REFUNDED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    cancelled_at TIMESTAMPTZ NULL,
    request_id UUID NULL
);

CREATE INDEX IF NOT EXISTS idx_reservation_user ON reservation (user_id, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_reservation_depart ON reservation (depart_id);
CREATE INDEX IF NOT EXISTS idx_reservation_ref ON reservation (reference);
CREATE INDEX IF NOT EXISTS idx_reservation_reqid ON reservation (user_id, request_id)
    WHERE request_id IS NOT NULL;

CREATE TABLE IF NOT EXISTS billet (
    id UUID PRIMARY KEY,
    reservation_id UUID NOT NULL UNIQUE REFERENCES reservation(id) ON DELETE CASCADE,
    data_structured JSONB NOT NULL,
    qr_code_bytes BYTEA NULL,
    generated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
