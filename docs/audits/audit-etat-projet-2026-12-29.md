# Audit de l’état du projet ALL GO CM

**Date :** 29 décembre 2026  
**Dépôt :** `wilfriedsoking1-commits/ALL-GO-CM`  
**Référence auditée :** `origin/main` au commit `3671919` (branche locale `freebuff/c57fa0023f1df8594b9c4760`)  
**Branches examinées :** `main`, `dev`, `feature/android-mvp`, `backend+database`, `codex/pretest-readiness-20261212`  
**Périmètre :** code, base de données, documentation, historique Git, PR, issues et CI GitHub.

> **Verdict général : le projet n’est pas livrable en l’état.**  
> Le serveur et la base sont réels et testés. Le parcours mobile complet ne l’est pas. Aucune branche ne réunit durablement le backend testé, le mobile réel, la sécurité attendue et la documentation à jour. Les règles d’équipe écrites n’ont pas été appliquées.

---

## 1. Résumé exécutif

### 1.1 Ce qui fonctionne réellement

- Le backend PostgreSQL/UDP/DTLS existe et passe ses tests d’intégration.
- Les migrations et le seed sont idempotents sur deux exécutions.
- Les tests indépendants de sécurité passent sur `main` et sur la branche `codex`.
- La base respecte les volumes et invariants attendus : 5 villes, 3 entreprises, 6 agences, 8 trajets, 24 départs, 16 tarifs, 10 utilisateurs, 5 réservations, aucune place négative.
- Le codec JSON est strict et testé : 45 scénarios.
- Les droits serveur de base sont testés : un voyageur est refusé sur les routes d’administration, un manager est limité à son agence, un reçu étranger est refusé.
- L’anti-survente sur la dernière place est prouvée en concurrence : 8 threads, 1 succès, 7 `NO_CAPACITY`.
- L’idempotence serveur de `CREATE_BOOKING` survit à un redémarrage simulé.

### 1.2 Ce qui bloque la livraison

1. **Aucune branche n’est complète.**
   - `main` contient le backend, mais le mobile y reste en grande partie démonstratif ou en contrat v1.
   - `dev` contient le mobile réel, mais a supprimé tout le backend, le socle commun, le protocole, DTLS et presque toute la documentation.
   - `feature/android-mvp` ne contient pas le backend.
   - `codex/pretest-readiness-20261212` réunit backend et mobile réel, mais ce n’est pas la branche de livraison, elle n’a pas la migration `006`, et son job GitHub `security-preflight (ubuntu-latest)` est rouge.

2. **Le parcours mobile MVP est incomplet.**
   - Sur `main`, la recherche utilise `SEARCH_OFFERS` v1, pas `SEARCH_TRAJETS`.
   - La réservation, l’historique et le billet de `main` reposent sur `DemoBookingService`, `BookingHistoryStore` et un PDF local.
   - Même sur `dev` et `codex`, le mobile n’appelle jamais `SEARCH_AGENCIES`, `GET_AGENCY`, `GET_DEPART`, `LIST_MY_BOOKINGS` ni `GET_BOOKING_RECEIPT`.
   - Les agences proches restent calculées sur `DemoAgencies`, sans appel serveur ni ouverture de Maps.
   - L’écran d’administration mobile ne couvre que la liste des réservations et la désactivation d’une offre v1.

3. **La sécurité annoncée n’est pas livrée sur Android.**
   - `ApiClient` est un client UDP en clair.
   - Les mots de passe, jetons et données de réservation circulent en clair.
   - Aucun client Android n’utilise DTLS.
   - Le cahier des charges est explicite : un prototype UDP clair reste une démonstration isolée, jamais une version sûre.

4. **La démonstration n’est plus reproductible aujourd’hui.**
   - Les 21 départs `OPEN` du seed sont datés du 10 au 13 décembre 2026.
   - Au 29 décembre 2026, ils sont tous passés.
   - Avec une date du jour ou de demain, la recherche ne retourne rien.
   - Sans date, le serveur renvoie encore ces départs passés, puis `CREATE_BOOKING` les refuse en `ALREADY_DEPARTED`.
   - Les tests serveur figent l’horloge au 5 décembre 2026, ce qui masque cette dérive.

5. **Le processus d’équipe n’a pas protégé l’intégration.**
   - Des PR ont été fusionnées directement vers `main` sans passer par une version stable de `dev`.
   - Aucune revue formelle n’apparaît sur les PR examinées.
   - `dev` a été créée tardivement et dans un état incomplet.
   - Les branches prévues `feature/database-booking`, `feature/backend-agencies` et `feature/integration-mvp` n’existent pas.
   - Aucun workflow Android ni `mvp-ci.yml` n’existe.
   - Les issues `#2` à `#7` restent ouvertes alors que des livrables correspondants existent.
   - Les PR `#1` et `#13` sont encore ouvertes.

### 1.3 Lecture des responsabilités

Le problème n’est pas uniquement technique. Les traces montrent **trois flux de travail séparés** :

- **M1 (Julie NGOBOGO)** a construit l’application Android par itérations, avec une base de démonstration solide. L’intégration réelle arrive tard, sur `feature/android-mvp`, et n’atteint pas `main`. Les fonctions F02/F03/F06 restent incomplètes.
- **M2 (Nguegni)** a livré en deux commits massifs un backend et une base fonctionnels. Ces commits arrivent le 5 décembre, sans revue, et sont fusionnés directement dans `main` via la PR `#10`. Plusieurs règles métier écrites ne sont pas respectées.
- **M3 (Wilfried Soking)** a construit un socle sécurité/réseau/documentation de bonne qualité. En revanche, il n’a pas exercé jusqu’au bout son rôle de garde-barrière : il a fusionné lui-même la PR `#10` vers `main`, n’a pas imposé la revue, n’a pas créé la CI Android ni `mvp-ci.yml`, n’a pas réalisé la branche d’intégration finale et n’a pas bloqué les écarts de sécurité ou de cohérence.

La suite du document détaille chaque point avec les preuves.

---

## 2. Méthode, environnement et limites

### 2.1 Méthode

1. Lecture des documents de référence : cahier des charges, extension agences, MVP agences, architecture, modèle de données, contrats JSON, backlog, guides Git M1/M2/M3, plan de tests et audits antérieurs.
2. Lecture du code des branches `main`, `dev`, `feature/android-mvp`, `backend+database` et `codex/pretest-readiness-20261212`.
3. Analyse de l’historique Git : auteurs, dates, commits, fusion de branches.
4. Interrogation de l’API GitHub : branches, PR, issues, workflows et résultats CI.
5. Exécution locale des tests disponibles :
   - tests indépendants de sécurité ;
   - tests backend contre un PostgreSQL 16 local temporaire ;
   - migrations et seed deux fois de suite ;
   - vérification des compteurs et des invariants de base.

### 2.2 Résultats des vérifications exécutées

| Vérification | Environnement | Résultat |
|---|---|---|
| `python3 scripts/verify_all.py` sur `main` | JDK 17.0.21.1 local | **PASS** : 108 scénarios Java, 6 suites, 6 tests de garde-fou, 6 scénarios de proxy UDP |
| `python3 scripts/verify_all.py` sur `codex/pretest-readiness-20261212` | JDK 17 local | **PASS** localement, 108 scénarios |
| Migrations + seed, passe 1 et passe 2 | PostgreSQL 16.2 local | **PASS** |
| Invariants de base | PostgreSQL 16.2 local | **PASS** : 5 villes, 3 entreprises, 6 agences, 8 trajets, 24 départs, 16 tarifs, 10 utilisateurs, 5 réservations, 0 place négative |
| `python3 server/scripts/test.py` | PostgreSQL 16 local + JDK 17 | **PASS** : 12 scénarios d’intégration PostgreSQL/UDP/DTLS |
| CI distante sur `main` | GitHub Actions | Tous les jobs observés sont verts |
| CI distante sur `backend+database` | GitHub Actions | Tous les jobs observés sont verts |
| CI distante sur `codex` | GitHub Actions | `backend-postgres`, `dtls`, `network-security`, `udp-smoke` et `security-preflight (windows)` verts ; `security-preflight (ubuntu-latest)` **en échec** |

### 2.3 Ce qui n’a pas pu être vérifié

- **Compilation Android et APK** : aucun SDK Android n’est installé dans l’environnement d’audit. Aucun workflow Android ne fournit de preuve de build.
- **Exécution sur téléphone réel** : non réalisée.
- **DTLS Android** : impossible à tester, car aucun client Android DTLS n’existe dans le code.
- **Test de charge ou de réseau Wi-Fi réel** : non réalisé.
- **Cause exacte de l’échec GitHub `security-preflight (ubuntu-latest)` sur `codex`** : non déterminée. Le même code passe localement et sur Windows. Ce point reste un signal CI à traiter, pas une preuve de régression fonctionnelle.

Aucun résultat ci-dessus ne doit être lu comme une validation de l’application Android complète.

---

## 3. État réel des branches

### 3.1 Tableau de synthèse

| Branche | Commit | Contenu réel | État d’intégration |
|---|---|---|---|
| `main` | `3671919` | Backend, base, socle sécurité, mobile avec UI, auth et annulation, mais recherche/réservation/historique/billet encore démo ou v1 | **Référence de livraison, mais parcours MVP incomplet** |
| `dev` | `ea75114` | Mobile réel `SEARCH_TRAJETS`, `CREATE_BOOKING`, `GET_REQUEST_STATUS`, `CANCEL_BOOKING` ; backend absent ; un seul workflow `ci.yml` | **Branche d’intégration inutilisable seule** |
| `feature/android-mvp` | `ee80a15` | Même mobile réel que `dev` ; backend absent ; un seul workflow `ci.yml` | **Non intégrable en l’état** |
| `backend+database` | `21c4b60` | Backend, base et migration `006_reservation_pending.sql` ; pas de mobile complet | **Utile comme référence backend, non fusionnée pour la 006** |
| `codex/pretest-readiness-20261212` | `28e2187` | Backend de `main` + mobile réel de `dev` + un test mobile ; 5 migrations seulement | **Base d’intégration la plus proche, mais non officielle et CI Ubuntu rouge** |

### 3.2 Écart `main` / `dev`

`git diff --name-status origin/main origin/dev` montre :

- **143 chemins modifiés** ;
- **106 suppressions** ;
- **34 modifications** ;
- **3 ajouts**.

`dev` ne contient plus que trois fichiers dans les modules backend/socle :

- `server/README.md` ;
- `database/README.md` ;
- `common/README.md`.

Tout le code `server/`, `database/`, `common/`, `protocol/`, `dtls/`, les scripts et la majorité de `docs/` sont absents de `dev`. Le seul workflow restant dans l’arbre de `dev` est `.github/workflows/ci.yml`.

Conséquence : **`dev` n’est pas une branche d’intégration**. Elle ne peut pas recevoir le backend sans une fusion manuelle lourde. La PR `#13` (`dev` → `main`) ouverte ne peut pas non plus livrer un projet complet.

### 3.3 Branches prévues mais absentes

Le document `docs/git/strategie-branches.md` et le backlog prévoient :

- `feature/database-booking` ;
- `feature/backend-agencies` ;
- `feature/integration-mvp`.

Aucune de ces branches n’existe sur le dépôt distant. M2 a poussé `backend+database` à la place. M3 n’a pas créé `feature/integration-mvp`. Le processus écrit n’a donc pas été suivi dès la structure des branches.

### 3.4 PR, issues et gouvernance

Faits observés via l’API GitHub et l’historique Git :

| Élément | État observé |
|---|---|
| PR `#1` `feature/udp-security` → `dev` | Ouverte depuis le 10 novembre 2026 |
| PR `#8` `feature/android-mvp` → `dev` | Fusionnée le 5 décembre 2026 |
| PR `#9` `feature/booking-protocol` → `main` | Fusionnée le 5 décembre 2026, directement vers `main` |
| PR `#10` `backend+database` → `main` | Fusionnée le 5 décembre 2026 par Wilfried Soking, directement vers `main` |
| PR `#11` `fix/udp-proxy-race` → `backend+database` | Fusionnée le 5 décembre 2026 |
| PR `#12` `feature/android-mvp` → `main` | Fermée sans fusion |
| PR `#13` `dev` → `main` | Ouverte |
| PR `#14` `feature/android-mvp` → `main` | Fusionnée le 12 décembre 2026 ; commit de fusion attribué à Julie NGOBOGO |
| PR `#15` `feature/android-mvp` → `dev` | Fusionnée le 12 décembre 2026 ; commit de fusion attribué à Julie NGOBOGO |
| Issues `#2` à `#7` | Ouvertes alors que les livrables correspondants existent en tout ou partie |

Aucune revue ni aucun commentaire n’apparaît sur les PR `#1` et `#8` à `#13` interrogées. Les commits de fusion `#10`, `#11`, `#14` et `#15` montrent que les auteurs ont fusionné leurs propres branches ou des branches de leur périmètre.

Cela contredit directement :

- `docs/git/strategie-branches.md` : « Au moins 1 autre membre relit avant fusion », « M3 relit les PR de M1/M2 », « Toute PR part de dev et cible dev (sauf la PR finale dev → main) » ;
- `docs/git/REGLES-REVUE-FUSION.md` : « Jamais de commit direct sur main ou dev », « CI verte », « au moins un autre membre relit » ;
- `docs/17-bilan-autonome-et-passage-equipe.md` : « Aucun code dans main avant la réception finale ».

---

## 4. Chronologie et contributions

### 4.1 Répartition observée sur `main`

| Auteur | Commits sur `main` | Période | Contribution principale |
|---|---:|---|---|
| Julie NGOBOGO | 19 | 20 novembre – 12 décembre 2026 | Application Android, UI, authentification serveur, annulation, administration, fusion `#14` |
| Wilfried Soking | 14 | 5 novembre – 5 décembre 2026 | Dépôt, socle UDP/sécurité, protocole JSON, DTLS, tests, documentation, CI, fusion `#10`/`#11` |
| Nguegni | 2 | 5 décembre 2026 | Base PostgreSQL et serveur métier complet en deux commits massifs |

Deux commits supplémentaires de Nguegni existent sur `codex/pretest-readiness-20261212` :

- `8cd9978` : intégration du backend de référence ;
- `28e2187` : préparation du mobile réel pour les tests d’intégration.

La branche `dev` contient en plus :

- `ea75114` : fusion de `feature/android-mvp` dans `dev` par Julie NGOBOGO ;
- `ee80a15` : hôte serveur par défaut et recherche réelle, par Julie NGOBOGO.

### 4.2 Lecture factuelle

- Le dépôt démarre le 5 novembre avec M3. Les documents structurants (MVP agences, contrats, stratégie Git) sont écrits le 18 novembre.
- M1 travaille l’application Android du 20 novembre au 12 décembre. Les premiers écrans sont démo. L’auth serveur et l’annulation arrivent le 5 décembre. La recherche réelle arrive le 12 décembre sur `dev`/`feature`, après la fusion `#14` vers `main`.
- M2 reste absent de l’historique jusqu’au 5 décembre. Ce jour-là, il livre la base et le serveur en deux commits, puis la PR `#10` est fusionnée immédiatement vers `main`.
- M3 livre le socle et sa documentation jusqu’au 27 novembre, puis ne produit plus de commit fonctionnel après le 5 décembre, à part la fusion `#10` et `#11`. Aucun commit M3 ne corrige l’intégration mobile ou la CI Android après cette date.

**Constat :** le backend est arrivé après la majorité du travail mobile. Le mobile réel est arrivé après l’intégration du backend dans `main`. Personne n’a réuni les deux dans la branche de livraison. Le calendrier du backlog prévoyait une version 1.0 testée sur `dev` en semaine 4 ; ce jalon n’est pas atteint.

---

## 5. Conformité aux exigences

### 5.1 Parcours MVP agences (`docs/product/mvp-agences.md`)

| Exigence | État backend | État mobile `main` | État mobile `dev`/`codex` | Verdict |
|---|---|---|---|---|
| **F01 Recherche de trajets** | `SEARCH_TRAJETS`, `SEARCH_DEPARTS`, `GET_DEPART` testés | `SEARCH_OFFERS` v1 ou démo ; pas de `SEARCH_TRAJETS` | `SEARCH_TRAJETS` réel | **Partiel** : dépend de la branche |
| **F02 Recherche d’agences** | `SEARCH_AGENCIES` testé | Aucun appel, aucune UI serveur | Aucun appel `SEARCH_AGENCIES` | **Non conforme** |
| **F03 Proximité GPS** | Distance Haversine dispo côté serveur | `NearbyAgenciesActivity` utilise `DemoAgencies` | Identique : `DemoAgencies` | **Non conforme** : pas de serveur, pas de Maps |
| **F04 Comparaison des prix** | 4 tarifs sur un départ, pagination testée | Offres de démo ou v1 | Liste réelle sur `dev`/`codex` | **Partiel** |
| **F05 Réservation** | `CREATE_BOOKING` v2 transactionnel, idempotent, anti-survente testé | `DemoBookingService` | `ApiBookingService` réel sur `dev`/`codex` | **Partiel** : pas dans `main`, clé de reprise fragile |
| **F06 Billet et historique** | `LIST_MY_BOOKINGS`, `GET_BOOKING_RECEIPT` testés | Historique local, PDF local | Toujours aucun appel `LIST_MY_BOOKINGS` ni `GET_BOOKING_RECEIPT` | **Non conforme** |
| **F07 Données de démonstration** | Seed fictif `_DEMO` | Bandeau démo présent | Bandeau démo présent | **Partiel** : données fictives mais toutes expirées |

Précision sur F07 : `docs/product/mvp-agences.md` utilise `F07` pour « Données de démonstration », alors que `docs/01-cahier-des-charges.md` utilise `F07` pour « Annulation ». Les identifiants ne désignent pas les mêmes fonctions selon les documents. Cela ajoute de la confusion au suivi.

### 5.2 Exigences du cahier des charges initial

| Exigence | Observation | Verdict |
|---|---|---|
| **F01 Recherche** | Backend v2 prêt ; mobile réel seulement sur `dev`/`codex` | Partiel |
| **F02 Connexion/déconnexion** | Auth serveur `REGISTER`/`LOGIN`/`LOGOUT` présente côté mobile ; jeton stocké en clair dans `SharedPreferences` | Partiel |
| **F03 Recherche agences** | Backend prêt ; mobile non branché | Non conforme |
| **F04 Détail** | `GET_DEPART` backend ; mobile sans appel | Partiel |
| **F05 Réservation** | Backend transactionnel testé ; mobile réel absent de `main` | Partiel |
| **F06 Mes réservations** | Backend prêt ; mobile local uniquement | Non conforme |
| **F07 Annulation avant départ** | Backend annule et restitue une place ; faille sur départ passé resté `OPEN` | Partiel |
| **F08 Administration** | Backend complet ; mobile limité à liste + désactivation v1 | Partiel |
| **F09 Réseau** | Client UDP avec reprises, corrélation, délais ; pas de DTLS côté mobile | Partiel |
| **F10 Reprise** | `GET_REQUEST_STATUS` backend et mobile `dev`/`codex` ; clé client mutable | Partiel |
| **APK installable** | Aucun build Android exécuté ni vérifié par CI | Non vérifié |
| **Téléphone → serveur sur deux machines** | Non testé dans cet audit ; aucun client DTLS Android | Non vérifié / non livré |
| **Démonstration complète** | Seed expiré ; mobile `main` démo ; mobile réel non fusionné | Non conforme |

### 5.3 Règles métier écrites non respectées

| Règle écrite | Référence | Code observé | Écart |
|---|---|---|---|
| « Une offre déjà réservée ne change plus de prix/horaire/capacité : la désactiver pour les nouvelles ventes et créer une nouvelle offre. » | `docs/01-cahier-des-charges.md` §3 | `PgDepartureRepository.updateDepart` modifie date, heure et capacité même avec des réservations ; seule la capacité minimale est contrôlée | **Violation** |
| « Annuler une réservation si CONFIRMÉ et avant le départ. » | `docs/product/mvp-agences.md` §2 et F07 ; `docs/01` F07 | `PgBookingRepository.cancelBookingAtomic` ne refuse que les statuts `DEPARTED` ; un départ passé resté `OPEN` reste annulable | **Violation** |
| « Un responsable est affecté à une seule agence ; multi-agences = évolution ultérieure. » | `docs/10-extension-agences-recus.md` §Données | `assignAgencyManager` change `users.agency_id` et `agence.manager_user_id` sans démettre l’ancien manager ; aucune contrainte d’unicité sur `agence.manager_user_id` | **Violation** |
| « `ADMIN_UPDATE_AGENCY` : Administrateur global. » | `docs/10-extension-agences-recus.md` tableau contrat | `AdminHandler.updateAgency` utilise `AccessPolicy.canManageAgency`, donc un `AGENCY_MANAGER` peut modifier sa propre agence | **Contradiction document/code** |
| « Jeton en mémoire » | `docs/planning/backlog-mvp.md` M03 | `SessionStore` persiste le jeton dans `SharedPreferences` ; `allowBackup=true` et règles de sauvegarde vides | **Violation** |
| « DTLS obligatoire pour tout échange authentifié » / jamais de version sûre en UDP clair | `docs/integration/limites-et-evolutions.md` §1 ; `docs/01` §4 | `ApiClient` mobile est un client UDP clair ; aucun DTLS Android | **Non conforme** |

---

## 6. Constats détaillés par priorité

### P0 — Bloquants pour l’acceptation du MVP

#### P0-1 — Aucune branche ne réunit le backend et le mobile réel dans l’état de livraison

**Faits :**

- `main` (`3671919`) contient le backend, mais pas le commit `ee80a15` qui branche la recherche réelle par défaut.
- `dev` (`ea75114`) contient `ee80a15`, mais supprime 106 fichiers suivis par rapport à `main`, dont tout le backend et le socle.
- `feature/android-mvp` ne contient pas le backend.
- `codex/pretest-readiness-20261212` réunit les deux, mais n’est pas une branche du processus, n’a pas la migration `006` et a un job CI Ubuntu rouge.

**Conséquence :** le code testé côté serveur et le code testé côté mobile ne sont jamais assemblés dans `main`. La définition de « terminé » du MVP demande un parcours observé sur l’application réelle. Ce n’est pas le cas.

**Responsables :** M3 pour l’intégration et la gouvernance ; M1 et M2 pour l’absence de synchronisation sur une branche commune.

#### P0-2 — Le parcours mobile MVP est incomplet, même sur les branches les plus récentes

**Faits :**

- `ApiClient` sur `main` implémente : `REGISTER`, `LOGIN`, `LOGOUT`, `PING`, `CANCEL_BOOKING`, `ADMIN_LIST_BOOKINGS`, `ADMIN_DISABLE_OFFER`, `SEARCH_OFFERS`. Il n’implémente ni `CREATE_BOOKING`, ni `SEARCH_TRAJETS`, ni `SEARCH_DEPARTS`, ni `GET_DEPART`, ni `GET_AGENCY`, ni `LIST_MY_BOOKINGS`, ni `GET_BOOKING_RECEIPT`.
- `ApiClient` sur `dev`/`codex` ajoute `CREATE_BOOKING`, `GET_REQUEST_STATUS`, `SEARCH_TRAJETS`, mais toujours pas `SEARCH_AGENCIES`, `GET_AGENCY`, `GET_DEPART`, `LIST_MY_BOOKINGS` ni `GET_BOOKING_RECEIPT`.
- `MyBookingsActivity` sur `codex` ajoute l’annulation réelle via `ApiBookingService`, mais la liste reste issue de `BookingHistoryStore` locale.
- `TicketActivity` reste alimentée par `BookingHistoryStore` et `ReceiptPdfGenerator` local ; aucun appel `GET_BOOKING_RECEIPT`.
- `NearbyAgenciesActivity` utilise `DemoAgencies.all()` sur `main`, `dev` et `codex`. Aucun `Intent` de cartographie n’y est présent.
- `AdminActivity` appelle seulement `ADMIN_LIST_BOOKINGS` et `ADMIN_DISABLE_OFFER`.

**Conséquence :** les critères 1, 2 et 4 de `docs/product/mvp-agences.md` §5 ne peuvent pas être satisfaits sur les branches actuelles. Le mobile ne peut ni chercher une agence, ni afficher un reçu serveur, ni afficher l’historique serveur, ni gérer les agences et départs du MVP.

**Responsable principal :** M1. **Revue manquée :** M3.

#### P0-3 — Aucun client Android DTLS ; mots de passe et jetons en UDP clair

**Faits :**

- `mobile/app/src/main/java/cm/allgo/network/ApiClient.java` utilise `DatagramSocket` et envoie le JSON en clair.
- Les actions `REGISTER`, `LOGIN`, `CREATE_BOOKING`, `CANCEL_BOOKING` transportent donc mot de passe, jeton et données personnelles sans chiffrement.
- Aucun code DTLS n’existe dans `mobile/`.
- Le serveur sait faire UDP et DTLS (`DtlsMultiServer`), mais le client ne s’y connecte jamais.
- `docs/01-cahier-des-charges.md` §4 indique : « Un prototype UDP clair reste uniquement une démonstration isolée à données fictives, jamais une version sûre. »
- `docs/integration/limites-et-evolutions.md` indique : « DTLS obligatoire pour tout échange authentifié. »
- `docs/integration/demo-finale.md` prévoit une démonstration sur DTLS avec capture Wireshark montrant que les identifiants ne sont pas lisibles.

**Conséquence :** la condition « sécurité terminée » n’est pas remplie. La démo finale décrite dans les documents ne peut pas être exécutée. Toute affirmation d’application « sécurisée » serait fausse.

**Responsables :** M1 pour le client ; M3 pour l’intégration DTLS Android et le blocage de livraison.

#### P0-4 — Seed expiré : la démonstration de recherche/réservation ne fonctionne plus au 29 décembre 2026

**Faits vérifiés en base :**

- 21 départs `OPEN` sont datés du 10 au 13 décembre 2026.
- Le seed contient aussi un départ `FULL` au 13 décembre, un `CANCELLED` au 13 décembre et un `DEPARTED` au 1er novembre 2026.
- `SearchTrajets` filtre par date seulement si une date est fournie. Sans date, il renvoie les départs `OPEN` même passés.
- `CREATE_BOOKING` refuse tout départ dont l’heure est antérieure à `now` avec `ALREADY_DEPARTED`.
- Les tests serveur utilisent une horloge mutable fixée au 5 décembre 2026 (`ServerIntegrationTests`), donc ils ne détectent pas l’expiration.

**Conséquences :**

- Avec la date du jour ou de demain : aucun résultat.
- Sans date : des départs passés sont affichés, puis la réservation échoue.
- La démo finale « date = demain, 3 agences, 4 départs » ne peut pas se dérouler sans modifier le seed ou créer de nouveaux départs.
- Un départ expiré reste `OPEN` indéfiniment : il pollue la recherche et reste annulable côté réservation.

**Responsable :** M2 pour le seed et la logique temporelle ; M3 pour ne pas avoir testé la démonstration à la date réelle.

---

### P1 — Défauts majeurs de sécurité, de règles métier ou de livraison

#### P1-1 — Jeton persistant en clair et sauvegardable

**Faits :**

- `SessionStore.save` écrit `token` dans `SharedPreferences` privées (`allgo_session`).
- `SessionStore` ne chiffre pas la préférence.
- `AndroidManifest.xml` déclare `android:allowBackup="true"`.
- `backup_rules.xml` et `data_extraction_rules.xml` sont vides : aucune exclusion des préférences de session.
- Le backlog M03 demandait « token en mémoire ».

**Risque :** le jeton peut être copié par une sauvegarde cloud ou un transfert d’appareil. Un accès root ou un backup déverrouillé permet de rejouer la session. Le stockage contredit la règle écrite.

**Correctif attendu :** utiliser `EncryptedSharedPreferences` ou le Keystore, ou limiter le jeton à la mémoire ; désactiver la sauvegarde des préférences de session ; tester la déconnexion et l’expiration.

#### P1-2 — Clé d’idempotence client liée à des champs mutables

**Faits :**

- Dans `BookingRequestStore.keyOf`, la clé inclut `departureId` et `tarifId` sur `codex`, mais aussi `priceXaf`, `seatsLeft`, l’agence, les villes, la date et l’heure.
- `priceXaf` et `seatsLeft` changent après une autre réservation ou une mise à jour de départ.
- Si la première réservation a réussi mais que la réponse est perdue, puis que l’offre est rechargée avec un nouvel état de places, la clé change.
- Un nouvel UUID est alors généré, et le serveur peut créer une seconde réservation.

**Conséquence :** l’idempotence serveur existe, mais le client peut la contourner par un nouvel identifiant de requête. Le scénario F10 « réponse perdue puis reprise » n’est pas sûr dans ce cas.

**Correctif attendu :** clé stable basée uniquement sur `departureId` + `tarifId` + identité du compte. Ne jamais inclure prix, places, libellés ou horaires affichés.

#### P1-3 — Idempotence de `REGISTER` : le mot de passe n’entre pas dans l’empreinte

**Faits :**

- `AuthHandler.register` calcule `requestHash` avec `req.getAction()`, `email` et `displayName` uniquement.
- Le mot de passe est ensuite haché et transmis au repository.
- Avec le même `requestId` et le même email/displayName mais un mot de passe différent, le hash correspond.
- Le repository renvoie le même `userId` sans erreur, sans modifier le mot de passe.
- Le test d’intégration ne vérifie que le conflit sur `displayName`, pas sur le mot de passe.

**Conséquence :** le client peut croire qu’un mot de passe a été enregistré alors que le compte garde l’ancien. Le rejeu n’est pas un conflit. Cela peut bloquer un utilisateur légitime et masquer une erreur de saisie.

**Correctif attendu :** inclure une empreinte du mot de passe (par exemple le hash PBKDF2 final, jamais le mot de passe en clair) dans `requestHash`, ou refuser tout rejeu dont le payload complet diffère. Ajouter un test dédié.

#### P1-4 — Réaffectation d’un manager : l’ancien manager garde ses droits

**Faits :**

- `PgUserRepository.assignAgencyManager` passe le nouvel utilisateur en `AGENCY_MANAGER` avec `users.agency_id = agencyId`.
- Il met `agence.manager_user_id = userId`.
- Il ne rétrograde pas l’ancien manager et ne vide pas son `agency_id`.
- `AccessPolicy.canManageAgency` vérifie seulement `principal.role == AGENCY_MANAGER && agencyId.equals(principal.agencyId)`.
- Le schéma ne pose pas de contrainte d’unicité sur `agence.manager_user_id` ; un utilisateur peut être réaffecté à une autre agence et l’ancienne agence garde un lien obsolète.
- Un même utilisateur peut donc être manager successivement de plusieurs agences, ou plusieurs utilisateurs peuvent conserver des droits sur une même agence.

**Conséquence :** un manager remplacé continue d’accéder aux départs, réservations et reçus de l’agence. C’est une faille d’autorisation, pas seulement une incohérence de données.

**Correctif attendu :** transaction de réaffectation qui démarque l’ancien manager, nettoie les liens, garantit un seul manager par agence et un seul `agency_id` par manager ; tests d’intégration sur la révocation de l’ancien manager.

#### P1-5 — `updateDepart` modifie un départ déjà réservé

**Faits :**

- `AdminHandler.updateDepart` appelle `PgDepartureRepository.updateDepart`.
- La méthode modifie `date_depart`, `heure_depart` et `capacite_totale` sans vérifier l’existence de réservations.
- Elle vérifie seulement que la nouvelle capacité est supérieure ou égale au nombre de places déjà réservées.
- Les réservations existantes conservent `date_depart_fige` et un billet avec l’ancienne heure.
- Le test B05 modifie justement un départ créé sans réservation, ce qui ne couvre pas le cas interdit.

**Conséquence :** contradiction directe avec `docs/01-cahier-des-charges.md` §3. Un départ peut être avancé, reculé ou changé de capacité après réservation. Les billets et `date_depart_fige` deviennent incohérents avec le départ. Un départ passé peut être rendu à nouveau réservable par modification de date.

**Correctif attendu :** si `booked > 0`, refuser toute modification de date/heure/capacité ; autoriser seulement la désactivation pour les nouvelles ventes. Créer une nouvelle offre pour un nouvel horaire. Ajouter un test.

#### P1-6 — Gestion du temps incohérente : départs passés encore `OPEN`, annulation possible après départ

**Faits :**

- Aucun mécanisme ne passe automatiquement un départ à `DEPARTED` à l’heure prévue.
- `cancelBookingAtomic` ne refuse que si `reservation.statut == DEPARTED` ou `depart_programme.statut == DEPARTED`.
- Un départ passé resté `OPEN` ou `CONFIRMED` est donc annulable, et la place est restituée.
- `searchTrajets` sans date renvoie les départs `OPEN` passés.
- Les tests figent l’horloge au 5 décembre et ne couvrent pas l’annulation d’un départ passé encore `OPEN`.

**Conséquence :** les règles « avant le départ » et « places restantes » ne sont pas garanties par le temps réel. Le seed rend le problème visible immédiatement.

**Correctif attendu :** filtrer les départs dont la date/heure est antérieure à `now` dans les recherches publiques ; refuser l’annulation si l’heure de départ est passée, même si le statut n’est pas encore `DEPARTED` ; définir une transition automatique ou un traitement à la volée ; ajouter des tests d’horloge réelle.

#### P1-7 — Preuve de build Android absente et CI mobile inexistante

**Faits :**

- Aucun workflow GitHub ne compile `mobile/`.
- `.github/workflows/` contient `backend-ci.yml`, `ci.yml`, `dtls.yml`, `network-security.yml`, `security-preflight.yml`. Il n’y a ni `mobile-ci.yml` ni `mvp-ci.yml`.
- Le workflow `ci.yml` ne compile que `network-demo`.
- Les tests Android présents sur `main` sont les deux fichiers de squelette (`ExampleUnitTest`, `ExampleInstrumentedTest`). `codex` ajoute un petit test `OfferTest`, mais aucun workflow ne l’exécute.
- `mobile/README.md` affirme « implémentés et compilés » sans preuve CI reproductible.
- L’audit n’a pas pu compiler l’APK, faute de SDK Android dans l’environnement.

**Conséquence :** le livrable « APK installable » n’est pas prouvé. Une régression de compilation peut être fusionnée sans être détectée. Cela contredit `docs/git/REGLES-REVUE-FUSION.md`, qui demande un job `mobile-ci` et un `mvp-ci.yml` (S04, M3).

**Responsable :** M3 pour la CI et l’intégration ; M1 pour la validation de compilation.

#### P1-8 — Gouvernance Git non appliquée : cause directe de la divergence

**Faits :**

- PR `#10` backend → `main` fusionnée directement, sans passer par `dev`, par M3.
- PR `#9` protocole → `main` fusionnée directement.
- PR `#14` et `#15` fusionnées par M1 elle-même.
- PR `#1` toujours ouverte depuis le 10 novembre.
- PR `#13` `dev` → `main` toujours ouverte.
- Aucune revue formelle ni commentaire sur les PR `#1` et `#8` à `#13` interrogées.
- `dev` a été créée tardivement et ne contient plus le backend.
- Les branches prévues n’ont pas été créées.
- Aucune trace de point d’intégration ou d’arbitrage écrit.

**Conséquence :** la divergence `main`/`dev` n’est pas un accident. Elle est la conséquence directe de l’absence d’application des règles de branche et de revue. Le rôle de M3 consistait précisément à empêcher cela.

**Responsabilité :** M3 en premier lieu comme responsable de la coordination, de la sécurité et de l’intégration ; l’équipe entière pour avoir fusionné sans revue.

---

### P2 — Écarts importants à corriger avant la livraison finale

#### P2-1 — `ADMIN_UPDATE_AGENCY` : droit plus large que le document

`docs/10-extension-agences-recus.md` réserve `ADMIN_UPDATE_AGENCY` à l’« Administrateur global ». `AdminHandler.updateAgency` utilise `AccessPolicy.canManageAgency`, qui autorise aussi un `AGENCY_MANAGER` sur sa propre agence.

**Décision à prendre :** soit restreindre le code à `canManageAgenciesAndRoles`, soit corriger le document et justifier ce droit. En l’état, le contrat et le code disent des choses différentes.

#### P2-2 — Migration `006_reservation_pending.sql` orpheline

La migration `006_reservation_pending.sql` existe sur `backend+database`, mais pas sur `main` ni sur `codex`. Elle ajoute un index sur `reservation (request_id, created_at DESC)`. Son intérêt dépend de la recherche des demandes en attente. Elle doit être fusionnée avec le reste du lot ou supprimée si elle n’est plus utilisée. En l’état, `main` et `backend+database` n’ont pas le même schéma.

#### P2-3 — Documentation contradictoire et obsolète

Exemples vérifiés :

- `README.md` racine affirme encore : « L’application métier reste à développer » et « Android et PostgreSQL restent absents », alors que backend, base et mobile existent.
- `README.md` affirme aussi : « Le dépôt distant n’est pas créé par cette archive », ce qui est faux.
- `docs/17-bilan-autonome-et-passage-equipe.md` dit « Aucun code dans main avant la réception finale », alors que `main` contient le backend et le mobile depuis le 5 décembre.
- `docs/integration/limites-et-evolutions.md` dit encore que la réservation/idempotence reste à implémenter par M2 et que les tests sont en mémoire, alors que la suite PostgreSQL existe et passe.
- `docs/audits/rapport-finalisation-m3.md` est un audit du 27 novembre, partiellement obsolète.
- `mobile/README.md` annonce « compilés » sans build CI vérifiable et garde une description d’un mobile partiellement démo.
- Les identifiants `F07` ne désignent pas la même fonction dans `docs/01` (annulation) et `docs/product/mvp-agences.md` (données de démonstration).

**Conséquence :** un nouveau lecteur ne peut pas savoir quel état est vrai. La documentation ne remplit plus son rôle de contrat de vérité.

#### P2-4 — `setUserEnabled` existe mais n’est exposée par aucune action

`PgUserRepository.setUserEnabled` et `SessionStore.revokeUser` existent. Aucun handler, aucune action du protocole et aucun écran mobile ne permettent de désactiver un utilisateur. La révocation d’un compte compromis n’est donc pas opérationnelle par l’API.

**Décision attendue :** ajouter une action d’administration et un test, ou retirer le code mort et documenter que la désactivation se fait en base.

#### P2-5 — Sessions serveur en mémoire : limitation acceptée mais à cadrer

`docs/12-authentification-et-sessions.md` indique explicitement : « Le stockage est en mémoire et mono-serveur : redémarrage = déconnexion de tous. » Ce n’est donc pas une violation du document actuel, mais une limite opérationnelle.

**Conséquence :** chaque redémarrage du serveur déconnecte tous les utilisateurs. Toute démonstration avec redémarrage serveur doit prévoir une reconnexion. Pour une version réelle, une table de sessions ou un stockage partagé sera nécessaire.

#### P2-6 — Échec CI `security-preflight (ubuntu-latest)` sur `codex` non expliqué

Le commit `28e2187` possède :

- `backend-postgres` : succès ;
- `dtls-tests` : succès ;
- `network-security` : succès ;
- `udp-smoke` : succès ;
- `security-preflight (windows-latest)` : succès ;
- `security-preflight (ubuntu-latest)` : **échec**.

Le même `verify_all.py` passe localement sur cette branche : 108 scénarios. L’échec distant n’a donc pas été reproduit. Il peut s’agir d’un test instable, d’une différence d’environnement ou d’un problème de runner. En l’état, la CI de la branche la plus proche de l’intégration est rouge et ne peut pas servir de preuve de fusion.

**Action :** relancer le job, consigner le journal, corriger la cause ou stabiliser le test. Ne pas fusionner sur une CI rouge sans justification écrite.

#### P2-7 — Hôte serveur codé en dur sur `dev`

`ServerConfig.DEFAULT_HOST` sur `dev` vaut `172.20.10.3`, une adresse de réseau local personnel. Si l’utilisateur n’a rien saisi, l’application pointe silencieusement vers cette adresse.

**Risque :** mauvaise configuration en démonstration, fuite d’une adresse d’environnement de développement dans le code. **Correctif :** pas de valeur par défaut implicite, ou adresse de laboratoire documentée et surchargeable clairement.

#### P2-8 — Seed et tests ne protègent pas la démonstration réelle

Le seed est idempotent et bien étiqueté `_DEMO`. En revanche, ses dates sont figées. Les tests serveur figent l’horloge. Aucun test ne vérifie que la recherche par date du jour ou sans date reste cohérente avec l’heure réelle.

**Conséquence :** les tests passent alors que la démonstration réelle échoue le 29 décembre 2026. Un test de « fraîcheur » du seed ou un seed relatif à la date d’exécution est nécessaire.

---

### P3 — Points de qualité et de traçabilité

- **Commits M2 massifs** : deux commits pour l’ensemble base + serveur, sans découpage par tâche A01/A03/B01–B07. La traçabilité tâche → commit → test est faible.
- **Messages de fusion** : `Merge pull request #14 from ...` sans description des tests exécutés ni des tâches couvertes.
- **Statuts du backlog** : le tableau n’est pas mis à jour alors que des tâches sont terminées. Les issues `#2` à `#7` restent ouvertes.
- **Numérotation fonctionnelle** : `F01`–`F10` du cahier initial et `F01`–`F07` du MVP agences se chevauchent avec des sens différents.
- **Branche `dev` de 136 fichiers** : même si le backend est réintégré, l’historique de suppression rend les fusions futures risquées. Il faut choisir une base saine plutôt que d’empiler les fusions.

---

## 7. Analyse par rôle

### 7.1 M1 — Julie NGOBOGO (frontend Android)

**Ce qui a été livré :**

- Projet Android Java/XML, thème, écrans de recherche, résultats, détail, réservation, confirmation, historique, billet, agences proches, administration.
- `ApiClient` asynchrone avec executor, callbacks UI, reprises UDP, corrélation par `requestId`.
- Authentification serveur `REGISTER`/`LOGIN`/`LOGOUT`, stockage de compte, écran admin relié à `ADMIN_LIST_BOOKINGS` et `ADMIN_DISABLE_OFFER`.
- Annulation réelle et réservation réelle sur `dev`/`feature`/`codex`.
- Génération de PDF local et partage via FileProvider.

**Ce qui ne respecte pas l’objectif :**

- Le parcours de `main` reste démo/v1 pour la recherche, la réservation, l’historique et le billet.
- Le mobile réel n’est pas dans `main` ; le commit `ee80a15` est sur `dev`/`feature` seulement.
- F02 agences, F03 proximité serveur/Maps et F06 historique/reçu serveur ne sont pas implémentés.
- Le client reste en UDP clair, sans DTLS.
- Le jeton est persisté en clair et sauvegardable.
- La clé de reprise inclut prix et places, donc peut changer après une réservation.
- L’administration est très partielle par rapport à F08/M06.
- Les tests Android sont quasi inexistants et jamais exécutés en CI.
- La fusion `#14`/`#15` a été faite par M1 elle-même, sans revue tracée.

**Appréciation :** M1 a fourni un volume de travail UI important et une bonne base d’écrans. Le défaut principal est de ne pas avoir convergé vers le contrat MVP agences et de ne pas avoir livré le parcours réel dans `main`. La responsabilité est partagée avec M3, qui devait cadrer l’intégration et refuser les écarts.

### 7.2 M2 — Nguegni (backend et base de données)

**Ce qui a été livré :**

- Modèle PostgreSQL complet, migrations `001` à `005`, seed idempotent.
- Serveur UDP/DTLS, dispatcher, sessions, rôles, handlers auth/recherche/réservation/admin.
- Dépôts PostgreSQL avec transactions, `SELECT FOR UPDATE`, décrément atomique, idempotence persistante.
- Tests d’intégration réels contre PostgreSQL : 12 scénarios passent.
- Preuves de concurrence dernière place et de reprise après redémarrage.

**Ce qui ne respecte pas l’objectif :**

- Livraison en deux commits massifs, sans découpage ni revue, directement fusionnée dans `main` via `#10`.
- `updateDepart` modifie un départ déjà réservé, contrairement au cahier des charges.
- `cancelBookingAtomic` accepte l’annulation d’un départ passé si le statut n’est pas `DEPARTED`.
- `assignAgencyManager` ne révoque pas l’ancien manager ; la politique d’accès laisse donc des droits résiduels.
- `REGISTER` ignore le mot de passe dans l’empreinte d’idempotence.
- `ADMIN_UPDATE_AGENCY` autorise le manager d’agence alors que `docs/10` réserve l’action à l’admin global.
- Le seed fige des dates de décembre 2026, sans protection contre l’expiration.
- La migration `006` reste hors de `main` et de `codex`.
- Les tests figent l’horloge et ne couvrent pas les cas limites ci-dessus.

**Appréciation :** le backend est la partie la plus solide techniquement. Les tests prouvent de vraies propriétés transactionnelles. Mais la qualité d’intégration et la conformité aux règles écrites ne sont pas au niveau : plusieurs règles de sécurité ou de gestion de réservation sont contredites par le code, et l’arrivée tardive en deux blocs a empêché une revue utile.

### 7.3 M3 — Wilfried Soking (sécurité, réseaux, intégration et coordination)

**Ce qui a été livré :**

- Initialisation du dépôt et des documents de cadrage.
- Socle UDP borné, politique d’accès, hachage PBKDF2, sessions, LoginService, rate limiting, validation GPS.
- Preuve DTLS serveur, `DtlsMultiServer`, tests de certificats, rejeu, altération.
- Codec JSON strict, contrat v2 exécutable, 45 scénarios protocole, 8 scénarios de flux sécurisé.
- Harnais de pertes/duplications UDP, garde-fou secrets, CI Linux/Windows.
- Documentation de limites, rapports, guides Git.
- Correction de course sur le proxy UDP.

**Ce qui ne respecte pas l’objectif :**

- **Intégration non réalisée :** aucune branche `feature/integration-mvp`, aucune fusion propre `backend + mobile réel`, aucune version finale testée sur `dev`.
- **Gouvernance non appliquée :** M3 a fusionné la PR `#10` directement dans `main` le 5 décembre, alors que le processus interdit les développements directs sur `main` et demande `dev` comme intégration. La PR `#1` est restée ouverte. La PR `#13` n’a pas été traitée.
- **Revue non exercée :** aucune revue formelle n’apparaît sur les PR examinées, y compris celles de M2 et M1. En tant que relecteur sécurité principal, M3 n’a pas bloqué les écarts `REGISTER`, `assignManager`, `updateDepart`, `cancelBooking` ou jeton en clair sauvegardable.
- **CI incomplète :** pas de `mobile-ci.yml`, pas de `mvp-ci.yml`, pas de build APK ni de tests Android en CI. Le livrable S04 n’est pas terminé.
- **Sécurité mobile non livrée :** le socle DTLS serveur existe, mais aucun client Android DTLS n’a été intégré. M3 ne pouvait pas se contenter de livrer la preuve serveur sans fermer le parcours réel.
- **Documentation non remise à jour :** le README racine et les limites décrivent encore un état antérieur. L’audit M3 du 27 novembre n’a pas été remplacé par un audit final après le 5 décembre.
- **Démonstration non protégée :** le seed expire sans alerte et la démo finale sur DTLS n’est pas exécutable sur les branches actuelles.
- **Décision de livraison absente :** aucun document ne fixe ce qui est accepté, ce qui est refusé et ce qui reste hors périmètre à la date du 29 décembre.

**Appréciation :** M3 a le mieux réussi la partie technique autonome. C’est aussi le rôle qui a le plus manqué à l’objectif global. Le problème n’est pas le socle : c’est l’absence de convergence, de contrôle et de décision finale. Le rôle « sécurité, cohésion, intégration » exigeait de bloquer une fusion sans revue, de refuser une branche `dev` amputée et de refuser une livraison sans parcours Android réel vérifié. Ces décisions n’ont pas été prises.

---

## 8. Ce que révèle l’écart entre les objectifs initiaux et le résultat

Les documents initiaux décrivent un projet clair :

- MVP agences ;
- Android Java/XML ;
- serveur Java + PostgreSQL ;
- UDP + DTLS ;
- parcours recherche → départ → tarif → réservation → billet → historique ;
- preuve d’anti-survente et de reprise après perte ;
- rôle administrateur contrôlé par le serveur ;
- démonstration sur téléphone et PC.

Le résultat réel est :

- un excellent socle de sécurité et un backend testé ;
- une application Android riche mais non branchée complètement au backend sur la branche de livraison ;
- deux branches qui se contredisent ;
- une sécurité mobile en clair ;
- une démonstration cassée par la date ;
- une documentation qui décrit plusieurs états différents ;
- un processus Git écrit mais non appliqué.

**La dérive n’est pas seulement technique.** Elle est organisationnelle. Les traces montrent que chacun a livré dans son module, sans point de rendez-vous bloquant. M3 a produit les documents et les contrôles, mais ne les a pas transformés en contraintes réelles. M1 a avancé sur l’UI et l’intégration tardive sans alignement final. M2 a livré un gros bloc fonctionnel sans revue ni synchronisation. Le résultat est une addition de travaux plutôt qu’une version intégrée.

---

## 9. Plan d’action priorisé

### Étape 0 — Reprendre le contrôle de la version (bloquant, à faire avant tout nouveau développement)

1. **Geler `main`** : aucune nouvelle fusion sans revue et sans CI complète.
2. **Choisir une base d’intégration unique.** Recommandation : partir de `codex/pretest-readiness-20261212` ou d’une fusion explicite `main` + mobile réel, créer `feature/integration-mvp`.
3. **Réintégrer la migration `006`** dans la base choisie ou la retirer formellement.
4. **Réparer le seed temporel** : générer les départs de démonstration par rapport à la date du jour (ex. J+1 à J+7) ou fournir un script de rafraîchissement. Interdire les départs `OPEN` passés dans la recherche.
5. **Créer un état de référence `dev` sain** : ne pas continuer à fusionner dans une branche qui a supprimé le backend. Soit restaurer le contenu depuis `main` + mobile réel, soit recréer `dev` à partir de la base d’intégration choisie.
6. **Mettre à jour le backlog et les issues** : fermer ce qui est fait, rouvrir ce qui est réellement bloqué, rattacher chaque tâche à un commit et un test.

**Critère de sortie :** une seule branche contient backend + base + mobile réel + migration `006` + seed valide. Elle compile et passe la CI.

### Étape 1 — Fermer les P0 (semaine 1)

| Action | Responsable | Preuve attendue |
|---|---|---|
| Intégrer le mobile réel (`SEARCH_TRAJETS`, `CREATE_BOOKING`, `GET_REQUEST_STATUS`, `CANCEL_BOOKING`) dans la base d’intégration | M1 + M3 | Commit sur `feature/integration-mvp`, test manuel et test automatisé |
| Ajouter `SEARCH_AGENCIES`, `GET_AGENCY`, `GET_DEPART` au mobile | M1 | Écran agences alimenté par le serveur, distance Haversine |
| Ajouter `LIST_MY_BOOKINGS`, `GET_BOOKING_RECEIPT` au mobile, avec le serveur comme source de vérité | M1 | Historique et reçu serveur, PDF généré depuis le reçu serveur |
| Remplacer `DemoAgencies` par le serveur dans `NearbyAgenciesActivity` | M1 | Recherche GPS/ville + fallback manuel + ouverture Maps |
| Intégrer DTLS côté Android ou acter formellement un refus de livraison sans DTLS | M1 + M3 | Test téléphone → serveur DTLS, certificat incorrect refusé, capture Wireshark |
| Rafraîchir le seed et tester la démo à la date réelle | M2 | Recherche Yaoundé→Douala avec date J+1, réservation confirmée |
| Ajouter `mobile-ci.yml` : `assembleDebug` + tests unitaires | M3 | Job GitHub vert sur la branche d’intégration |
| Ajouter `mvp-ci.yml` : migrations + seed + tests backend + tests de sécurité + build mobile | M3 | Job de bout en bout vert |

### Étape 2 — Corriger les P1 backend et sécurité (semaine 1–2)

| Action | Responsable | Fichier concerné |
|---|---|---|
| Inclure le mot de passe dans l’empreinte d’idempotence de `REGISTER` | M2 | `AuthHandler.java` |
| Refuser la modification d’un départ ayant des réservations | M2 | `PgDepartureRepository.updateDepart` |
| Refuser l’annulation d’un départ passé même si son statut est encore `OPEN` | M2 | `PgBookingRepository.cancelBookingAtomic` |
| Filtrer les départs passés dans `searchTrajets` et `searchDeparts` | M2 | `PgDepartureRepository` |
| Révoquer l’ancien manager lors d’une réaffectation et garantir un seul manager par agence | M2 | `PgUserRepository.assignAgencyManager` + schéma |
| Restreindre `ADMIN_UPDATE_AGENCY` à l’admin global, ou corriger le document | M2 + M3 | `AdminHandler.updateAgency` / `docs/10` |
| Déplacer le jeton vers un stockage chiffré ou la mémoire et bloquer la sauvegarde des préférences | M1 | `SessionStore.java`, `AndroidManifest.xml`, règles de backup |
| Rendre la clé de reprise stable : `departureId` + `tarifId` + compte uniquement | M1 | `BookingRequestStore.java` |
| Supprimer l’hôte codé en dur ou le remplacer par une configuration explicite | M1 | `ServerConfig.java` |
| Ajouter une action de désactivation utilisateur ou retirer le code mort | M2 + M3 | protocole + handler + `SessionStore.revokeUser` |
| Ajouter les tests manquants pour chaque correctif ci-dessus | M2 + M3 | `ServerIntegrationTests`, tests mobiles |

### Étape 3 — Aligner la documentation et le processus (semaine 2)

1. Réécrire le `README.md` racine pour décrire l’état réel, les limites et les commandes.
2. Mettre à jour `docs/integration/limites-et-evolutions.md` et `docs/17` : le backend n’est plus « à implémenter ».
3. Remplacer `docs/audits/rapport-finalisation-m3.md` par un audit de clôture avec date, commit, commandes exécutées et résultats.
4. Mettre à jour `mobile/README.md` : ne pas écrire « compilé » sans preuve reproductible.
5. Unifier la numérotation des fonctions entre `docs/01` et `docs/product/mvp-agences.md`.
6. Fermer les issues terminées, mettre à jour les statuts du backlog.
7. Activer ou appliquer la règle : 1 PR = 1 tâche = 1 relecteur minimum ; M3 relit M1/M2 ; M1/M2 relisent M3 ; aucune fusion sur `main` sans PR depuis `dev` ou la branche d’intégration validée.
8. Ne plus fusionner une PR avec une CI rouge non expliquée.

**Critère de sortie :** un lecteur externe peut comprendre l’état du projet en lisant le README et lancer la démonstration avec les commandes documentées.

### Étape 4 — Démonstration finale et preuves (date cible à fixer)

La démonstration doit être consignée avec :

- date, commit, environnement, versions JDK/Android/PostgreSQL ;
- téléphone réel et PC sur le même LAN ;
- serveur en mode DTLS ;
- recherche Yaoundé → Douala à une date future ;
- agence proche GPS + fallback manuel ;
- réservation confirmée avec référence ;
- billet PDF issu du reçu serveur ;
- historique paginé depuis le serveur ;
- annulation avec restitution unique d’une place ;
- perte de réponse simulée avec reprise par le même UUID ;
- deux clients sur la dernière place : un succès, un `NO_CAPACITY` ;
- refus d’un reçu d’autrui ;
- refus d’un mauvais certificat DTLS ;
- capture réseau montrant que les identifiants ne sont pas lisibles.

Sans ces preuves, l’application ne peut pas être déclarée « sécurité terminée » ni « MVP terminé ».

---

## 10. Critères de sortie proposés

Le projet peut être déclaré livrable lorsque **tous** les critères suivants sont vrais sur un même commit :

1. Une seule branche d’intégration contient `mobile/`, `server/`, `database/`, `common/`, `protocol/`, `dtls/`, les scripts et les documents.
2. `main` reçoit cette version par une PR revue par au moins deux personnes, avec CI verte et description des tests.
3. `python scripts/verify_all.py` passe.
4. `python server/scripts/test.py` passe contre PostgreSQL.
5. `database/verify.sh` passe sur deux exécutions.
6. `mobile-ci` compile l’APK et exécute les tests unitaires.
7. `mvp-ci.yml` exécute le parcours de bout en bout.
8. La recherche avec date future retourne au moins un départ Yaoundé→Douala du seed.
9. La réservation réelle est créée depuis l’application, l’historique serveur et le reçu serveur sont utilisés, le PDF est généré depuis le reçu.
10. Aucun mot de passe, jeton ou donnée sensible ne circule en clair sur le réseau de démonstration.
11. Les P0 et P1 du présent audit sont fermés ou explicitement acceptés par une décision écrite avec justification.
12. La documentation décrit l’état réel et les limites connues.
13. Les issues et le backlog sont à jour.
14. Aucun secret, `.env`, clé ou fichier temporaire n’est suivi par Git.

---

## 11. Conclusion

ALL GO CM possède désormais des briques techniques réelles. Le backend et la base ne sont pas des maquettes. Les tests de sécurité et d’intégration ont de la valeur. Ce n’est pas un projet vide.

Mais le projet n’est pas encore une application livrable. Il manque le lien entre les briques :

- le mobile de `main` ne parle pas le langage du MVP agences ;
- le mobile réel n’est pas dans `main` ;
- le backend est absent de `dev` ;
- le client Android n’a pas DTLS ;
- le seed est expiré ;
- le parcours F02/F06 n’existe pas ;
- la CI mobile n’existe pas ;
- les règles Git écrites n’ont pas été appliquées ;
- les rôles M1, M2 et M3 ont produit trois lots séparés au lieu d’une version intégrée.

La priorité n’est pas d’ajouter de nouvelles fonctionnalités. La priorité est de **réunir ce qui existe dans une seule branche**, de **réparer les règles métier contredites par le code**, de **sécuriser le mobile**, de **rafraîchir la démonstration** et de **prouver le parcours complet sur un téléphone réel**. Tant que ces points ne sont pas faits, le projet doit rester marqué comme non livrable.

---

## Annexe A — Commandes et preuves exécutées

```text
# Tests indépendants de sécurité (JDK 17 local)
python3 scripts/verify_all.py
→ PASS : 108 Java scenarios in 6 suites, 6 guard tests, 6 UDP fault-injection proxy scenarios

# Tests backend contre PostgreSQL 16 local
migrations 001..005 + seed_demo.sql, passe 1
migrations 001..005 + seed_demo.sql, passe 2
→ PASS database verification
→ COUNTS ville=5, entreprise_transport=3, agence=6, trajet=8,
  depart_programme=24, tarif=16, users=10, reservation=5
→ OPEN_DEPART_RANGE = (2026-12-10, 2026-12-13, 21)
python3 server/scripts/test.py
→ ALL PASS : 12 backend PostgreSQL/UDP/DTLS scenarios
```

### Résultats CI GitHub observés

- `main` `3671919` : `network-security`, `dtls-tests`, `security-preflight (ubuntu)`, `security-preflight (windows)`, `udp-smoke` → succès.
- `backend+database` `21c4b60` : `udp-smoke`, `dtls-tests`, `backend-postgres`, `network-security`, `security-preflight (ubuntu)`, `security-preflight (windows)` → succès.
- `codex/pretest-readiness-20261212` `28e2187` : `backend-postgres`, `dtls-tests`, `network-security`, `udp-smoke`, `security-preflight (windows)` → succès ; `security-preflight (ubuntu-latest)` → échec.
- `feature/android-mvp` `ee80a15` : seul `udp-smoke` apparaît dans les checks du commit ; pas de backend-ci ni de mobile-ci.

## Annexe B — Fichiers clés à corriger

| Sujet | Fichiers |
|---|---|
| Recherche mobile / contrat MVP | `mobile/app/src/main/java/cm/allgo/network/ApiClient.java`, `ResultsActivity.java`, `SearchActivity.java` |
| Réservation et reprise | `mobile/app/src/main/java/cm/allgo/booking/ApiBookingService.java`, `BookingRequestStore.java`, `BookingActivity.java` |
| Historique et reçu | `MyBookingsActivity.java`, `TicketActivity.java`, `BookingHistoryStore.java`, `ReceiptPdfGenerator.java` |
| Agences proches et Maps | `NearbyAgenciesActivity.java` |
| Session mobile | `session/SessionStore.java`, `AndroidManifest.xml`, `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml` |
| Configuration serveur mobile | `network/ServerConfig.java` |
| Idempotence inscription | `server/src/main/java/cm/allgo/server/handlers/AuthHandler.java` |
| Gestion départ | `server/src/main/java/cm/allgo/server/repositories/pg/PgDepartureRepository.java` |
| Annulation / réservation | `server/src/main/java/cm/allgo/server/repositories/pg/PgBookingRepository.java` |
| Managers et utilisateurs | `server/src/main/java/cm/allgo/server/repositories/pg/PgUserRepository.java`, `common/src/main/java/cm/allgo/security/AccessPolicy.java` |
| Administration agence | `server/src/main/java/cm/allgo/server/handlers/AdminHandler.java` |
| Seed et temps | `database/seed/seed_demo.sql`, `server/src/test/java/cm/allgo/server/ServerIntegrationTests.java` |
| Migration manquante | `database/migrations/006_reservation_pending.sql` (sur `backend+database` seulement) |
| CI et gouvernance | `.github/workflows/`, `docs/git/`, `docs/audits/` |

## Annexe C — Décisions à prendre par l’équipe

1. **DTLS Android** : est-ce un critère de livraison ferme pour le MVP académique, ou une limite acceptée par écrit avec l’enseignant ? Le cahier des charges dit « jamais une version sûre » en UDP clair. En l’état, l’application ne peut pas être présentée comme sécurisée.
2. **`ADMIN_UPDATE_AGENCY`** : administrateur global uniquement, ou manager de sa propre agence ? Le document et le code doivent dire la même chose.
3. **Multi-agences par manager** : le MVP dit « un responsable par agence ». Le code de réaffectation doit révoquer proprement l’ancien manager ou assumer explicitement le multi-agence.
4. **Sessions** : accepter la perte de toutes les sessions au redémarrage pour le MVP, ou ajouter un stockage persistant avant toute démonstration avec redémarrage.
5. **Départ réservé modifiable** : appliquer la règle du cahier des charges (désactivation + nouvelle offre) ou modifier la règle par décision explicite. En l’état, le code contredit le document.
6. **Base d’intégration** : choisir entre repartir de `codex`/`main` ou reconstruire `dev`. Poursuivre avec la `dev` actuelle sans backend ferait perdre du temps et créerait de nouveaux conflits.
