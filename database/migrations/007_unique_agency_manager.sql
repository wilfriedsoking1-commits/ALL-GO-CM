-- Migration 007: Unicite du manager par agence et d'agence par manager (ALL GO CM MVP - M2-B08)
-- Complete la migration 004 sans la modifier : un seul AGENCY_MANAGER actif par agence et un seul agency_id par manager.

CREATE UNIQUE INDEX IF NOT EXISTS uq_users_one_manager_per_agency
    ON users (agency_id)
    WHERE role = 'AGENCY_MANAGER' AND agency_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_agence_unique_manager_user
    ON agence (manager_user_id)
    WHERE manager_user_id IS NOT NULL;
