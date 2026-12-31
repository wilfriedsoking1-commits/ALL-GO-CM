# Journal d'intégration — ALL GO CM

**Ouvert le :** 29 décembre 2026
**Règle :** seul M3 écrit dans ce journal. Une entrée par fusion de PR et une entrée à
chaque point d'intégration (fin d'onde). Un travail absent de ce journal n'est pas
réputé intégré.

**Légende :** ID de tâche = identifiant de la feuille de route ; Résultat = Fusionné /
Refusé / Bloqué.

## Entrées

| Date et heure | Onde | Tâche | PR | Commit | Preuve (tests / vérification) | Résultat |
|---|---|---|---|---|---|---|
| 2026-12-29 | 0 | M3-00 | – | `9199077` | `feature/integration-mvp` créée depuis `28e2187` ; migration `006_reservation_pending.sql` prise sur `21c4b60` ; branche poussée sur GitHub | Fusionné |
| 2026-12-29 | 0 | M3-00 | – | `c73cad6` | Cahier v3, rythme v3, journal, stratégie Git, modèle de PR, audit, cadrage, étude et feuille de route PDF poussés ; CI verte sur `c73cad6` (dont `security-preflight` Ubuntu et Windows) ; tag local `v0.9-base-integration` créé (non poussé : pas de droit de push de tag dans cette session) | Fusionné |
| 2026-12-29 | 0 | M3-00 | – | – | Création des issues GitHub : **bloquée** — aucun jeton `issues:write` dans la session ; script prêt `scripts/create_mvp_issues.py` (27 tâches, relançable) | Bloqué |
| 2026-12-29 | 1 (anticipé) | M3-CI1 | – | `6c66f50` | `mobile-ci.yml` (assembleDebug + tests unitaires) et `mvp-ci.yml` (garde-fou, `verify_all.py`, PostgreSQL + migrations/seed, `server/scripts/test.py`, `test_mvp_flows.py`, build Android) ; sur `7120138` : `android`, `android-build`, `security-and-protocol`, `backend-postgres` tous verts | Fusionné |
| 2026-12-29 | 1 (anticipé) | M3-CI2 | – | `222015b` | Job `security-preflight (ubuntu-latest)` **vert** sur `c73cad6` et `7120138` (même code que `28e2187` + 006 + docs). Échec du 12/12 non reproduit ; log du 12/12 inaccessible sans droits admin ; cause exacte non établie. Le workflow publie désormais les 20 dernières lignes de `verify_all.py` en annotation d'échec | Fusionné (cause non établie, surveillée) |
| 2026-12-29 | 2 (anticipé) | M3-I1 | – | `ccdcd93` | `python3 scripts/test_mvp_flows.py` → `ALL PASS: 4 MVP UDP flow scenarios` (perte 1re réponse, doublon, annulation idempotente, dernière place) ; `python3 server/scripts/test.py` → `ALL PASS: 12 backend PostgreSQL/UDP/DTLS scenarios` | Fusionné |
| 2026-12-29 | 2 (anticipé) | M3-I1 | – | `2611f9c` | `docs/integration/contrat-mobile-backend.md` v2.2 : enveloppes, `REGISTER`/`LOGIN`/`LOGOUT`/`PING`, actions d'administration, défauts B01/B05/B06, section de vérification M3-I1 | Fusionné |
| 2026-12-29 | 4 (anticipé) | M3-H1 | – | `0cdac6d` | `README.md` racine et `docs/integration/limites-et-evolutions.md` v2.0 réécrits pour l'état réel du 29/12 ; harnais perte/doublon/concurrence opérationnel | Fusionné |
| 2026-12-29 | 3 (anticipé) | M3-DEV1 | #16 | `7120138` | Reconstruction de `dev` : merge de `feature/integration-mvp` dans une branche dédiée `feature/m3-rebuild-dev`, conflits mobile résolus (8 fichiers = version `dev` conservée ; `Offer.java` = version intégration `departureId`/`tarifId` + alias `getOfferId()` ; `OfferTest` conservé), puis fast-forward de `dev`. Preuves locales : `database/verify.sh` PASS, `server/scripts/test.py` 12 PASS, `test_mvp_flows.py` 4 PASS, `./gradlew assembleDebug testDebugUnitTest` BUILD SUCCESSFUL ; CI GitHub verte sur `7120138`. PR #16 fusionnée automatiquement à l'avancement de `dev` | Fusionné |
| 2026-12-29 | 1→6 | M3-R1 | – | – | Revue continue : **en attente** des PR de M1 et M2 (aucune PR reçue à ce jour) | En attente |
| 2026-12-30 | 0 | M3-00 | – | – | Issues #17 à #43 créées le 30/12 à 10:57 UTC (27 tâches M1/M2/M3, toutes ouvertes, 0 commentaire) ; tag `v0.9-base-integration` poussé sur `f2e8913` ; CI du tag verte (23/23 check-runs `success` sur `f2e8913`) | Fusionné |
| 2026-12-30 | 1→6 | M3-R1 | – | – | Audit M1/M2 du 30/12 : aucun avancement depuis le 12/12 (0/9 M1, 0/9 M2) ; PR #13 (`dev` → `main`, ouverte depuis le 05/12) toujours en conflit, à fermer ou remplacer | En attente |
| 2026-12-30 | 1 | M1-S1, M1-S2 | #44 | `83b28af` | Revue M3 de la PR #44 (branche `feature/android-mvp-v2`, 9 fichiers, `mobile/` seulement) : jeton chiffré AES-256-GCM via AndroidKeyStore sans repli en clair (`TokenCipher`), `allowBackup="false"` + exclusion de `allgo_session.xml` ; `DEFAULT_HOST` supprimé, clé de reprise = `offerId\|tarifId` ; 2 tests unitaires (`TokenCipherTest`, `BookingRequestStoreTest`) ; 15/15 check-runs verts sur `83b28af` ; build Android non relancé localement (pas de JDK, preuve CI). Réserves : titre/description de la PR ne citent que M1-S1, cases DoD non cochées ; test local sur téléphone non fait | Fusionné |
| 2026-12-30 | 1 | M1-S3 | #45 | `2cc7dd1` | Revue M3 de la PR #45 (branche `feature/android-mvp-v2`, 8 fichiers, `mobile/` seulement) : `SEARCH_AGENCIES` (pagination par curseur offset, tri par distance si coordonnées) et `GET_AGENCY` (latitude/longitude) consommés via `AgencyMapper` ; `Agency` étendu (operator, district, address, distanceKm) ; `NearbyAgenciesActivity` passe au serveur réel (plus de `DemoAgencies`) avec garde `ServerConfig.host()` vide ; 5 tests unitaires (`AgencyMapperTest`) ; `security_guard.py` PASS ; CI sur `2cc7dd1` : 21/22 verts (1 `dtls-tests` échec sur 3 runs, flaky probable, non lié au code mobile). Conforme au contrat v2.2 (`agencyMap` serveur : agencyId, name, operator, city, district, address, services, distanceKm/latitude-longitude, active). Réserves : titre/description à vérifier, validation sur téléphone non faite (captures attendues), CI dtls-tests flaky | Fusionné |
| 2026-12-30 | 1 | M3-DEV1 | – | `2cc7dd1` | `dev` avancée en avance rapide de `83b28af` à `2cc7dd1` (M1-S3) ; `feature/integration-mvp` poussée à `2cc7dd1` ; `main` inchangée (`3671919`) | Fusionné |
| 2026-12-31 | 1 | M2-B01 | #47 | `845dc22` | Revue M3 de la PR #47 (branche `feature/backend-agencies` créée depuis `5e8f6a7`, 4 fichiers, `server/` seulement, +105/-28) : le hash PBKDF2 du mot de passe entre dans l'empreinte d'idempotence de `REGISTER` (`AuthHandler` + `RegistrationCrypto`), sans exposer le mot de passe en clair et avec un seul calcul PBKDF2 par requête ; au rejeu, `PgUserRepository.findAndVerifyRegistration` vérifie le mot de passe via `PasswordHasher.verify` et compare `request_hash` (`REQUEST_ID_CONFLICT` si l'email, le nom ou le mot de passe diffère ; même `userId` si identique) ; re-vérification du rejeu sur violation d'unicité ; test `M2-B01` ajouté (`ServerIntegrationTests`). Preuves : `security_guard.py` PASS ; CI sur `845dc22` : 6/6 verts (`backend-postgres`, `dtls-tests`, `security-preflight` Ubuntu + Windows, `udp-smoke`, `network-security`). Non exécuté localement (pas de JDK/PostgreSQL ici) ; `server/scripts/test.py` 13 scénarios PASS rapporté par M2. Réserve non bloquante : une requête d'inscription en cours au moment du déploiement (ancienne empreinte sans mot de passe) recevra `REQUEST_ID_CONFLICT` à son rejeu ; cas rare, sans effet sur les nouveaux comptes | Fusionné |
| 2026-12-31 | 1 | M3-DEV1 | – | `845dc22` | `dev` avancée en avance rapide de `2cc7dd1` à `845dc22` (M2-B01) ; `feature/integration-mvp` poussée à `845dc22` ; `main` inchangée (`3671919`) | Fusionné |
| 2026-12-29 | 5 | M3-DTLS | – | – | **Bloqué** : le client DTLS Android dépend de M1-S8 et d'un téléphone réel ; aucun test DTLS sur terminal à ce jour | Bloqué |
| 2026-12-29 | 6 | M3-DEMO | – | – | **Bloqué** : dépend du parcours complet M1/M2 et du DTLS ; PR finale `dev` → `main` non ouverte | Bloqué |

## Points d'intégration (fin d'onde)

| Onde | Date prévue | État | Bilan (faits, preuves, écarts, décisions) |
|---|---|---|---|
| 0 | 2026-12-29 | Terminée (complétée le 30/12) | Branche `feature/integration-mvp` publiée (`7120138`) ; 006 ajoutée ; docs v3 publiés ; CI toute verte sur `7120138`. Complété le 30/12 : issues #17–#43 créées, tag `v0.9-base-integration` poussé sur `f2e8913`, CI du tag verte. |
| 1 | 2026-12-31 | En cours (M3 anticipé le 29/12 ; M1-S1, M1-S2, M1-S3 le 30/12 et M2-B01 le 31/12 fusionnés) | CI mobile et MVP créées et vertes ; cause du job Ubuntu non reproduite, job vert ; PR #44 fusionnée (`83b28af`), PR #45 fusionnée (`2cc7dd1`), PR #47 fusionnée (`845dc22`) et `dev` avancée. Reste : PR M2-B02 (attendue de M2 sur `feature/backend-agencies`) ; PR #13 à fermer ; issues #17, #18, #19 et #26 à fermer ; validation sur téléphone de M1-S3 (captures) ; écart seed : 6 agences dont 1 seule à Yaoundé (M1 attend 4 pour tester la proximité, M2-B07). |
| 2 | 2027-01-05 | En cours (M1-S3 fusionné le 30/12) | Flux perte/doublon/annulation/dernière place prouvés sur le serveur réel ; contrat v2.2 à jour ; M1-S3 fusionné (`2cc7dd1`) ; reste : validation téléphone M1-S3, M1-S4, M2-B03, M2-B04. |
| 3 | 2027-01-07 | À venir (M3-DEV1 anticipé le 29/12) | `dev` reconstruite et avancée en fast-forward à `7120138` (PR #16) ; CI verte ; reste : PR M1-S5, M1-S6, M2-B05, M2-B06, M2-B07. |
| 4 | 2027-01-11 | À venir (M3-H1 anticipé le 29/12) | Harnais I03 et documentation README/limites réécrits ; reste : PR M1-S7, M2-B08, M2-B09. |
| 5 | 2027-01-13 | À venir | DTLS Android (M3-DTLS + M1-S8) ; capture réseau ; ou limite C2 écrite et acceptée. |
| 6 | 2027-01-15 | À venir | PR finale `dev` → `main` (3 validations), tag `v1.0-mvp`, démonstration, rapport. |

## Décisions d'équipe

| Date | Décision | Portée |
|---|---|---|
| 2026-12-29 | Décisions C1–C10 et E1–E6 retenues par M3 | Cahier des charges v3.0 |
| 2026-12-29 | Base d'intégration : `28e2187` + migration `006` ; `dev` reconstruite par fusion de l'intégration dans une branche dédiée, sans force-push | M3-00, M3-DEV1 |
| 2026-12-29 | Conflits mobile du merge `dev` ↔ intégration : version `dev` conservée pour 8 fichiers ; `Offer.java` garde `departureId`/`tarifId` avec alias `getOfferId()` ; `OfferTest` conservé | Résolution M3-DEV1, tracée dans la PR #16 |
| 2026-12-29 | Cause de l'échec `security-preflight (ubuntu-latest)` du 12/12 non établie (non reproduit, job vert sur `c73cad6` et `7120138`) ; diagnostic ajouté dans le workflow | M3-CI2 |
| 2026-12-29 | Travail M3 des ondes 1 à 4 exécuté par anticipation le 29/12 ; seules les tâches dépendant de M1/M2 restent ouvertes | Journal |
| 2026-12-30 | PR #44 (M1-S1 + M1-S2) acceptée par M3 et fusionnée dans `feature/integration-mvp` par avance rapide (`f2e8913` → `83b28af`) ; `dev` avancée au même commit | M3-R1, M3-DEV1 |
| 2026-12-30 | Réserves acceptées sans blocage : titre/description de la PR #44 incomplets, cases DoD non cochées, ancien jeton en clair possible sur une installation déjà connectée avant mise à jour jusqu'à reconnexion/déconnexion | M1-S1, M1-S2 |
| 2026-12-30 | M1 peut enchaîner sur M1-S3 (serveur : `SEARCH_AGENCIES`, `GET_AGENCY`, `SEARCH_DEPARTS`, `GET_DEPART` déjà servis ; contrat v2.2). Preuve S3 avec les 4 agences `_DEMO` de Yaoundé et recherche de départs à date réelle : dépend de M2-B07 (seed), pas encore fait | M3 |
| 2026-12-30 | PR #45 (M1-S3) acceptée par M3 et fusionnée dans `feature/integration-mvp` par avance rapide (`0bfdbb7` → `2cc7dd1`) ; `dev` avancée au même commit. Réserves : titre/description à vérifier, validation sur téléphone non faite, CI dtls-tests flaky (1 échec sur 3 runs, non lié au code mobile) | M3-R1, M3-DEV1 |
| 2026-12-31 | PR #47 (M2-B01) acceptée par M3 et fusionnée dans `feature/integration-mvp` par avance rapide (`5e8f6a7` → `845dc22`) ; `dev` avancée au même commit. M2 peut enchaîner M2-B02 (une PR dédiée). Réserve non bloquante : rejeu d'une inscription en cours pendant le déploiement → `REQUEST_ID_CONFLICT` | M3-R1, M3-DEV1 |
| 2026-12-30 | Écart seed signalé à M2 : le seed actuel (`backend+database`, commit `0546822`) contient 6 agences dont 1 seule à Yaoundé (Mvan). M1-S3 a besoin de 4 agences à Yaoundé pour tester le tri par distance. M2 doit mettre à jour le seed. M3 ne modifie pas `database/` | M3, M2 |
