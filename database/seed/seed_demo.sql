-- Seed de demonstration fictif et idempotent (ALL GO CM MVP - A03)
-- Toutes les donnees sont fictives (_DEMO). Mot de passe demo des comptes: AllGoDemo#2026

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

-- 3. Agences (6) - inclut b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51 (request-examples.json)
INSERT INTO agence (id, entreprise_id, nom, ville_id, district, adresse, latitude, longitude, services, active) VALUES
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', '22222222-2222-4222-8222-222222222201', 'Agence Mvan Touristique _DEMO',    '11111111-1111-4111-8111-111111111101', 'Mvan',       'Carrefour Mvan, Yaounde _DEMO',    3.8214, 11.5153, ARRAY['BUS','TAXI']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52', '22222222-2222-4222-8222-222222222202', 'Agence Akwa Finexs _DEMO',         '11111111-1111-4111-8111-111111111102', 'Akwa',       'Boulevard de la Liberte _DEMO',    4.0486,  9.6968, ARRAY['BUS','MOTO']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d53', '22222222-2222-4222-8222-222222222203', 'Gare Bessengue Rail _DEMO',        '11111111-1111-4111-8111-111111111102', 'Bessengue',  'Place de la Gare Bessengue _DEMO', 4.0575,  9.7062, ARRAY['TRAIN','BUS']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d54', '22222222-2222-4222-8222-222222222201', 'Agence Djeleng Bafoussam _DEMO',   '11111111-1111-4111-8111-111111111103', 'Djeleng',    'Avenue de l''Ouest _DEMO',         5.4750, 10.4201, ARRAY['BUS','TAXI']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d55', '22222222-2222-4222-8222-222222222202', 'Agence Commercial Bamenda _DEMO',  '11111111-1111-4111-8111-111111111104', 'Commercial', 'Commercial Avenue _DEMO',          5.9597, 10.1459, ARRAY['BUS']::VARCHAR(10)[], true),
    ('b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d56', '22222222-2222-4222-8222-222222222201', 'Agence Plateau Garoua _DEMO',      '11111111-1111-4111-8111-111111111105', 'Plateau',    'Quartier Plateau _DEMO',           9.3052, 13.3941, ARRAY['BUS','AVION']::VARCHAR(10)[], true)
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

-- 5. Departs programmes (24) - inclut d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31 et un depart avec places_dispo = 1
INSERT INTO depart_programme (id, agence_id, trajet_id, type_service, date_depart, heure_depart, capacite_totale, places_dispo, statut) VALUES
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a', 'BUS',   '2026-12-10', '07:30:00', 70, 20, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d32', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a', 'BUS',   '2026-12-10', '09:00:00', 50,  1, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d33', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1c', 'BUS',   '2026-12-10', '11:00:00', 50, 32, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d34', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b20', 'BUS',   '2026-12-10', '18:30:00', 60, 45, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d35', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b', 'BUS',   '2026-12-10', '06:30:00', 70, 18, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d36', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1e', 'BUS',   '2026-12-10', '10:00:00', 50, 24, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d37', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d53', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b', 'TRAIN', '2026-12-10', '08:00:00', 120, 80, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d38', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d54', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1d', 'BUS',   '2026-12-10', '07:00:00', 55, 29, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d39', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d54', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1f', 'TAXI',  '2026-12-10', '13:00:00', 12,  6, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3a', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d56', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b21', 'AVION', '2026-12-10', '15:00:00', 80, 40, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3b', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a', 'BUS',   '2026-12-11', '07:30:00', 70, 50, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3c', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a', 'TAXI',  '2026-12-11', '09:30:00', 15,  9, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3d', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b', 'BUS',   '2026-12-11', '08:00:00', 70, 42, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3e', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1e', 'MOTO',  '2026-12-11', '12:00:00', 10,  7, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3f', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d53', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b', 'TRAIN', '2026-12-11', '14:00:00', 120, 95, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d40', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d55', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1f', 'BUS',   '2026-12-11', '06:45:00', 50, 31, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d41', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a', 'BUS',   '2026-12-12', '07:30:00', 70, 65, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d42', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b', 'BUS',   '2026-12-12', '08:30:00', 70, 60, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d43', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d54', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1d', 'BUS',   '2026-12-12', '10:30:00', 55, 44, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d44', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d56', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b21', 'BUS',   '2026-12-12', '19:00:00', 60, 52, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d45', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1c', 'BUS',   '2026-12-13', '07:00:00', 50, 48, 'OPEN'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d46', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a', 'BUS',   '2026-12-13', '16:00:00', 50,  0, 'FULL'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d47', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a', 'BUS',   '2026-11-01', '06:00:00', 50, 12, 'DEPARTED'),
    ('d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d48', 'b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d52', '9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1b', 'BUS',   '2026-12-13', '20:00:00', 50, 50, 'CANCELLED')
ON CONFLICT (id) DO NOTHING;

-- 6. Tarifs (16 tarifs >= 12) - inclut 7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a70 et un depart a 4 tarifs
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
    ('7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7f', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d41', 'VIP',       8000)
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

-- 8. Reservations d'exemple (5) + Billets (5)
INSERT INTO reservation (id, reference, user_id, depart_id, tarif_id, prix_xaf, date_depart_fige, statut, payment_state, request_id) VALUES
    ('44444444-4444-4444-8444-444444444401', 'ALLGO-DEMO01', '33333333-3333-4333-8333-333333333306', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31', '7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a70', 5000,  '2026-12-10 06:30:00+00', 'CONFIRMED', 'UNPAID', '55555555-5555-4555-8555-555555555501'),
    ('44444444-4444-4444-8444-444444444402', 'ALLGO-DEMO02', '33333333-3333-4333-8333-333333333307', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31', '7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a71', 8000,  '2026-12-10 06:30:00+00', 'CONFIRMED', 'UNPAID', '55555555-5555-4555-8555-555555555502'),
    ('44444444-4444-4444-8444-444444444403', 'ALLGO-DEMO03', '33333333-3333-4333-8333-333333333308', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d35', '7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a77', 5000,  '2026-12-10 05:30:00+00', 'CONFIRMED', 'UNPAID', '55555555-5555-4555-8555-555555555503'),
    ('44444444-4444-4444-8444-444444444404', 'ALLGO-DEMO04', '33333333-3333-4333-8333-333333333309', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d37', '7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7a', 6000,  '2026-12-10 07:00:00+00', 'CANCELLED', 'UNPAID', '55555555-5555-4555-8555-555555555504'),
    ('44444444-4444-4444-8444-444444444405', 'ALLGO-DEMO05', '33333333-3333-4333-8333-333333333310', 'd3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3a', '7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7d', 65000, '2026-12-10 14:00:00+00', 'CONFIRMED', 'UNPAID', '55555555-5555-4555-8555-555555555505')
ON CONFLICT (id) DO NOTHING;

INSERT INTO billet (id, reservation_id, data_structured) VALUES
    ('66666666-6666-4666-8666-666666666601', '44444444-4444-4444-8444-444444444401', '{"reference":"ALLGO-DEMO01","agencyName":"Agence Mvan Touristique _DEMO","operator":"Touristique Express _DEMO","origin":"Yaoundé","destination":"Douala","departureAt":"2026-12-10T06:30:00Z","priceXaf":5000,"category":"STANDARD","passengerName":"Alice Nguegni _DEMO","status":"CONFIRMED","paymentState":"UNPAID"}'::jsonb),
    ('66666666-6666-4666-8666-666666666602', '44444444-4444-4444-8444-444444444402', '{"reference":"ALLGO-DEMO02","agencyName":"Agence Mvan Touristique _DEMO","operator":"Touristique Express _DEMO","origin":"Yaoundé","destination":"Douala","departureAt":"2026-12-10T06:30:00Z","priceXaf":8000,"category":"VIP","passengerName":"Bruno Fotso _DEMO","status":"CONFIRMED","paymentState":"UNPAID"}'::jsonb),
    ('66666666-6666-4666-8666-666666666603', '44444444-4444-4444-8444-444444444403', '{"reference":"ALLGO-DEMO03","agencyName":"Agence Akwa Finexs _DEMO","operator":"Finexs Voyages _DEMO","origin":"Douala","destination":"Yaoundé","departureAt":"2026-12-10T05:30:00Z","priceXaf":5000,"category":"STANDARD","passengerName":"Clarisse Mbarga _DEMO","status":"CONFIRMED","paymentState":"UNPAID"}'::jsonb),
    ('66666666-6666-4666-8666-666666666604', '44444444-4444-4444-8444-444444444404', '{"reference":"ALLGO-DEMO04","agencyName":"Gare Bessengue Rail _DEMO","operator":"Camrail Interurbain _DEMO","origin":"Douala","destination":"Yaoundé","departureAt":"2026-12-10T07:00:00Z","priceXaf":6000,"category":"STANDARD","passengerName":"David Tchinda _DEMO","status":"CANCELLED","paymentState":"UNPAID"}'::jsonb),
    ('66666666-6666-4666-8666-666666666605', '44444444-4444-4444-8444-444444444405', '{"reference":"ALLGO-DEMO05","agencyName":"Agence Plateau Garoua _DEMO","operator":"Touristique Express _DEMO","origin":"Garoua","destination":"Yaoundé","departureAt":"2026-12-10T14:00:00Z","priceXaf":65000,"category":"AFFAIRE","passengerName":"Esther Ngo _DEMO","status":"CONFIRMED","paymentState":"UNPAID"}'::jsonb)
ON CONFLICT (id) DO NOTHING;
