# ALL GO CM

Application mobile Android de recherche et réservation de transport interurbain au Cameroun.
Projet académique réalisé à trois : mobile Android Java/XML, serveur Java et PostgreSQL,
communication mobile–serveur en UDP (DTLS prévu pour les échanges authentifiés).

**État au 2 janvier 2027 — base d'intégration `feature/integration-mvp` (`dcec58f`).**
Le serveur métier PostgreSQL, le socle UDP/JSON/DTLS et le mobile réel (connexion,
inscription, réservation, annulation, historique local, administration partielle) existent
dans la même branche. M1-S1 (jeton chiffré), M1-S2 (plus d'IP par défaut), M1-S3
(agences lues depuis le serveur via `SEARCH_AGENCIES`/`GET_AGENCY`), M1-S4 (détail
agence, départs et tarifs via `GET_AGENCY`/`SEARCH_DEPARTS`/`GET_DEPART`, comparatif
agence/heure/catégorie/prix XAF/places), M2-B01 (`REGISTER` : empreinte d'idempotence
avec le hash du mot de passe), M2-B02 (`updateDepart` refuse la modification d'un départ
déjà réservé), M2-B03 (annulation refusée après l'heure du départ), M2-B04 (exclusion
des départs passés de la recherche à l'heure réelle), M2-B05 (révocation de l'ancien
manager dans une même transaction et révocation des sessions actives), M2-B06
(`ADMIN_UPDATE_AGENCY` réservé à `PLATFORM_ADMIN`), M2-B07 (seed dynamique avec 4
agences `_DEMO` à Yaoundé, départs `J+1` à `J+7`) et M2-B08 (migration 007 : unicité
du manager par agence et d'agence par manager) sont fusionnés.
Reste : historique et reçu serveur (M1-S5/M1-S6), administration v2 (M1-S7), client
DTLS Android (M3-DTLS/M1-S8), APK final (M1-S9), et la documentation finale
serveur/base (M2-B09). Aucun client DTLS Android n'existe.
Ces écarts sont suivis par les tâches M1-S5 à M1-S9 et M2-B09 de la feuille de route
du 29 décembre 2026.

## Équipe et périmètre

| Membre | Périmètre | Branche de travail |
|---|---|---|
| M1 (Julie Ngobogo) | `mobile/**` — Android Java/XML, écrans, géolocalisation, reçu PDF | `feature/android-mvp-v2` |
| M2 (Nguegni) | `server/**`, `database/**` — serveur Java, PostgreSQL, migrations, seed | `feature/backend-agencies`, `feature/database-booking` |
| M3 (Wilfried Soking) | `common/**`, `protocol/**`, `dtls/**`, `scripts/**`, `.github/**`, contrat JSON, intégration | `feature/integration-mvp` (seul à fusionner) |

Toute PR cible `feature/integration-mvp` et une seule tâche. Seul M3 fusionne. Voir
[`docs/planning/rythme-equipe.md`](docs/planning/rythme-equipe.md), la feuille de route
[`docs/livrables/Feuille-de-route-equipe-ALL-GO-CM-2026-12-29.pdf`](docs/livrables/Feuille-de-route-equipe-ALL-GO-CM-2026-12-29.pdf)
et le cahier des charges v3 [`docs/01-cahier-des-charges.md`](docs/01-cahier-des-charges.md).

## Architecture

```text
mobile/     Application Android Java/XML (M1) — UDP JSON, minSdk 24
server/     Serveur métier Java 17 (M2) — UDP/DTLS multi-pair, handlers, dépôts PostgreSQL
database/   Migrations SQL 001→007 et seed `_DEMO` (M2)
common/     Transport UDP, sessions, politiques d'accès et de localisation (M3)
protocol/   Codec JSON strict (Jackson 2.23.0 verrouillé) et tests du contrat (M3)
dtls/       DTLS 1.2 Bouncy Castle : preuve mono-client, `DtlsMultiServer` (M3)
scripts/    verify_all.py, security_guard.py, proxy de fautes, flux UDP réels
docs/       Cahier des charges, produit, planning, intégration, audits
network-demo/ Démo PING UDP brute, isolée du protocole métier
```

Le téléphone ne parle jamais à PostgreSQL. Le serveur ouvre les canaux UDP/DTLS ; les
données métier passent par le contrat JSON de
[`docs/integration/contrat-mobile-backend.md`](docs/integration/contrat-mobile-backend.md).
Un seul protocole métier : `trajet → depart_programme → tarif`, `reservation`, `billet`.
Aucun paiement en ligne ; l'état de paiement reste `UNPAID` et le PDF est un reçu de
réservation, jamais un billet payé.

## Prérequis

- JDK 17 pour `common/`, `protocol/`, `dtls/`, `server/` (le build Android utilise le
  toolchain Gradle 25 déclaré dans `mobile/gradle/gradle-daemon-jvm.properties`).
- Python 3.12.
- PostgreSQL 16 (ou client `psql` + une base `allgocm`), variables `DB_HOST`, `DB_PORT`,
  `DB_NAME`, `DB_USER`, `DB_PASSWORD` (ou fichier `.env` local non versionné).
- Android Studio / SDK Android pour `mobile/` (compileSdk 37).
- Les dépendances Java sont verrouillées par SHA-256 et téléchargées par les scripts
  d'essai (`server/.deps/`, `protocol/.deps/`, `dtls/.deps/`, ignorés par Git).

## Commandes de test

```bash
# Socle réseau/sécurité/protocole/DTLS : 108 scénarios Java + 6 tests garde-fou + 6 scénarios proxy
python3 scripts/verify_all.py

# Base : migrations 001→007 + seed deux fois, compteurs et invariants
bash database/verify.sh

# Serveur métier contre PostgreSQL : 12 scénarios UDP/DTLS (dont concurrence et redémarrage)
python3 server/scripts/test.py

# Flux réels à travers le proxy de fautes (perte, doublon, annulation, dernière place)
python3 scripts/test_mvp_flows.py

# Garde-fou secrets / fichiers sensibles
python3 scripts/security_guard.py

# Mobile : APK debug + tests unitaires
(cd mobile && ./gradlew assembleDebug testDebugUnitTest --no-daemon)
```

`server/scripts/test.py` et `scripts/test_mvp_flows.py` exigent une base chargée
(`database/verify.sh`) et `psql` dans le PATH pour le second.

## Intégration continue

| Workflow | Rôle |
|---|---|
| `.github/workflows/mvp-ci.yml` | CI MVP : `security_guard`, `verify_all.py`, PostgreSQL + migrations/seed, `server/scripts/test.py`, `test_mvp_flows.py`, build Android |
| `.github/workflows/mobile-ci.yml` | Build Android `assembleDebug` + tests unitaires |
| `.github/workflows/backend-ci.yml` | Migrations/seed + tests serveur PostgreSQL |
| `.github/workflows/security-preflight.yml` | `verify_all.py` sur Ubuntu et Windows |
| `.github/workflows/dtls.yml`, `network-security.yml`, `ci.yml` | Suites DTLS, politiques réseaux, démo UDP |

`security_guard.py` est un garde-fou élémentaire, pas un scan de secrets complet.

## État détaillé et limites

- Audit du 29/12 : [`docs/audits/audit-etat-projet-2026-12-29.md`](docs/audits/audit-etat-projet-2026-12-29.md)
- Limites réelles et évolutions : [`docs/integration/limites-et-evolutions.md`](docs/integration/limites-et-evolutions.md)
- Journal d'intégration horodaté : [`docs/planning/journal-integration.md`](docs/planning/journal-integration.md)
- Cadrage MVP agences et décisions C1–C10 / E1–E6 :
  [`docs/product/cadrage-mvp-agences-2026-12-29.md`](docs/product/cadrage-mvp-agences-2026-12-29.md)
- Étude « paiement / places » : [`docs/product/etude-probleme-paiement-places-2026-12-29.md`](docs/product/etude-probleme-paiement-places-2026-12-29.md)

## Sécurité — à ne pas surinterpréter

- Les échanges **authentifiés** ne sont pas encore chiffrés dans l'application Android :
  le client DTLS Android n'est pas livré (tâche M3-DTLS). Le socle DTLS Java est testé
  séparément (12 scénarios + 5 scénarios multi-pair).
- Le jeton de session mobile est chiffré (AES-256-GCM, clé AndroidKeyStore) depuis
  M1-S1 (PR #44, `83b28af`), avec `allowBackup="false"` et exclusion de `allgo_session`
  des sauvegardes. Une installation déjà connectée avant la mise à jour garde l'ancienne
  clé `token` en clair jusqu'à la prochaine connexion ou déconnexion.
- Ne jamais écrire « l'application est sécurisée » sans la preuve DTLS sur le téléphone.
- Jamais de vrai mot de passe, jeton, clé ou `.env` dans Git.
