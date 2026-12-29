# Modèle de données — ALL GO CM MVP
Version 2.0 — 18 novembre 2026. Modèle relationnel pour PostgreSQL à implémenter
par M2 dans database/. Le modèle remplace la table `offers` isolée du cahier v1
par une chaîne : entreprise → agence → trajet → départ → tarif.

## 1. Entités et relations

```text
ville (1) ─────────────────────────────────────────────────────────────────────
  ├── trajet ─────────────── origine: ville (1,N)
  ├── trajet ─────────────── destination: ville (1,N)
  │
entreprise_transport (1) ─── agence (N)
                         │
                         ├── agence (0,N) opère un trajet
                         │
trajet (1) ─────────────── depart_programme (N)
                            ├── tarif (1,N)        -- par catégorie
                            │
depart_programme (1) ────── reservation (N)
                            ├── passager (1)
                            └── billet (1)
```

## 2. Tables et contraintes

### 2.1 `ville`
| Colonne | Type | Contrainte |
|---|---|---|
| id | UUID | PK |
| nom | VARCHAR(80) | NOT NULL, UNIQUE (index trigramme pour recherche) |
| region | VARCHAR(80) | NOT NULL |
| latitude | DOUBLE PRECISION | NOT NULL, CHECK(-90..90) |
| longitude | DOUBLE PRECISION | NOT NULL, CHECK(-180..180) |

Index : `idx_ville_nom` (btree), `idx_ville_coords` (lat/lon GIST si extension earthdistance activée).

### 2.2 `entreprise_transport`
| Colonne | Type | Contrainte |
|---|---|---|
| id | UUID | PK |
| nom | VARCHAR(100) | NOT NULL |
| siren | VARCHAR(20) | UNIQUE NULLABLE (identifiant fictif au MVP) |
| description | VARCHAR(200) | NULLABLE |
| created_at | TIMESTAMP | NOT NULL DEFAULT now() |

### 2.3 `agence`
| Colonne | Type | Contrainte |
|---|---|---|
| id | UUID | PK |
| entreprise_id | UUID | NOT NULL FK → entreprise_transport.id |
| nom | VARCHAR(100) | NOT NULL |
| ville_id | UUID | NOT NULL FK → ville.id |
| district | VARCHAR(80) | NULLABLE |
| adresse | VARCHAR(160) | NULLABLE |
| latitude | DOUBLE PRECISION | NOT NULL, CHECK(-90..90) |
| longitude | DOUBLE PRECISION | NOT NULL, CHECK(-180..180) |
| services | VARCHAR[5] | NOT NULL DEFAULT '{}', valeurs {TAXI,MOTO,BUS,TRAIN,AVION} |
| active | BOOLEAN | NOT NULL DEFAULT true |
| manager_user_id | UUID | NULLABLE FK → users.id (un seul manager par agence) |

Contraintes : `CHECK (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180)`.
Index : `idx_agence_ville` (ville_id), `idx_agence_active_services` (partial, services[1]).

### 2.4 `trajet`
| Colonne | Type | Contrainte |
|---|---|---|
| id | UUID | PK |
| origine_ville_id | UUID | NOT NULL FK → ville.id |
| destination_ville_id | UUID | NOT NULL FK → ville.id |
| nom_affiche | VARCHAR(80) | NOT NULL, ex. "Yaoundé → Douala" |

Contrainte : `CHECK (origine_ville_id <> destination_ville_id)`.
Index : `idx_trajet_origine` (origine_ville_id), `idx_trajet_destination` (destination_ville_id).

### 2.5 `depart_programme`
| Colonne | Type | Contrainte |
|---|---|---|
| id | UUID | PK |
| agence_id | UUID | NOT NULL FK → agence.id |
| trajet_id | UUID | NOT NULL FK → trajet.id |
| type_service | VARCHAR(10) | NOT NULL CHECK IN {TAXI,MOTO,BUS,TRAIN,AVION} |
| date_depart | DATE | NOT NULL |
| heure_depart | TIME | NOT NULL |
| capacite_totale | INTEGER | NOT NULL CHECK(>0) |
| places_dispo | INTEGER | NOT NULL DEFAULT 0, CHECK(>=0 AND <=capacite_totale) |
| statut | VARCHAR(10) | NOT NULL DEFAULT 'OPEN' CHECK IN {OPEN, DEPARTED, CANCELLED, FULL} |
| created_at | TIMESTAMP | NOT NULL DEFAULT now() |

Contrainte : `UNIQUE (agence_id, date_depart, heure_depart, type_service)` —
empêche deux départs identiques chez la même agence au même instant.
Index : `idx_depart_trajet_date` (trajet_id, date_depart) pour la recherche.

### 2.6 `tarif`
| Colonne | Type | Contrainte |
|---|---|---|
| id | UUID | PK |
| depart_id | UUID | NOT NULL FK → depart_programme.id |
| categorie | VARCHAR(20) | NOT NULL CHECK IN {STANDARD, VIP, AFFAIRE, TOURISTE} |
| prix_xaf | INTEGER | NOT NULL CHECK(>=0) |

Contrainte : `UNIQUE (depart_id, categorie)` — un seul tarif par catégorie et départ.
Index : `idx_tarif_depart` (depart_id).

### 2.7 `reservation`
| Colonne | Type | Contrainte |
|---|---|---|
| id | UUID | PK |
| reference | VARCHAR(16) | NOT NULL UNIQUE (ex. "ALLGO-" + 6 chars alphanum) |
| user_id | UUID | NOT NULL FK → users.id |
| depart_id | UUID | NOT NULL FK → depart_programme.id |
| tarif_id | UUID | NOT NULL FK → tarif.id |
| prix_xaf | INTEGER | NOT NULL CHECK(>=0) — figé à la création |
| date_depart_fige | TIMESTAMP | NOT NULL — figé à la création |
| statut | VARCHAR(12) | NOT NULL DEFAULT 'CONFIRMED' CHECK IN {CONFIRMED, CANCELLED, DEPARTED} |
| payment_state | VARCHAR(12) | NOT NULL DEFAULT 'UNPAID' CHECK IN {UNPAID, PAID, REFUNDED} |
| created_at | TIMESTAMP | NOT NULL DEFAULT now() |
| cancelled_at | TIMESTAMP | NULLABLE |
| request_id | UUID | NULLABLE (lien idempotence, voir 4.1) |

Contraintes :
- `CHECK (prix_xaf >= 0)`
- `CHECK (statut IN {CONFIRMED, CANCELLED, DEPARTED})`
- Index : `idx_reservation_user` (user_id, created_at DESC), `idx_reservation_depart` (depart_id),
  `idx_reservation_ref` (reference).
- Index partiel : `idx_reservation_pending` (request_id WHERE request_id IS NOT NULL AND created_at > now() - interval '7 days').

### 2.8 `billet`
| Colonne | Type | Contrainte |
|---|---|---|
| id | UUID | PK |
| reservation_id | UUID | NOT NULL UNIQUE FK → reservation.id |
| data_structured | JSONB | NOT NULL (contenu du reçu, ≤ 1000 octets) |
| qr_code_bytes | BYTEA | NULLABLE (facultatif MVP) |
| generated_at | TIMESTAMP | NOT NULL DEFAULT now() |

Le contenu structuré contient : reference, trajet, agence, passager (nom), prix XAF,
heure, état, date d'émission. Pas de jeton, mot de passe ni coordonnées GPS.

### 2.9 `users` (existant, à étendre)
| Colonne | Type | Contrainte |
|---|---|---|
| id | UUID | PK |
| email | VARCHAR(254) | NOT NULL UNIQUE (normalisé minuscules) |
| password_hash | VARCHAR(90) | NOT NULL |
| display_name | VARCHAR(100) | NOT NULL |
| role | VARCHAR(16) | NOT NULL DEFAULT 'TRAVELER' CHECK IN {TRAVELER, AGENCY_MANAGER, PLATFORM_ADMIN} |
| agency_id | UUID | NULLABLE FK → agence.id (obligatoire si role = AGENCY_MANAGER) |
| enabled | BOOLEAN | NOT NULL DEFAULT true |
| created_at | TIMESTAMP | NOT NULL DEFAULT now() |

### 2.10 `request_results` (table d'idempotence)
| Colonne | Type | Contrainte |
|---|---|---|
| user_id | UUID | NOT NULL FK → users.id |
| request_id | UUID | NOT NULL |
| request_hash | CHAR(64) | NOT NULL (SHA-256 de action + payload canonique) |
| result_json | JSONB | NOT NULL (réponse complète, à renvoyer tel quel) |
| created_at | TIMESTAMP | NOT NULL DEFAULT now() |

Contrainte : `UNIQUE (user_id, request_id)` — empêche deux réservations pour un même UUID.
Index : `idx_reqres_user_reqid` (user_id, request_id).
Rétention : au minimum 7 jours (durée du projet) ; purge programmée à 30 jours.

## 3. États de réservation et transitions

```text
           CANCELLED
   CONFIRMED ─────────────► (places_dispo += 1, par transaction exclusive)
       │
       ▼
   DEPARTED (automatique : date_depart < now() ou manuellement par admin)
```

Règles :
- Une réservation CANCELLED ne peut pas être reconfirmée.
- L'annulation restitue **exactement une place** ; l'opération est idempotente :
  une seconde annulation renvoie le même état sans modifier `places_dispo`.
- Les réservations CANCELLED et DEPARTED sont conservées en base (pas de suppression).

## 4. Mécanismes transactionnels

### 4.1 Création d'une réservation (transaction atomique)

```sql
-- À exécuter dans une seule transaction PostgreSQL
BEGIN;

-- 1. Vérifier le départ et sa capacité
SELECT places_dispo, statut FROM depart_programme
WHERE id = :depart_id FOR UPDATE;
-- Si places_dispo = 0 ou statut <> 'OPEN' → NO_CAPACITY ou ALREADY_DEPARTED

-- 2. Vérifier l'idempotence (reprise après perte de réponse)
SELECT result_json FROM request_results
WHERE user_id = :user_id AND request_id = :request_id;
-- Si trouvé → retourner le résultat stocké, COMMIT, DONE

-- 3. Décrémenter atomiquement (si places_dispo > 0)
UPDATE depart_programme
SET places_dispo = places_dispo - 1
WHERE id = :depart_id AND places_dispo > 0;
-- Si 0 lignes modifiées → NO_CAPACITY (le départ a été épuisé entre le SELECT et l'UPDATE)

-- 4. Insérer la réservation avec le prix figé
INSERT INTO reservation (id, reference, user_id, depart_id, tarif_id,
                         prix_xaf, date_depart_fige, statut, request_id)
VALUES (:new_id, :ref, :user_id, :depart_id, :tarif_id,
        :prix_xaf, :date_depart, 'CONFIRMED', :request_id);

-- 5. Stocker le résultat pour l'idempotence future
INSERT INTO request_results (user_id, request_id, request_hash, result_json)
VALUES (:user_id, :request_id, :hash, :result_json);

COMMIT;
```

**Cas de concurrence dernière place** : deux transactions arrivent simultanément sur
le même départ avec `places_dispo = 1`. La première acquiert le verrou `FOR UPDATE`,
décrémente et committe. La seconde attend le verrou, puis son `UPDATE` ne modifie
plus de ligne (places_dispo = 0) → `NO_CAPACITY`. Le stock ne devient jamais négatif.

### 4.2 Annulation d'une réservation (transaction atomique)

```sql
BEGIN;
UPDATE reservation
SET statut = 'CANCELLED', cancelled_at = now()
WHERE id = :reservation_id AND user_id = :user_id AND statut = 'CONFIRMED';
-- Si 0 ligne : déjà CANCELLED (idempotent, OK) ou non propriétaire (FORBIDDEN)

UPDATE depart_programme
SET places_dispo = places_dispo + 1
WHERE id = :depart_id AND (SELECT cancelled_count FROM ...) = 1
  -- ou plus simplement : n'incrémenter que si la transition vient d'avoir lieu
COMMIT;
```

Le verrou `FOR UPDATE` sur la ligne de réservation empêche deux annulations
concurrentes de restituer deux places.

### 4.3 Reprise après redémarrage du serveur

La table `request_results` est en PostgreSQL (pas en mémoire). Après redémarrage
du serveur, une retransmission du client avec le même `requestId` retrouve le résultat
stocké et n'effectue aucune mutation. Le contenu du résultat inclut le statut de la
réservation, pas l'effet d'une nouvelle création.

## 5. Données de démonstration (seed)

Le jeu de démonstration couvre les villes du Cameroun mentionnées dans le cahier :
Yaoundé, Douala, Bafoussam, Bamenda, Garoua. Toutes les entreprises, horaires,
prix et disponibilités sont **fictifs et explicitement étiquetés comme tels** dans
le nom de chaque enregistrement (suffixe `_DEMO` ou `is_fictif = true`).

Minimum de seed :
- 5 villes, 3 entreprises, 6 agences, 8 trajets, 24 départs (4 jours × 6 départs/jour),
  12 tarifs (2 catégories), 10 utilisateurs (2 admin, 3 managers, 5 voyageurs),
  5 réservations d'exemple.

Le seed est reproductible : `database/seed/seed_demo.sql` avec des UUID fixes ou générés
aléatoirement mais documentés.

## 6. Migrations (numérotation)

| Fichier | Contenu |
|---|---|
| `001_schema_villes.sql` | Table ville |
| `002_schema_entreprises.sql` | Tables entreprise_transport, agence |
| `003_schema_trajets.sql` | Tables trajet, depart_programme, tarif |
| `004_schema_users.sql` | Table users, sessions (in-memory côté serveur), request_results |
| `005_schema_reservations.sql` | Tables reservation, billet |
| `006_seed_demo.sql` | Données fictives |

Chaque migration est numérotée, idempotente (`IF NOT EXISTS`) et exécutée dans l'ordre.
