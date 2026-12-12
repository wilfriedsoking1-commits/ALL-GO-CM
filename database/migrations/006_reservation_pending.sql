-- Recherche par UUID de demande et période. La borne temporelle est fournie
-- par la requête : PostgreSQL interdit now() dans le prédicat d'un index.
CREATE INDEX IF NOT EXISTS idx_reservation_pending
    ON reservation (request_id, created_at DESC)
    WHERE request_id IS NOT NULL;
