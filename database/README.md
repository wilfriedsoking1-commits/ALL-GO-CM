# Base de données — ALL GO CM (M2 : A01, A03)

Schéma PostgreSQL relationnel (chaîne `ville → entreprise_transport → agence → trajet → depart_programme → tarif → reservation → billet`, plus `users`, `request_results` et `registration_requests`).

## Fichiers
- `migrations/001_schema_villes.sql` : table `ville` + index.
- `migrations/002_schema_entreprises.sql` : `entreprise_transport` et `agence`.
- `migrations/003_schema_trajets.sql` : `trajet`, `depart_programme` et `tarif`.
- `migrations/004_schema_users.sql` : `users`, contrainte `agence.manager_user_id`, `request_results` et `registration_requests`.
- `migrations/005_schema_reservations.sql` : `reservation` et `billet`.
- `seed/seed_demo.sql` : jeu de démonstration fictif (`_DEMO`), idempotent.
- `verify.ps1` / `verify.sh` : exécute les 5 migrations + le seed deux fois et valide les compteurs et invariants (`places_dispo >= 0`, au moins 1 départ à `places_dispo = 1`).

## Données de démonstration
Toutes les données sont strictement fictives (`_DEMO`).
Comptes seedés (mot de passe local de démonstration `AllGoDemo#2026`, haché en PBKDF2-SHA256 600 000 itérations) :
- Admins plateforme : `admin1@allgo-demo.cm`, `admin2@allgo-demo.cm`
- Managers d'agence : `manager.mvan@allgo-demo.cm`, `manager.akwa@allgo-demo.cm`, `manager.rail@allgo-demo.cm`
- Voyageurs : `voyageur1@allgo-demo.cm` .. `voyageur5@allgo-demo.cm`
