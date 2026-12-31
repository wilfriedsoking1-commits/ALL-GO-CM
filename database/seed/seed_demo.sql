-- Seed de demonstration fictif et idempotent (ALL GO CM MVP - M2-B07)
-- Toutes les donnees sont fictives (_DEMO). Mot de passe demo des comptes: AllGoDemo#2026
-- Les departs sont generes relativement a la date du jour (J+1 a J+7, fuseau Africa/Douala).

-- 1. Villes (5)
INSERT INTO ville (id, nom, region, latitude, longitude) VALUES
    ('11111111-1111-4111-8111-111111111101', 'Yaoundé',   'Centre',     3.8480, 11.5021),
    ('11111111-1111-4111-8111-111111111102', 'Douala',    'Littoral',   4.0511,  9.7679),
    ('11111111-1111-4111-8111-111111111103', 'Bafoussam', 'Ouest',      5.4737, 10.4179),
    ('11111111-1111-4111-8111-111111111104', 'Bamenda',   'Nord-Ouest', 5.9631, 10.1591),
    ('11111111-1111-4111-8111-111111111105', 'Garoua',    'Nord',       9.3014, 13.3977)
ON CONFLICT (id) DO NOTHING;

-- 2. Entreprises de transport (3)
INSERT INTO entreprise_transport (id, nom, siren, description) VALUES
    ('22222222-2222-4222-8222-222222222201', 'Touristique Express _DEMO', 'DEMO-CM-001', 'Lignes interurbaines de demonstration _DEMO'),
    ('22222222-2222-4222-8222-222222222202', 'Finexs Voyages _DEMO',      'DEMO-CM-002', 'Transport bus VIP et standard de demonstration _DEMO'),
    ('22222222-2222-4222-8222-222222222203', 'Camrail Interurbain _DEMO', 'DEMO-CM-003', 'Lignes ferroviaires et correspondances _DEMO')
ON CONFLICT (id) DO NOTHING;

-- 3. Agences (9) : 4 a Yaounde (Mvan, Nsam, Ndokoti, Bonamoussadi), 2 a Douala, 1 a Bafoussam, 1 a Bamenda, 1 a Garoua
INSERT INTO agence (id, entreprise_id, nom, ville_id, district, adresse, latitude, longitude, services, active) VALUES
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', '22222222-2222-4222-8222-222222222201', 'Agence Mvan Touristique _DEMO',    '11111111-1111-4111-8111-111111111101', 'Mvan',         'Carrefour Mvan, Yaounde _DEMO',         3.8214, 11.5153, ARRAY['BUS','TAXI']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d57', '22222222-2222-4222-8222-222222222202', 'Agence Nsam Finexs _DEMO',         '11111111-1111-4111-8111-111111111101', 'Nsam',         'Carrefour Nsam, Yaounde _DEMO',         3.8336, 11.5108, ARRAY['BUS','TAXI']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d58', '22222222-2222-4222-8222-222222222202', 'Agence Ndokoti Express _DEMO',     '11111111-1111-4111-8111-111111111101', 'Ndokoti',      'Quartier Ndokoti, Yaounde _DEMO',       3.8602, 11.5224, ARRAY['BUS','MOTO']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d59', '22222222-2222-4222-8222-222222222203', 'Agence Bonamoussadi Rail _DEMO',  '11111111-1111-4111-8111-111111111101', 'Bonamoussadi', 'Secteur Bonamoussadi, Yaounde _DEMO',   3.8812, 11.5194, ARRAY['BUS','TRAIN']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52', '22222222-2222-4222-8222-222222222202', 'Agence Akwa Finexs _DEMO',         '11111111-1111-4111-8111-111111111102', 'Akwa',         'Boulevard de la Liberte _DEMO',         4.0486,  9.6968, ARRAY['BUS','MOTO']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d53', '22222222-2222-4222-8222-222222222203', 'Gare Bessengue Rail _DEMO',        '11111111-1111-4111-8111-111111111102', 'Bessengue',    'Place de la Gare Bessengue _DEMO',      4.0575,  9.7062, ARRAY['TRAIN','BUS']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d54', '22222222-2222-4222-8222-222222222201', 'Agence Djeleng Bafoussam _DEMO',   '11111111-1111-4111-8111-111111111103', 'Djeleng',      'Avenue de l''Ouest _DEMO',              5.4750, 10.4201, ARRAY['BUS','TAXI']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d55', '22222222-2222-4222-8222-222222222202', 'Agence Commercial Bamenda _DEMO',  '11111111-1111-4111-8111-111111111104', 'Commercial',   'Commercial Avenue _DEMO',               5.9597, 10.1459, ARRAY['BUS']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d56', '22222222-2222-4222-8222-222222222201', 'Agence Plateau Garoua _DEMO',      '11111111-1111-4111-8111-111111111105', 'Plateau',      'Quartier Plateau _DEMO',                9.3052, 13.3941, ARRAY['BUS','AVION']::VARCHAR(10)[], true)
ON CONFLICT (id) DO NOTHING;

-- 4. Trajets (8) - inclut 9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a (request-examples.json)
INSERT INTO trajet (id, origine_ville_id, destination_ville_id, nom_affiche) VALUES
    ('9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a', '11111111-1111-4111-8111-111111111101', '11111111-1111-4111-8111-111111111102', 'Yaoundé → Douala'),
    ('9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b', '11111111-1111-4111-8111-111111111102', '11111111-1111-4111-8111-111111111101', 'Douala → Yaoundé'),
    ('9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1c', '11111111-1111-4111-8111-111111111101', '11111111-1111-4111-8111-111111111103', 'Yaoundé → Bafoussam'),
    ('9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1d', '11111111-1111-4111-8111-111111111103', '11111111-1111-4111-8111-111111111101', 'Bafoussam → Yaoundé'),
    ('9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1e', '11111111-1111-4111-8111-111111111102', '11111111-1111-4111-8111-111111111103', 'Douala → Bafoussam'),
    ('9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1f', '11111111-1111-4111-8111-111111111103', '11111111-1111-4111-8111-111111111104', 'Bafoussam → Bamenda'),
    ('9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b20', '11111111-1111-4111-8111-111111111101', '11111111-1111-4111-8111-111111111105', 'Yaoundé → Garoua'),
    ('9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b21', '11111111-1111-4111-8111-111111111105', '11111111-1111-4111-8111-111111111101', 'Garoua → Yaoundé')
ON CONFLICT (id) DO NOTHING;

-- 5. Departs programmes (30) : J+1 a J+7 relatifs a la date du jour Africa/Douala
-- Inclut d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31 (4 tarifs), ...0d32 (places_dispo = 1), ...0d47 (DEPARTED)
-- Zero depart OPEN passe : heures distinctes par (agence_id, type_service) pour rafraichissement idempotent sans collision UNIQUE
WITH today AS (
    SELECT (CURRENT_TIMESTAMP AT TIME ZONE 'Africa/Douala')::date AS d
),
rows(id, agence_id, trajet_id, type_service, day_offset, heure_depart, capacite_totale, places_dispo, statut) AS (
    VALUES
        -- J+1 : 4 agences de Yaounde vers Douala + agences regionales
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'BUS',    1, TIME '07:30:00',  70, 20, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d32'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'BUS',    1, TIME '09:00:00',  50,  1, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d49'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d57'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'BUS',    1, TIME '08:00:00',  65, 30, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d4a'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d58'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'BUS',    1, TIME '10:15:00',  55, 25, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d4b'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d59'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'TRAIN',  1, TIME '14:00:00', 100, 60, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d33'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1c'::uuid, 'BUS',    1, TIME '11:00:00',  50, 32, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d34'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b20'::uuid, 'BUS',    1, TIME '18:30:00',  60, 45, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d35'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b'::uuid, 'BUS',    1, TIME '06:30:00',  70, 18, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d36'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1e'::uuid, 'BUS',    1, TIME '10:00:00',  50, 24, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d37'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d53'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b'::uuid, 'TRAIN',  1, TIME '08:00:00', 120, 80, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d38'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d54'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1d'::uuid, 'BUS',    1, TIME '07:00:00',  55, 29, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d39'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d54'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1f'::uuid, 'TAXI',   1, TIME '13:00:00',  12,  6, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3a'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d56'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b21'::uuid, 'AVION',  1, TIME '15:00:00',  80, 40, 'OPEN'),
        -- J+2
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3b'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'BUS',    2, TIME '07:45:00',  70, 50, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3c'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'TAXI',   2, TIME '09:30:00',  15,  9, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3d'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b'::uuid, 'BUS',    2, TIME '08:00:00',  70, 42, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3e'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1e'::uuid, 'MOTO',   2, TIME '12:00:00',  10,  7, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3f'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d53'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b'::uuid, 'TRAIN',  2, TIME '14:00:00', 120, 95, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d40'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d55'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1f'::uuid, 'BUS',    2, TIME '06:45:00',  50, 31, 'OPEN'),
        -- J+3
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d41'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'BUS',    3, TIME '08:15:00',  70, 65, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d42'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b'::uuid, 'BUS',    3, TIME '08:30:00',  70, 60, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d43'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d54'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1d'::uuid, 'BUS',    3, TIME '10:30:00',  55, 44, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d44'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d56'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b21'::uuid, 'BUS',    3, TIME '19:00:00',  60, 52, 'OPEN'),
        -- J+4
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d45'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1c'::uuid, 'BUS',    4, TIME '07:00:00',  50, 48, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d46'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'BUS',    4, TIME '16:00:00',  50,  0, 'FULL'),
        -- J+5
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d4c'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d57'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'BUS',    5, TIME '09:15:00',  65, 50, 'OPEN'),
        -- J+6
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d4d'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d58'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'BUS',    6, TIME '11:30:00',  55, 42, 'OPEN'),
        -- J+7
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d4e'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d59'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'BUS',    7, TIME '13:45:00',  70, 58, 'OPEN'),
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d48'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b'::uuid, 'BUS',    7, TIME '20:00:00',  50, 50, 'CANCELLED'),
        -- Passe DEPARTED uniquement (jamais OPEN)
        ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d47'::uuid, 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51'::uuid, '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a'::uuid, 'BUS',   -5, TIME '06:00:00',  50, 12, 'DEPARTED')
)
INSERT INTO depart_programme (id, agence_id, trajet_id, type_service, date_depart, heure_depart, capacite_totale, places_dispo, statut)
SELECT r.id, r.agence_id, r.trajet_id, r.type_service, (t.d + r.day_offset), r.heure_depart, r.capacite_totale, r.places_dispo, r.statut
FROM rows r
CROSS JOIN today t
ON CONFLICT (id) DO UPDATE SET
    agence_id = EXCLUDED.agence_id,
    trajet_id = EXCLUDED.trajet_id,
    type_service = EXCLUDED.type_service,
    date_depart = EXCLUDED.date_depart,
    heure_depart = EXCLUDED.heure_depart,
    capacite_totale = EXCLUDED.capacite_totale,
    places_dispo = EXCLUDED.places_dispo,
    statut = EXCLUDED.statut;

-- 6. Tarifs (30) - inclut 7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a70, le depart a 4 tarifs et tous les departs J+1..J+7
INSERT INTO tarif (id, depart_id, categorie, prix_xaf) VALUES
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a70', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31', 'STANDARD',  5000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a71', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31', 'VIP',       8000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a72', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31', 'AFFAIRE',  12000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a73', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31', 'TOURISTE',  6500),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a74', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d32', 'STANDARD',  5500),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a75', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d33', 'STANDARD',  4500),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a76', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d34', 'STANDARD', 14000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a77', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d35', 'STANDARD',  5000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a78', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d35', 'VIP',       8500),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a79', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d36', 'STANDARD',  4000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7a', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d37', 'STANDARD',  6000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7b', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d38', 'STANDARD',  4500),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7c', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d39', 'STANDARD',  3000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7d', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3a', 'AFFAIRE',  65000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7e', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3b', 'STANDARD',  5000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7f', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d41', 'VIP',       8000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a80', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d49', 'STANDARD',  4800),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a81', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d49', 'VIP',       7800),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a82', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d4a', 'STANDARD',  5200),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a83', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d4a', 'VIP',       8500),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a84', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d4b', 'STANDARD',  6000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a85', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3c', 'STANDARD',  7000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a86', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3d', 'STANDARD',  5000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a87', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3e', 'STANDARD',  2500),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a88', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3f', 'STANDARD',  6000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a89', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d40', 'STANDARD',  3500),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a8a', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d42', 'STANDARD',  5000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a8b', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d43', 'STANDARD',  4500),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a8c', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d44', 'STANDARD', 14000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a8d', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d45', 'STANDARD',  4500),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a8e', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d4c', 'STANDARD',  5000),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a8f', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d4d', 'STANDARD',  5200),
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a90', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d4e', 'STANDARD',  5500)
ON CONFLICT (id) DO NOTHING;

-- 7. Utilisateurs (10: 2 PLATFORM_ADMIN, 3 AGENCY_MANAGER, 5 TRAVELER)
-- Mot de passe demo uniquement (AllGoDemo#2026) hache avec PBKDF2-SHA256 600000 iterations
INSERT INTO users (id, email, password_hash, display_name, role, agency_id, enabled) VALUES
    ('33333333-3333-4333-8333-333333333301', 'admin1@allgo-demo.cm',           'pbkdf2-sha256$600000$zCvt9ec7Wl62nYKag88RKQ==$BdHzUqozL9jk60/m2vAEq2gmUdhws/fdr0CbprVuPV0=', 'Admin Plateforme 1 _DEMO',  'PLATFORM_ADMIN', NULL, true),
    ('33333333-3333-4333-8333-333333333302', 'admin2@allgo-demo.cm',           'pbkdf2-sha256$600000$w7j4C+nUeLpaiy4L7SSmsA==$+DVNDXVAKdY9OhYaOOOKfCRtSjsY+8TU0jQY0azwGpI=', 'Admin Plateforme 2 _DEMO',  'PLATFORM_ADMIN', NULL, true),
    ('33333333-3333-4333-8333-333333333303', 'manager.mvan@allgo-demo.cm',     'pbkdf2-sha256$600000$xjVNkMO2nAE5pz6ZXSwH7w==$+a1Y8Zsvbjl6s24xXL6MH2nUa46qZv/4jiAV6AR0X4o=', 'Manager Mvan _DEMO',        'AGENCY_MANAGER', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', true),
    ('33333333-3333-4333-8333-333333333304', 'manager.akwa@allgo-demo.cm',     'pbkdf2-sha256$600000$vX3F2hzlpM/0FP5dqWQZqg==$Nl/H9iqaX/YYP1sfU5Y5GV5ThiRxoaKTK2TqWWwGaiE=', 'Manager Akwa _DEMO',        'AGENCY_MANAGER', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52', true),
    ('33333333-3333-4333-8333-333333333305', 'manager.rail@allgo-demo.cm',     'pbkdf2-sha256$600000$YyF3hhxyqL5dmgq3ekAkrw==$Qc9sMEIyxkCgLjT2WtLNfpuQLGwlRLDj5betAkvPZg4=', 'Manager Bessengue _DEMO',   'AGENCY_MANAGER', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d53', true),
    ('33333333-3333-4333-8333-333333333306', 'voyageur1@allgo-demo.cm',        'pbkdf2-sha256$600000$WPVC1j0KYNLCTPBMC6YaaQ==$7SbKplEaGBl6Qkhjc8SIiPXroDXtBA32R1dU6hAN+go=', 'Alice Nguegni _DEMO',       'TRAVELER',       NULL, true),
    ('33333333-3333-4333-8333-333333333307', 'voyageur2@allgo-demo.cm',        'pbkdf2-sha256$600000$kU63X83tbg81VMblReAgTg==$AtqoxHJJqGmbniL2edfzZI7S7UVUrG9pSzk2BaJd6GQ=', 'Bruno Fotso _DEMO',         'TRAVELER',       NULL, true),
    ('33333333-3333-4333-8333-333333333308', 'voyageur3@allgo-demo.cm',        'pbkdf2-sha256$600000$Fe1S2MiNp9/gMrRe/e5f5Q==$Gv/WgD87+bIz2JH3bUhITZsZCJyp/Mp2XTeVBUWYQ1w=', 'Clarisse Mbarga _DEMO',     'TRAVELER',       NULL, true),
    ('33333333-3333-4333-8333-333333333309', 'voyageur4@allgo-demo.cm',        'pbkdf2-sha256$600000$jeXu37XBaYQMBF3IvtwIHg==$xGL9Y3AWn7p40Op24UZkOyj1StxoLGAPNSuY1Vgj53M=', 'David Tchinda _DEMO',       'TRAVELER',       NULL, true),
    ('33333333-3333-4333-8333-333333333310', 'voyageur5@allgo-demo.cm',        'pbkdf2-sha256$600000$8/26MRjM5hTG/4Ev8+bcpg==$QtuiBBWnbwbL/rQv8/YQmyoNF00v32cPLCgaFwOBN9o=', 'Esther Ngo _DEMO',          'TRAVELER',       NULL, true)
ON CONFLICT (id) DO NOTHING;

UPDATE agence SET manager_user_id = '33333333-3333-4333-8333-333333333303' WHERE id = 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51' AND manager_user_id IS NULL;
UPDATE agence SET manager_user_id = '33333333-3333-4333-8333-333333333304' WHERE id = 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52' AND manager_user_id IS NULL;
UPDATE agence SET manager_user_id = '33333333-3333-4333-8333-333333333305' WHERE id = 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d53' AND manager_user_id IS NULL;

-- 8. Reservations d'exemple (5) + Billets (5) cales sur J+1
WITH j1 AS (
    SELECT ((CURRENT_TIMESTAMP AT TIME ZONE 'Africa/Douala')::date + 1) AS d
),
res_rows(id, reference, user_id, depart_id, tarif_id, prix_xaf, heure_depart, statut, payment_state, request_id) AS (
    VALUES
        ('44444444-4444-4444-8444-444444444401'::uuid, 'ALLGO-DEMO01', '33333333-3333-4333-8333-333333333306'::uuid, 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31'::uuid, '7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a70'::uuid,  5000, TIME '07:30:00', 'CONFIRMED', 'UNPAID', '55555555-5555-4555-8555-555555555501'::uuid),
        ('44444444-4444-4444-8444-444444444402'::uuid, 'ALLGO-DEMO02', '33333333-3333-4333-8333-333333333307'::uuid, 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31'::uuid, '7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a71'::uuid,  8000, TIME '07:30:00', 'CONFIRMED', 'UNPAID', '55555555-5555-4555-8555-555555555502'::uuid),
        ('44444444-4444-4444-8444-444444444403'::uuid, 'ALLGO-DEMO03', '33333333-3333-4333-8333-333333333308'::uuid, 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d35'::uuid, '7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a77'::uuid,  5000, TIME '06:30:00', 'CONFIRMED', 'UNPAID', '55555555-5555-4555-8555-555555555503'::uuid),
        ('44444444-4444-4444-8444-444444444404'::uuid, 'ALLGO-DEMO04', '33333333-3333-4333-8333-333333333309'::uuid, 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d37'::uuid, '7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7a'::uuid,  6000, TIME '08:00:00', 'CANCELLED', 'UNPAID', '55555555-5555-4555-8555-555555555504'::uuid),
        ('44444444-4444-4444-8444-444444444405'::uuid, 'ALLGO-DEMO05', '33333333-3333-4333-8333-333333333310'::uuid, 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3a'::uuid, '7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7d'::uuid, 65000, TIME '15:00:00', 'CONFIRMED', 'UNPAID', '55555555-5555-4555-8555-555555555505'::uuid)
)
INSERT INTO reservation (id, reference, user_id, depart_id, tarif_id, prix_xaf, date_depart_fige, statut, payment_state, request_id)
SELECT r.id, r.reference, r.user_id, r.depart_id, r.tarif_id, r.prix_xaf,
       ((j1.d + r.heure_depart) AT TIME ZONE 'Africa/Douala'), r.statut, r.payment_state, r.request_id
FROM res_rows r
CROSS JOIN j1
ON CONFLICT (id) DO UPDATE SET
    date_depart_fige = EXCLUDED.date_depart_fige;

WITH j1 AS (
    SELECT ((CURRENT_TIMESTAMP AT TIME ZONE 'Africa/Douala')::date + 1) AS d
)
INSERT INTO billet (id, reservation_id, data_structured)
SELECT v.id, v.reservation_id,
       jsonb_build_object(
           'reference', v.reference,
           'agencyName', v.agency_name,
           'operator', v.operator_name,
           'origin', v.origin_city,
           'destination', v.dest_city,
           'departureAt', to_char(((j1.d + v.heure_depart) AT TIME ZONE 'Africa/Douala') AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"'),
           'priceXaf', v.prix_xaf,
           'category', v.categorie,
           'passengerName', v.passenger_name,
           'status', v.statut,
           'paymentState', 'UNPAID'
       )
FROM (VALUES
    ('66666666-6666-4666-8666-666666666601'::uuid, '44444444-4444-4444-8444-444444444401'::uuid, 'ALLGO-DEMO01', 'Agence Mvan Touristique _DEMO', 'Touristique Express _DEMO', 'Yaoundé', 'Douala',  TIME '07:30:00',  5000, 'STANDARD', 'Alice Nguegni _DEMO',   'CONFIRMED'),
    ('66666666-6666-4666-8666-666666666602'::uuid, '44444444-4444-4444-8444-444444444402'::uuid, 'ALLGO-DEMO02', 'Agence Mvan Touristique _DEMO', 'Touristique Express _DEMO', 'Yaoundé', 'Douala',  TIME '07:30:00',  8000, 'VIP',      'Bruno Fotso _DEMO',     'CONFIRMED'),
    ('66666666-6666-4666-8666-666666666603'::uuid, '44444444-4444-4444-8444-444444444403'::uuid, 'ALLGO-DEMO03', 'Agence Akwa Finexs _DEMO',      'Finexs Voyages _DEMO',      'Douala',  'Yaoundé', TIME '06:30:00',  5000, 'STANDARD', 'Clarisse Mbarga _DEMO', 'CONFIRMED'),
    ('66666666-6666-4666-8666-666666666604'::uuid, '44444444-4444-4444-8444-444444444404'::uuid, 'ALLGO-DEMO04', 'Gare Bessengue Rail _DEMO',     'Camrail Interurbain _DEMO', 'Douala',  'Yaoundé', TIME '08:00:00',  6000, 'STANDARD', 'David Tchinda _DEMO',   'CANCELLED'),
    ('66666666-6666-4666-8666-666666666605'::uuid, '44444444-4444-4444-8444-444444444405'::uuid, 'ALLGO-DEMO05', 'Agence Plateau Garoua _DEMO',   'Touristique Express _DEMO', 'Garoua',  'Yaoundé', TIME '15:00:00', 65000, 'AFFAIRE',  'Esther Ngo _DEMO',      'CONFIRMED')
) AS v(id, reservation_id, reference, agency_name, operator_name, origin_city, dest_city, heure_depart, prix_xaf, categorie, passenger_name, statut)
CROSS JOIN j1
ON CONFLICT (id) DO UPDATE SET
    data_structured = EXCLUDED.data_structured;
