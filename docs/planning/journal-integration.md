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
| 2026-12-29 | 5 | M3-DTLS | – | – | **Bloqué** : le client DTLS Android dépend de M1-S8 et d'un téléphone réel ; aucun test DTLS sur terminal à ce jour | Bloqué |
| 2026-12-29 | 6 | M3-DEMO | – | – | **Bloqué** : dépend du parcours complet M1/M2 et du DTLS ; PR finale `dev` → `main` non ouverte | Bloqué |

## Points d'intégration (fin d'onde)

| Onde | Date prévue | État | Bilan (faits, preuves, écarts, décisions) |
|---|---|---|---|
| 0 | 2026-12-29 | Terminée | Branche `feature/integration-mvp` publiée (`7120138`) ; 006 ajoutée ; docs v3 publiés ; tag `v0.9-base-integration` local ; CI toute verte sur `7120138`. Seule réserve : issues GitHub et push du tag bloqués faute de jeton dans la session. |
| 1 | 2026-12-31 | À venir (travail M3 anticipé le 29/12) | CI mobile et MVP créées et vertes ; cause du job Ubuntu non reproduite, job vert ; reste : PR M1-S1, M1-S2, M2-B01, M2-B02 et revue. |
| 2 | 2027-01-05 | À venir (M3-I1 anticipé le 29/12) | Flux perte/doublon/annulation/dernière place prouvés sur le serveur réel ; contrat v2.2 à jour ; reste : PR M1-S3, M1-S4, M2-B03, M2-B04. |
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
