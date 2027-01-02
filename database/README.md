# Base de données — ALL GO CM (M2 : A01, A03, B07, B08)

Schéma PostgreSQL relationnel (`ville → entreprise_transport → agence → trajet → depart_programme → tarif → reservation → billet`, plus `users`, `request_results` et `registration_requests`).

## 1. Installation PostgreSQL et création de la base locale
Prérequis : PostgreSQL 16 ou 18 (`psql` accessible dans le `PATH`).

```sql
-- À exécuter en tant que superutilisateur (ex. psql -U postgres)
CREATE ROLE allgocm_app WITH LOGIN PASSWORD '<MOT_DE_PASSE_LOCAL>';
CREATE DATABASE allgocm OWNER allgocm_app;
```

Configurer ensuite `.env` à la racine du dépôt (copier `.env.example`, **ne jamais commiter `.env`**) :
```env
DB_HOST=localhost
DB_PORT=5432
DB_NAME=allgocm
DB_USER=allgocm_app
DB_PASSWORD=<MOT_DE_PASSE_LOCAL>
```

## 2. Migrations dans l'ordre et seed de démonstration
Ordre obligatoire des fichiers SQL :
1. `migrations/001_schema_villes.sql` : table `ville` + index.
2. `migrations/002_schema_entreprises.sql` : `entreprise_transport` et `agence`.
3. `migrations/003_schema_trajets.sql` : `trajet`, `depart_programme` et `tarif`.
4. `migrations/004_schema_users.sql` : `users`, contrainte `agence.manager_user_id`, `request_results` et `registration_requests`.
5. `migrations/005_schema_reservations.sql` : `reservation` et `billet`.
6. `migrations/006_reservation_pending.sql` : index `idx_reservation_pending` sur `reservation(request_id, created_at DESC)`.
7. `migrations/007_unique_agency_manager.sql` : index uniques partiels `uq_users_one_manager_per_agency` et `uq_agence_unique_manager_user`.
8. `seed/seed_demo.sql` : jeu de démonstration fictif (`_DEMO`), idempotent et relatif à la date du jour (`J+1` à `J+7` dans le fuseau `Africa/Douala` ; 9 agences dont 4 à Yaoundé — `Mvan`, `Nsam`, `Ndokoti`, `Bonamoussadi` — 2 à Douala, 1 à Bafoussam, 1 à Bamenda, 1 à Garoua ; zéro départ `OPEN` passé ; au moins un départ à `places_dispo = 1`).

Exécution manuelle pas à pas (Linux/macOS ou Windows) :
```bash
psql -h localhost -p 5432 -U allgocm_app -d allgocm -v ON_ERROR_STOP=1 -f database/migrations/001_schema_villes.sql
psql -h localhost -p 5432 -U allgocm_app -d allgocm -v ON_ERROR_STOP=1 -f database/migrations/002_schema_entreprises.sql
psql -h localhost -p 5432 -U allgocm_app -d allgocm -v ON_ERROR_STOP=1 -f database/migrations/003_schema_trajets.sql
psql -h localhost -p 5432 -U allgocm_app -d allgocm -v ON_ERROR_STOP=1 -f database/migrations/004_schema_users.sql
psql -h localhost -p 5432 -U allgocm_app -d allgocm -v ON_ERROR_STOP=1 -f database/migrations/005_schema_reservations.sql
psql -h localhost -p 5432 -U allgocm_app -d allgocm -v ON_ERROR_STOP=1 -f database/migrations/006_reservation_pending.sql
psql -h localhost -p 5432 -U allgocm_app -d allgocm -v ON_ERROR_STOP=1 -f database/migrations/007_unique_agency_manager.sql
psql -h localhost -p 5432 -U allgocm_app -d allgocm -v ON_ERROR_STOP=1 -f database/seed/seed_demo.sql
```

## 3. Vérification automatisée en 2 passes (idempotence)
Les scripts `verify.ps1` (Windows) et `verify.sh` (Linux/CI) rejouent toutes les migrations (`001` à `007`) puis `seed_demo.sql` deux fois et valident les compteurs, la fenêtre `J+1..J+7`, les 4 quartiers de Yaoundé, la comparabilité `Yaoundé → Douala` à `J+1` (`≥ 3` agences) et les invariants (`places_dispo >= 0`, `places_dispo = 1`, `0` départ `OPEN` passé) :

```powershell
# Windows (PowerShell)
powershell -ExecutionPolicy Bypass -File .\database\verify.ps1
```
```bash
# Linux / macOS
bash database/verify.sh
```

## 4. Comptes de démonstration (`_DEMO`)
Toutes les données sont strictement fictives (`_DEMO`).  
Mot de passe local des comptes seedés : `AllGoDemo#2026` (haché PBKDF2-SHA256 600 000 itérations) :
- Admins plateforme : `admin1@allgo-demo.cm`, `admin2@allgo-demo.cm`
- Managers d'agence : `manager.mvan@allgo-demo.cm`, `manager.akwa@allgo-demo.cm`, `manager.rail@allgo-demo.cm`
- Voyageurs : `voyageur1@allgo-demo.cm` .. `voyageur5@allgo-demo.cm`
