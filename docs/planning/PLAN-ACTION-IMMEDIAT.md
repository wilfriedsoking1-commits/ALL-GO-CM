# Plan d'action immédiat — dès maintenant

> **Document historique (18 novembre 2026).** Il ne fait plus règle. Il est remplacé par
> `docs/planning/rythme-equipe.md` (v3.0, 29 décembre 2026) et
> `docs/01-cahier-des-charges.md` (v3.0).

Version 2.0 — 18 novembre 2026.

## Ce que chacun fait aujourd'hui

### M1 — Frontend Android
**Dès maintenant** :
1. `git fetch origin && git checkout -b feature/android-mvp origin/dev`
2. Créer le projet Android Studio dans `mobile/` (Java/XML, minSdk 24, targetSdk 34)
3. Intégrer `common/src/main/java/cm/allgo/network/` comme source partagée (pas de copie)
4. Ajouter `INTERNET` et `ACCESS_COARSE_LOCATION` au manifeste
5. Créer un écran vide `MainActivity` avec un bouton « PING »
6. Commuter sur `feature/android-mvp` et ouvrir une PR brouillon vers `dev`

**Critère de fin de journée** :
- [ ] `./gradlew assembleDebug` réussit
- [ ] L'APK est installable sur un téléphone
- [ ] La branche `feature/android-mvp` existe sur GitHub

---

### M2 — Backend et BDD
**Dès maintenant** :
1. `git fetch origin && git checkout -b feature/database-booking origin/dev`
2. Lire `docs/architecture/modele-donnees.md`
3. Écrire les 6 migrations SQL dans `database/migrations/` (001 à 006)
4. Écrire le seed `database/seed/seed_demo.sql` (5 villes, 3 entreprises, 6 agences)
5. Vérifier que les migrations s'exécutent sur PostgreSQL local
6. Ouvrir une PR brouillon vers `dev`

**Critère de fin de journée** :
- [ ] Les 6 fichiers SQL sont valides syntaxiquement
- [ ] Le seed est chargé : `SELECT COUNT(*) FROM ville` = 5
- [ ] La branche `feature/database-booking` existe sur GitHub

**Demain (M2)** :
- `git checkout -b feature/backend-agencies origin/dev`
- Créer le projet serveur Java dans `server/` (listener UDP, pool de workers)
- PING fonctionnel avec le client de `network-demo/`

---

### M3 — Sécurité et intégration (moi)
**Dès maintenant** :
1. Vérifier que `feature/udp-security` est à jour avec `dev`
2. Lire `docs/integration/contrat-mobile-backend.md`
3. Commencer A02 : adapter `JsonProtocol.java` aux nouvelles actions (SEARCH_TRAJETS, SEARCH_DEPARTS, CREATE_BOOKING v2)
4. Ajouter les tests correspondants dans `protocol/src/test/`
5. Ouvrir une PR brouillon vers `dev` sur `feature/booking-protocol`

**Critère de fin de journée** :
- [ ] Le nouveau `JsonProtocol` compile
- [ ] Les tests existants (20+ scénarios) passent toujours
- [ ] Les nouveaux actions SEARCH_TRAJETS et SEARCH_DEPARTS sont validées

## Coordonner avant de commencer
- **M1 + M2** : valider ensemble le format de la réponse de SEARCH_TRAJETS (docs/integration/contrat-mobile-backend.md)
- **M2 + M3** : valider la table `request_results` et le test d'idempotence de B04
- **M3** : vérifier que `common/` est prêt à être partagé avec M1 (pas de dépendance BC)

## Commandes de vérification quotidiennes
```bash
# M3 - vérifier que tout le socle est intact
python scripts/verify_all.py

# M2 - vérifier les migrations
psql -U allgocm_app -d allgocm -f database/migrations/001_villes.sql
psql -U allgocm_app -d allgocm -f database/seed/seed_demo.sql

# M1 - vérifier le build Android
cd mobile && ./gradlew assembleDebug
```
