# AUDIT COMPLET — ÉTAT RÉEL DU PROJET ALL GO CM ET PLAN DE TRAVAIL PERSONNEL M3

**Auditeur** : Buffy (agent d'analyse)
**Date de l'audit** : 26 novembre 2026
**Identité auditée** : Keumeka Soking Wilfried Gullit — GitHub `wilfriedsoking1-commits`
**Dépôt** : `https://github.com/wilfriedsoking1-commits/ALL-GO-CM.git`
**Branche de travail de l'audit** : `freebuff/4ed072661efca0ab2e4248bd` (basée sur `main` = `8ac5207`)
**Mode** : lecture seule. Aucun commit, push, merge, reset, rebase, suppression ni modification de code de production. Seul fichier créé : ce rapport.

---

## 0. Méthode et limites de vérification

### Ce qui a été fait réellement

| Action | Moyen | Résultat |
|---|---|---|
| Lecture de l'arborescence locale | `find`, `git ls-tree` | Fait |
| Récupération des branches distantes | `git fetch` authentifié (via le connecteur GitHub) | Fait sur `main`, `dev`, `feature/udp-security`, `feature/android-mvp` |
| Test d'existence d'autres branches | `git fetch` ciblé | `feature/backend-agencies` et `feature/database-booking` : **inexistantes** |
| Inventaire de tous les commits récupérés | `git cat-file --batch-all-objects` | 13 commits au total |
| Extraction de la branche M3 hors dépôt | `git archive 96fe735 \| tar -x -C /tmp/feat` | Fait (aucune modification du dépôt) |
| Compilation et exécution de la démo UDP | JDK 17 (Temurin 17.0.21.1) + Python 3.12 | **PASS** |
| Exécution de la suite M3 complète | `python3 scripts/verify_all.py` | **PASS, exit 0** |
| Comptage des scénarios | sortie de `verify_all.py` | 17 + 21 + 12 + 20 + 6 = **76** scénarios Java, 6 tests de garde (comptage corrigé le 26 nov. ; voir I4) |

### Ce qui n'a PAS pu être vérifié — à ne pas confondre avec un échec

| Élément | Raison | Statut |
|---|---|---|
| Pull requests (dont la PR #1) | Dépôt **privé** : l'API GitHub renvoie 404 sans authentification, et `git ls-remote` échoue dans le shell (aucun identifiant disponible dans cet environnement) | **NON VÉRIFIABLE ICI** |
| Issues GitHub, assignations, tableau de projet | Même raison | **NON VÉRIFIABLE ICI** |
| Liste exhaustive des branches distantes | `ls-remote` bloqué ; seules les branches devinées ont été testées une par une | **PARTIEL** |
| Build Android (`./gradlew assembleDebug`) | Aucun SDK Android dans cet environnement, aucun droit root pour l'installer | **BLOCKED** |
| PostgreSQL, migrations, seed | Aucun code M2 livré, aucune base disponible | **NOT RUN** |
| Test téléphone réel → PC | Aucun téléphone, aucun serveur métier | **NOT RUN** |

> Conséquence méthodologique : **aucune conclusion de ce rapport ne s'appuie sur l'état d'une PR ou d'une issue**. Toutes les conclusions de code reposent sur des commits réellement récupérés et sur des tests réellement exécutés. Les éléments GitHub sont marqués « À CONFIRMER » avec la commande exacte pour les vérifier.

---

## 1. Résumé exécutif

1. **Le dépôt est presque vide sur ses branches principales.** `main` et `dev` sont au même commit `8ac5207` (« chore: initialize ALL GO CM project », 5 nov. 2026) : un kit de cadrage de 24 fichiers, 53 Ko, sans application Android, sans serveur et sans base.
2. **Tout le travail réel de M3 est sur une seule branche non fusionnée** : `feature/udp-security` (commit de tête `96fe735`, 18 nov. 2026) — **6 commits, 69 fichiers, +5352 lignes** : transport UDP borné, authentification/sessions/hachage, DTLS avec validation de certificat, codec JSON strict, garde-fou de secrets, scripts de vérification et 4 workflows CI.
3. **Ce socle M3 fonctionne réellement** : `scripts/verify_all.py` s'exécute ici avec succès (**exit 0**) — 21 scénarios de composants de sécurité, 12 scénarios DTLS, 20 scénarios JSON, 6 scénarios de flux sécurisé, plus 6 tests du garde-fou de secrets.
4. **M1 a livré une base Android réelle mais très partielle** : branche `feature/android-mvp`, **4 commits de Julie NGOBOGO** (20–22 nov.), projet Gradle + 2 écrans + données de démonstration en dur. **Aucun client réseau**, **aucune permission `INTERNET`**, **aucun module `common`/`protocol`** intégré.
5. **M2 n'a livré aucun code** : `server/` et `database/` ne contiennent que leur `README.md`. Les branches `feature/backend-agencies` et `feature/database-booking` **n'existent pas** sur le dépôt distant. Aucun commit d'auteur M2 n'existe dans l'historique récupéré.
6. **`dev` est vide de tout livrable** : les deux branches de travail (M1 et M3) partent directement du commit de cadrage `8ac5207`, pas de `dev`. L'intégration sera donc une fusion à trois têtes, pas un simple merge — c'est le **risque n°1 du projet**.
7. **Mon reste à faire M3 le plus important est A02** : le contrat JSON v2 « agences » est **partiel**. Le codec couvre 20 actions (dont `SEARCH_AGENCIES`, `GET_AGENCY`, `ADMIN_*_AGENCY`, `GET_BOOKING_RECEIPT`) mais **aucune** des actions du modèle agences/trajets/départs exigées par le backlog (`SEARCH_TRAJETS`, `SEARCH_DEPARTS`, `GET_DEPART`, `LIST_DEPARTS`, `ADMIN_CREATE_DEPART`, `ADMIN_UPDATE_DEPART`) ni `CREATE_BOOKING` v2 (`departureId` + `tarifId`).
8. **Je peux travailler immédiatement sans M1 ni M2** sur : A02 (contrat + tests), la partie préparation de S01 (serveur DTLS multi-pair), la partie autonome de S04 (CI), les tests de perte/doublon simulés sans booking réel, et la revue de sécurité de la branche M1.
9. **Je reste bloqué, par dépendance dure, sur** : S02 (tests réels de réservation), I01–I04, D03, la partie CI Android/PostgreSQL de S04, et la validation anti-dérive de A02.
10. **Première tâche recommandée** : **terminer A02** (contrat JSON v2 trajets/départs + `CREATE_BOOKING` v2 + tests), parce qu'elle est 100 % autonome, qu'elle débloque M1 (M01/M02 dépendent explicitement de A02), M2 (B03/B04) et moi-même (S02, I01).

---

## 2. Architecture et structure réelle du dépôt

### 2.1 Ce qui existe physiquement sur `main` / `dev` (`8ac5207`)

```text
ALL-GO-CM/
├── .env.example                       # placeholders (SERVER_BIND, DB_*, DB_PASSWORD=REPLACE_LOCALLY)
├── .gitignore                         # .env, *.pem, *.key, *.jks, build/, *.apk, .idea/
├── .github/
│   ├── pull_request_template.md       # 5 cases à cocher, dont « Contrat UDP mis à jour »
│   └── workflows/ci.yml               # job unique « udp-smoke » (javac + python test_smoke.py)
├── CONTRIBUTING.md                    # feature/* → PR vers dev → main ; commits feat:/fix:/docs:/test:/ci:
├── README.md                          # cadrage, répartition M1/M2/M3
├── common/README.md                    # « types à implémenter » — AUCUN code
├── database/README.md                  # « créer migrations/ et seed/ » — AUCUN SQL
├── docs/01..08                        # cahier des charges, planning, protocole v1, sécurité, architecture,
│                                      # démarrage GitHub, brief équipe, vérification du kit
├── mobile/README.md                    # « aucun projet Android compilable n'est encore fourni »
├── network-demo/
│   ├── README.md
│   ├── src/UdpServer.java              # PING/PONG texte, borne 1200 o, UUID validé, aucune auth
│   ├── src/UdpClient.java              # 3 tentatives 1s/2s/4s, socket connectée, corrélation UUID
│   └── test_smoke.py                   # test boîte noire du vrai serveur Java
└── server/README.md                    # « créer le projet Java » — AUCUN code
```

**Rôle réel de chaque partie sur `dev`** : uniquement du cadrage et une preuve réseau PING. Il n'y a **aucune** application métier, aucun serveur de réservation, aucune migration, aucun module partagé compilé.

### 2.2 Ce que la branche M3 `feature/udp-security` (`96fe735`) ajoute réellement

```text
common/          → socle partageable sans dépendance Android
  src/main/java/cm/allgo/network/UdpTransport.java        # transport UDP borné, reprises, corrélation
  src/main/java/cm/allgo/security/AccessPolicy.java       # rôles TRAVELER/AGENCY_MANAGER/PLATFORM_ADMIN
  src/main/java/cm/allgo/security/FixedWindowRateLimiter.java
  src/main/java/cm/allgo/security/LocationPolicy.java     # Haversine, validation coordonnées
  src/main/java/cm/allgo/security/LoginService.java       # login, quotas, verrouillage
  src/main/java/cm/allgo/security/PasswordHasher.java     # hachage (bibliothèque), sel géré
  src/main/java/cm/allgo/security/SessionStore.java       # sessions bornées, expiration, révocation
  src/test/java/cm/allgo/NetworkSecurityTests.java
  src/test/java/cm/allgo/SecurityComponentsTests.java
  scripts/test.sh / test.ps1

protocol/        → contrat JSON exécutable
  src/main/java/cm/allgo/protocol/JsonProtocol.java       # codec strict, 20 actions, 13 codes d'erreur
  src/test/java/cm/allgo/protocol/ProtocolTests.java      # 20 scénarios
  src/test/java/cm/allgo/dtls/SecureJsonFlowTests.java    # 6 scénarios DTLS→JSON→session
  request-examples.json, dependency.lock.json, scripts/test.py

dtls/            → canal chiffré
  src/main/java/cm/allgo/dtls/DtlsChannels.java           # canal DTLS, acceptOnce, exchange avec reprise
  src/main/java/cm/allgo/dtls/DtlsDemo.java               # CLI client/serveur de démonstration
  src/main/java/cm/allgo/dtls/ServerCertificateVerifier.java  # PKIX + identité DNS + serverAuth
  src/test/java/cm/allgo/dtls/DtlsIntegrationTests.java   # 12 scénarios
  src/test/java/cm/allgo/dtls/LabIdentityTool.java

scripts/         → vérification et garde-fous
  security_guard.py          # détection de secrets/chemins sensibles via git ls-files
  test_security_guard.py     # 6 tests négatifs du garde-fou
  verify_all.py              # une commande : guard + socle + DTLS + JSON

.github/workflows/ → ci.yml, dtls.yml, network-security.yml, security-preflight.yml (matrice Linux+Windows)

docs/09..17 + docs/architecture/ + docs/integration/ + docs/git/ + docs/planning/ + docs/product/
  → 34 documents : intégration Android, extension agences, rapport réseau/sécurité,
    auth/sessions, réception sécurité, DTLS, validation Windows, contrat exécutable,
    bilan autonome, architecture cible, modèle de données, guides Git M1/M2/M3,
    contrat mobile-backend v2, plan de tests, backlog MVP, dépendances, répartition,
    MVP agences, parcours utilisateur
```

### 2.3 Architecture cible (telle que documentée, non encore assemblée)

```text
Android Java/XML (M1)  →  UDP + JSON (M3)  →  [DTLS 1.2] (M3)  →  Serveur Java (M2)  →  PostgreSQL (M2)
     mobile/                  protocol/            dtls/                server/              database/
                                  ↑
                                common/  (contrat, sécurité, transport — partagé, sans code Android)
```

- Le téléphone ne parle **jamais** à PostgreSQL : seule la chaîne serveur utilise le protocole PostgreSQL sur TCP.
- L'identité vient **toujours** de la session serveur, jamais du JSON (`AccessPolicy.Principal` construit côté serveur).
- `network-demo/` reste une démonstration PING volontairement non sécurisée, séparée du contrat métier.

### 2.4 Fichiers obsolètes, doublons et incohérences détectés

| # | Constat | Gravité | Détail |
|---|---|---|---|
| I1 | **Nom de compte incohérent dans la documentation** | Moyenne | `README.md` et `docs/06-demarrage-github.md` écrivent `wilfriedsking1-commits` ; le dépôt réel est `wilfriedsoking1-commits`. Toute commande copiée depuis ces docs échoue. |
| I2 | **`docs/06-demarrage-github.md` est périmé** | Faible | Il affirme « aucun dépôt distant n'est encore créé » alors que le dépôt existe et a 4 branches. |
| I3 | **`mobile/README.md` sur `main` est faux depuis le 20 nov.** | Faible | Il dit « aucun projet Android compilable n'est fourni », alors que `feature/android-mvp` en contient un. La branche M1 a d'ailleurs son propre README mis à jour. |
| I4 | **Erreur de comptage dans la première version de cet audit** | Faible | **CORRIGÉ le 26 novembre.** Le « 76 » affiché par `verify_all.py` était exact ; c'est cet audit qui annonçait à tort 59 scénarios, faute d'avoir attribué les bons nombres aux bonnes suites. Répartition réelle mesurée : `NetworkSecurityTests` 17, `SecurityComponentsTests` 21, `DtlsIntegrationTests` 12, `ProtocolTests` 20, `SecureJsonFlowTests` 6, soit **76**. Depuis A02 : 17 + 21 + 12 + 39 + 8 = **97**. Le total est désormais **calculé** par `verify_all.py` à partir des lignes `ALL PASS: N …`, avec refus de compter une suite deux fois. |
| I5 | **Ambiguïté `requestId` dans le contrat v2** | **Élevée** | `docs/integration/contrat-mobile-backend.md` demande `requestId` **dans le payload** de `CREATE_BOOKING`, alors que l'enveloppe du protocole v1 porte déjà `requestId`. Deux sources de vérité pour la même clé d'idempotence = risque de divergence M1/M2. À trancher par M3 (A02). |
| I6 | **`base64url` de 43 caractères non cohérent avec `v1`** | Moyenne | Le contrat v2 impose un `sessionToken` à 43 caractères ; `docs/16` dit que seul `SessionStore` prouve l'existence du jeton. Vérifier que la longueur est validée au parsing et non supposée. |
| I7 | **`common/README.md` et `server/README.md` restent des placeholders** sur `main`, alors que `common/` est rempli sur la branche M3 | Moyenne | Un lecteur de `dev` croit que `common/` est vide ; les consommateurs M1/M2 risquent de réimplémenter le transport. |
| I8 | **Deux README M1 divergents** | Faible | `mobile/README.md` du cadrage vs celui de `feature/android-mvp` (minSdk 24, package `cm.allgo`, `gradlew.bat assembleDebug`). |
| I9 | **Aucune protection de branche possible** (noté par M3 lui-même dans `docs/17`) | Moyenne | L'offre GitHub du dépôt privé ne permet pas les règles ; la discipline reste déclarative. Ce n'est pas un bug de code, mais un risque de processus à assumer explicitement. |

---

## 3. État Git et GitHub

### 3.1 État local vérifié

| Élément | Valeur réelle |
|---|---|
| Branche courante | `freebuff/4ed072661efca0ab2e4248bd` |
| Commit de base | `8ac5207` — « chore: initialize ALL GO CM project » |
| Arbre de travail | **propre** (`nothing to commit, working tree clean`) |
| Modifications non enregistrées | **aucune** |
| Conflits en cours | **aucun** |
| Taille du projet (hors `.git`) | 53 Ko |

### 3.2 Branches distantes — état vérifié une par une

| Branche | Existe ? | Commit de tête | Contenu réel |
|---|---|---|---|
| `main` | **Oui** | `8ac5207` | Kit de cadrage seul |
| `dev` | **Oui** | `8ac5207` | **Identique à `main`** — aucun livrable fusionné |
| `feature/udp-security` | **Oui** | `96fe735` | 6 commits M3, 69 fichiers, +5352 lignes |
| `feature/android-mvp` | **Oui** | `75f2284` | 4 commits M1, 43 fichiers, +1022 lignes |
| `feature/backend-agencies` | **Non** | — | `fatal: couldn't find remote ref` |
| `feature/database-booking` | **Non** | — | `fatal: couldn't find remote ref` |
| `feature/booking-protocol`, `feature/integration-mvp` | **Non testées** | — | Mentionnées par la doc M3 mais non vérifiables sans `ls-remote` |

**Synchronisation** : `main` = `dev` = `8ac5207`. Les deux branches de travail divergent directement du cadrage.

### 3.3 Divergence mesurée

```text
8ac5207 (cadrage) ──┬── 6ba94ba → 0400f06 → 191ef28 → 75f2284   [feature/android-mvp, M1]
                    └── 0b43faf → aee2fa0 → dbaae98 → 880b0bc → 13bc376 → 96fe735  [feature/udp-security, M3]
```

`merge-base(dev, feature/udp-security)` = `8ac5207` ; `dev` a **0** commit d'avance, `feature/udp-security` **6**.
`merge-base(feature/android-mvp, feature/udp-security)` = `8ac5207` : **les deux branches n'ont aucun ancêtre commun postérieur au cadrage**. Aucune des deux n'a jamais mergé l'autre.

### 3.4 Historique complet des commits récupérés (13 commits)

| Commit | Auteur | Date | Sujet | Branche |
|---|---|---|---|---|
| `8ac5207` | Wilfried Soking | 2026-11-05 | chore: initialize ALL GO CM project | main, dev |
| `0b43faf` | Wilfried Soking | 2026-11-10 | feat: add bounded UDP transport, access policies and integration tests | udp-security |
| `aee2fa0` | Wilfried Soking | 2026-11-10 | feat: add password hashing, bounded sessions, login guards and location validation | udp-security |
| `dbaae98` | Wilfried Soking | 2026-11-10 | feat: add certificate-validated DTLS proof and encrypted UDP tests | udp-security |
| `880b0bc` | Wilfried Soking | 2026-11-10 | docs: record successful Windows DTLS validation | udp-security |
| `13bc376` | Wilfried Soking | 2026-11-10 | feat: add strict JSON contract, secure flow tests and cross-platform security preflight | udp-security |
| `96fe735` | Wilfried Soking | 2026-11-18 | docs: add MVP agencies restructure, integration contracts and collaborative git guides | udp-security (tête) |
| `6ba94ba` | Julie NGOBOGO | 2026-11-20 | feat(mobile): initialize Android project | android-mvp |
| `0400f06` | Julie NGOBOGO | 2026-11-20 | docs(mobile): add Android build instructions | android-mvp |
| `191ef28` | Julie NGOBOGO | 2026-11-21 | feat(mobile): add search screen and navigation | android-mvp |
| `75f2284` | Julie NGOBOGO | 2026-11-22 | feat(mobile): add demo offers model and data | android-mvp (tête) |
| `815a38b` | Freebuff | 2026-11-26 | Initial cloud project | infrastructure de cet audit |
| `2cf7694` | Freebuff | 2026-11-26 | snapshot technique | infrastructure de cet audit |

### 3.5 Pull requests, issues, tableau — état

| Élément | Statut | Preuve / limite |
|---|---|---|
| PR #1 (mentionnée dans la demande) | **NON VÉRIFIABLE ICI** | Dépôt privé, API 404, `ls-remote` sans identifiants. La branche `feature/udp-security` existe bien ; sa PR est décrite comme **brouillon** dans `docs/17`. |
| PR M1 → dev | **NON VÉRIFIABLE ICI** | Branche `feature/android-mvp` existe. La doc M3 (`PLAN-ACTION-IMMEDIAT`) prescrit une PR brouillon ; non prouvable sans accès. |
| Issues C01–Q01 / A01–D04 | **NON VÉRIFIABLE ICI** | `docs/06` prescrit leur création depuis le tableau de planning ; aucune preuve accessible. |
| Commits non fusionnés | **10 commits** (6 M3 + 4 M1) absents de `dev` | Prouvé par `merge-base` et `git log dev` |
| Modifications locales perdues | **Aucune** | `git status` propre |

**Commande exacte pour lever ces trois incertitudes (à exécuter par toi, sur ton PC) :**

```bash
gh auth status
gh pr list --repo wilfriedsoking1-commits/ALL-GO-CM --state all
gh issue list --repo wilfriedsoking1-commits/ALL-GO-CM --state all --limit 100
git ls-remote --heads origin
```

---

## 4. État des contributions de M1, M2 et M3

### 4.1 M3 — Sécurité, réseau, protocole, intégration, coordination (moi)

**Identité Git vérifiée**

| Champ | Valeur |
|---|---|
| Nom d'auteur | `Wilfried Soking` |
| E-mail d'auteur | `w*******1@gmail.com` (non exposé intégralement) |
| Committer | identique à l'auteur sur les 7 commits |
| Identifiant GitHub | `wilfriedsoking1-commits` — propriétaire du dépôt distant |
| Correspondance avec « Keumeka Soking Wilfried Gullit » | **Cohérente** : nom d'auteur + propriétaire du dépôt + initiales `WS` |
| Autres identités attribuables à M3 | **aucune** (pas de doublon d'e-mail, pas de `noreply`, pas de variante orthographique) |
| Incertitude résiduelle | Nulle sur les commits. Le lien « Keumeka Soking Wilfried Gullit » ↔ `wilfriedsoking1-commits` n'est prouvable que par ta connexion GitHub. |

**Attribution** : 7 commits sur 13 (dont `8ac5207` = cadrage initial, également de moi). Aucun commit de M2, aucun commit ambigu.

### 4.2 M1 — Application Android

| Champ | Valeur |
|---|---|
| Auteure | `Julie NGOBOGO` <j***e824@gmail.com> |
| Commits | 4 (`6ba94ba`, `0400f06`, `191ef28`, `75f2284`) |
| Branche | `feature/android-mvp`, tête `75f2284` |
| Base | `8ac5207` — **n'a jamais mergé `feature/udp-security`** |

**Contenu réel livré**
- Projet Gradle Kotlin DSL complet : `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, wrapper `gradle-wrapper.jar` + `gradlew`/`gradlew.bat`, `libs.versions.toml`, `gradle.properties`.
- `AndroidManifest.xml` : `MainActivity` (LAUNCHER) + `SearchActivity` (`exported=false`).
- `MainActivity.java` : edge-to-edge, bouton ouvrant `SearchActivity`.
- `SearchActivity.java` : **affiche la mise en page, ne fait aucune recherche, aucun appel réseau** (aucun `setOnClickListener`).
- `data/DemoOffers.java` : 3 offres codées en dur (« Agence Démo Express/Confort/Voyages »).
- `model/Offer.java`, 2 layouts XML, ressources de thème et d'icône.
- `mobile/README.md` : instructions Android Studio, minSdk 24, package `cm.allgo`.

**Ce qui manque côté M1 (constaté dans le code, pas supposé)**
- **Aucune permission `INTERNET`** ni `ACCESS_COARSE_LOCATION` dans le manifeste → le client réseau est **techniquement impossible** en l'état.
- `settings.gradle.kts` n'inclut que `:app` → **`common/` et `protocol/` ne sont pas des modules du projet**.
- **Aucun client UDP/DTLS**, aucun `ExecutorService`, aucun appel à `JsonProtocol`.
- `SearchActivity` n'est pas reliée aux données de démonstration (le `DemoOffers` existe mais n'est pas consommé par l'écran).

### 4.3 M2 — Serveur Java et PostgreSQL

| Champ | Valeur |
|---|---|
| Commits | **0** |
| Branches | `feature/backend-agencies` : **inexistante** ; `feature/database-booking` : **inexistante** |
| Contenu de `server/` | `README.md` seulement |
| Contenu de `database/` | `README.md` seulement |

**Conclusion sans ambiguïté : M2 n'a rien livré de vérifiable.** A01, A03, B01–B07 sont **NON COMMENCÉS**.

### 4.4 Tableau de synthèse des contributions

| Membre | Commits | Fichiers | Branche | Fusionné dans `dev` ? | État réel |
|---|---|---|---|---|---|
| M1 (Julie) | 4 | 43 | `feature/android-mvp` | Non | Base Android + 2 écrans vides, données fictives, **sans réseau** |
| M2 | 0 | 0 | — | — | **Rien** |
| M3 (moi) | 7 (dont cadrage) | 69 sur la branche | `feature/udp-security` | Non | Socle réseau/sécurité/contrat **testé et fonctionnel**, non intégré |

---

## 5. État fonctionnel par domaine

| # | Domaine | État | Preuves | Ce qui manque |
|---|---|---|---|---|
| 1 | Application Android (M1) | **PARTIEL / 20 %** | `feature/android-mvp` : Gradle, 2 activités, 1 écran de recherche statique, 3 offres fictives | Réseau, permissions, écrans réservation/historique/admin, wiring UI, build vérifié |
| 2 | Backend Java (M2) | **NON COMMENCÉ / 0 %** | `server/README.md` seul | Tout : projet, listener UDP, dispatch, services, handlers |
| 3 | PostgreSQL et migrations (M2) | **NON COMMENCÉ / 0 %** | `database/README.md` seul ; modèle seulement **documenté** | 6 migrations, seed, contraintes, transactions |
| 4 | Sécurité et réseau (M3) | **TERMINÉ pour le socle autonome / ~85 %** | `verify_all.py` **PASS** : 21 + 12 + 20 + 6 scénarios, 6 tests garde-fou | Multi-pair DTLS (S01), intégration réelle, tests de réservation |
| 5 | Contrats d'échange et intégration | **PARTIEL / ~55 %** | `JsonProtocol` 20 actions, contrat v1 figé et testé ; contrat v2 agences **rédigé** | Actions v2 trajets/départs absentes du codec ; ambiguïté `requestId` |
| 6 | Parcours utilisateur complet | **NON COMMENCÉ / 0 %** | Aucune brique serveur | Tout le parcours Yaoundé → Douala |

---

## 6. Inventaire complet des tâches M3

### 6.1 Sources d'attribution utilisées

| Source | Ce qu'elle prouve |
|---|---|
| `docs/planning/repartition-equipe.md` (v2.0, 18 nov.) | « **M3** — Responsable du module : `common/`, `protocol/`, `dtls/`, `scripts/` » ; liste A02, S01–S04, I01–I04, D03–D04 |
| `docs/planning/backlog-mvp.md` (v2.0) | Pour chaque tâche : `Responsable : M3`, priorité P0/P1, dépendances, livrable, critère, estimation, statut |
| `docs/planning/dependances.md` | Chemin critique et blocages |
| `docs/17-bilan-autonome-et-passage-equipe.md` | Ce qui est fait, ce qui reste avec M1 et M2 |
| `GUIDE-M3-SECURITE-INTEGRATION.md` | « Ce que tu fais SANS attendre M1 ou M2 » |
| `docs/planning/PLAN-ACTION-IMMEDIAT.md` | Action du jour pour M3 : « Commencer A02 » |
| Commits + code de `feature/udp-security` | Preuve d'exécution réelle |
| `docs/16`, `docs/14`, `docs/15` | Preuves de validation déjà consignées |

> Ces six sources convergent : **aucune tâche M3 n'est attribuée par simple supposition**. Les tâches héritées du cadrage v1 (C01, C02, N01, S01–S04, Q01) ont été remplacées par la nomenclature v2 (A02, S01–S04, I01–I04, D03–D04), avec table de correspondance dans le backlog.

### 6.2 Anciennes tâches du cadrage v1 → statut réel

| Ancien ID | Libellé v1 | Correspondance v2 | Statut réel |
|---|---|---|---|
| C01 | Dépôt, règles de contribution, issues, tableau | — | **PARTIEL** : dépôt + `CONTRIBUTING.md` + template PR + 4 workflows = fait ; **issues/tableau non vérifiables** |
| C02 | Figer contrat JSON et codes d'erreur | **A02** | **PARTIEL** : v1 figé et testé ; extension agences non faite |
| N01 | Client UDP au contrat, délais, corrélation | `common/UdpTransport` + M03 | **TERMINÉ côté M3** (transport générique testé) ; **M03 côté Android non commencé** (M1) |
| S01 | Essai DTLS Android/Java, certificat, mauvais certificat | S01 (multi-pair) | **TERMINÉ en Java loopback** (12 scénarios, docs/15 Windows) ; **Android non testé** |
| S02 | Tests accès d'autrui, rôle falsifié, session expirée, JSON/taille invalides | S03 + S02 | **TERMINÉ pour le socle** : accès d'autrui, rôle falsifié, session expirée, JSON invalide, taille — tous couverts et PASS |
| S03 | Pertes, doublons, réordonnancement, concurrence dernière place | **S02 / I03** | **PARTIEL** : perte/corrélation testées sur transport et DTLS ; **doublon et concurrence sur réservation impossible sans B04/B05** |
| S04 | CI Java, revue dépendances/secrets, procédure de lancement | S04 + S03 | **PARTIEL** : 4 workflows + `security_guard.py` (6 tests PASS) faits ; **job Gradle + job PostgreSQL absents** |
| Q01 | Test APK + serveur réels, corrections, rapport, soutenance | I01–I04, D03 | **NON COMMENCÉ** (dépend de M1 et M2) |

### 6.3 Fiche détaillée de chaque tâche M3 v2

#### A02 — Adapter le contrat JSON v1 au modèle agences
| Élément | Contenu |
|---|---|
| **Description** | Étendre `JsonProtocol` aux actions du modèle agences : `SEARCH_TRAJETS`, `SEARCH_DEPARTS`, `GET_DEPART`, `LIST_DEPARTS`, `CREATE_BOOKING` v2, `ADMIN_CREATE_DEPART`, `ADMIN_UPDATE_DEPART` ; tous payloads validés, bornes 1200 octets, 20+ scénarios |
| **Attribution** | `backlog-mvp.md` §A02 « Responsable : M3, P0 » ; `repartition-equipe.md` §M3 ; `PLAN-ACTION-IMMEDIAT.md` §M3 point 3 |
| **État** | **PARTIEL — 55 %**. Enum réel : 20 actions, dont `SEARCH_AGENCIES`, `GET_AGENCY`, `GET_BOOKING_RECEIPT`, `ADMIN_CREATE_AGENCY`, `ADMIN_UPDATE_AGENCY`, `ADMIN_ASSIGN_MANAGER`. **Aucune** des 7 actions trajets/départs ; `CREATE_BOOKING` accepte encore `offerId` seul |
| **Preuves** | `protocol/.../JsonProtocol.java` (l.11-18 enum), 20 scénarios JSON PASS, `docs/integration/contrat-mobile-backend.md` (contrat v2 rédigé), `docs/16` (table payloads) |
| **Travail restant** | 1) Ajouter 6 actions + `CREATE_BOOKING` v2 au modèle strict ; 2) valider `time` HH:mm:ss ; 3) trancher l'ambiguïté `requestId` payload/enveloppe (I5) ; 4) 20+ scénarios round-trip ; 5) mettre à jour `request-examples.json`, `docs/16`, `docs/03` |
| **Dépendances** | Aucune dépendance de code. A01 (migrations M2) **non livré** → coder sur `docs/architecture/modele-donnees.md` et **faire confirmer les noms de champs par M2** |
| **Autonomie** | **Oui, totalement** — c'est la tâche autonome prioritaire |
| **Validation** | `python3 protocol/scripts/test.py` PASS avec ≥ 40 scénarios ; chaque nouvel exemple de `request-examples.json` accepté ; 1 payload volontairement > 1200 o rejeté ; revue croisée M1+M2 |

#### S01 — Adapter DTLS pour le serveur multi-pair
| Élément | Contenu |
|---|---|
| **Description** | `DtlsServer` multi-pair : démultiplexage par pair (IP+port), max **32 canaux**, expiration après **10 min** d'inactivité, cookie DTLS vérifié **avant** allocation d'état, file sérialisée par canal ; test 2 clients simultanés |
| **Attribution** | `backlog-mvp.md` §S01 « Responsable : M3, P0, dépendance B06 » ; `GUIDE-M3` §« Le serveur multi-pair DTLS (S01) » ; `docs/14` §« M2 : serveur multi-client à construire » |
| **État** | **NON COMMENCÉ**. `DtlsChannels` implémente un canal **mono-client** (`acceptOnce`), ce que `docs/14` assumait explicitement |
| **Preuves** | `dtls/.../DtlsChannels.java` ; 12 scénarios DTLS PASS ; `docs/15` (validation Windows mono-client) |
| **Travail restant** | 1) Étude de faisabilité : BC DTLS ne démultiplexe pas nativement un `DatagramSocket` partagé → concevoir une couche de démultiplexage ; 2) `DtlsServer` avec bornes/expiration/file par canal ; 3) tests 2 clients + canal inactif fermé |
| **Dépendances** | Le **module** DTLS est à moi ; l'**intégration** dépend de B06 (M2, non commencé) |
| **Autonomie** | **Oui pour la conception + implémentation + test loopback**, sans M2. C'est une préparation, pas la livraison finale |
| **Validation** | `python3 dtls/scripts/test.py` PASS avec 12 scénarios existants **+** nouveaux ; test 2 clients simultanés PASS ; `CLAUDE`-style revue : aucun thread non borné par datagramme |

#### S02 — Tests d'intégration réseau
| Élément | Contenu |
|---|---|
| **Description** | Dans `protocol/` : `CREATE_BOOKING` sous perte, rejeu, dernière place concurrente, annulation idempotente, réservation d'autrui, session expirée. 12+ scénarios |
| **Attribution** | `backlog-mvp.md` §S02 « Responsable : M3, P0, dépendances A02 + B04 » |
| **État** | **PARTIEL — préparation 40 %**. 6 scénarios de flux sécurisé existent (DTLS→JSON→login→session→accès autorisé/refusé→logout→session révoquée) mais **contre des services en mémoire, pas une réservation réelle** |
| **Preuves** | `protocol/src/test/java/cm/allgo/dtls/SecureJsonFlowTests.java` ; 6 scénarios PASS |
| **Travail restant** | Harnais proxy local (suppression/duplication/réordonnancement de datagrammes) — **faisable seul** ; puis les assertions métier (1 réservation, `NO_CAPACITY`, 1 place restituée) — **impossible sans B04/B05/B06** |
| **Dépendances** | **B04** (réservation transactionnelle) et **B05** (annulation) — M2, non commencés |
| **Autonomie** | **Partielle** : le harnais oui, les critères d'acceptation non |
| **Validation** | 12+ scénarios PASS dont : perte 1re réponse = 1 réservation ; doublon = 1 réservation ; 2 clients dernière place = 1 succès + 1 `NO_CAPACITY` ; 2 annulations = 1 place |

#### S03 — Revue de sécurité et contrôle des secrets
| Élément | Contenu |
|---|---|
| **Description** | `security_guard.py` détecte les fichiers à risque ; revue de chaque PR avant fusion ; aucun secret en logs ; `.gitignore` à jour |
| **Attribution** | `backlog-mvp.md` §S03 « Responsable : M3, P0, statut EN CONTINU » |
| **État** | **PARTIEL — outillage TERMINÉ, revues impossibles faute de PR fusionnables** |
| **Preuves** | `scripts/security_guard.py` + 6 tests négatifs **PASS** ; `.gitignore` couvre `.env`, `*.pem`, `*.key`, `*.jks`, `*.apk` ; `dtls/dependencies.lock.json`, `protocol/dependency.lock.json` |
| **Travail restant** | 1) Appliquer la revue à la branche M1 (**déjà réalisée dans cet audit**, voir §13) ; 2) rejouer le garde-fou après chaque fusion ; 3) vérifier qu'aucun jeton/mot de passe n'apparaît dans les logs des nouveaux modules |
| **Dépendances** | Aucune |
| **Autonomie** | **Oui** |
| **Validation** | `python3 scripts/security_guard.py` exit 0 sur `dev` après chaque fusion ; checklist `GUIDE-M3` §Revue des PR complétée |

#### S04 — CI et workflow d'intégration
| Élément | Contenu |
|---|---|
| **Description** | `mvp-ci.yml` : compilation Gradle mobile, tests `protocol`, tests `server` (PostgreSQL testcontainers), tests `dtls` |
| **Attribution** | `backlog-mvp.md` §S04 « Responsable : M3, P0, dépendance M01 » |
| **État** | **PARTIEL — 50 %**. 4 workflows existent : `ci.yml` (udp-smoke), `dtls.yml`, `network-security.yml`, `security-preflight.yml` (matrice Ubuntu + Windows, `timeout-minutes: 10`). **Manquent** : job Gradle Android, job serveur Java, job PostgreSQL |
| **Preuves** | `.github/workflows/*.yml` sur `96fe735` ; `verify_all.py` PASS localement |
| **Travail restant** | 1) Ajouter le job `protocol` (absent des workflows actuels !) ; 2) job Android conditionnel `if: hashFiles('mobile/gradlew') != ''` ; 3) job PostgreSQL/testcontainers |
| **Dépendances** | Job Android : M01 doit être **fusionné dans `dev`** ; job PostgreSQL : B01/B02 |
| **Autonomie** | **Oui pour les jobs `protocol` et la structure conditionnelle** ; non pour les jobs dont le code n'existe pas |
| **Validation** | CI verte sur `dev` ; les 4 jobs existants + 3 nouveaux visibles comme contrôles requis |

#### I01–I04, D03, D04 — Intégration finale, rapport, guide
| ID | Description | Attribution | État | Dépendance bloquante |
|---|---|---|---|---|
| **I01** | Parcours téléphone → serveur en UDP clair : PING < 2 s, recherche, réservation, historique, annulation | `backlog` « M3 (coordination M1+M2) », P0 | **NON COMMENCÉ** | M03 (M1) + B01/B03/B04 (M2) |
| **I02** | Même parcours sous DTLS, identifiants non lisibles en capture | idem | **NON COMMENCÉ** | I01 + S01 |
| **I03** | Perte, doublons, concurrence : harnais de rejeu | `backlog` « M3 », P0 | **NON COMMENCÉ** (harnais non écrit) | I01 |
| **I04** | `scripts/demo_final.py` : parcours complet de bout en bout | idem | **NON COMMENCÉ** | I02 + I03 |
| **D03** | Rapport final avec date/commit/environnement/procédure/attendu/observé/preuve | idem | **NON COMMENCÉ** | I04 |
| **D04** | `docs/integration/limites-et-evolutions.md` : limites UDP/DTLS, évolutions v2 | « M3 », P1 | **NON COMMENCÉ** — mais **rédigeable à 80 % dès maintenant** : les limites sont déjà connues et documentées dans `docs/14`, `docs/15`, `docs/17` | I04 pour la version finale |

---

## 7. Contributions M3 déjà TERMINÉES et preuves

Chaque ligne ci-dessous a été **exécutée**, pas seulement lue.

| # | Livrable | Commit | Preuve d'exécution réelle | Verdict |
|---|---|---|---|---|
| T1 | Transport UDP borné, reprises 1s/2s/4s, corrélation, socket connectée, limite 1200 o | `0b43faf` | `common/scripts/test.sh` → **ALL PASS: 21 security component scenarios** | **TERMINÉ** |
| T2 | `AccessPolicy` : rôles TRAVELER/AGENCY_MANAGER/PLATFORM_ADMIN, contrôle propriétaire, refus d'accès d'autrui | `0b43faf` | Scénarios d'autorisation PASS ; extrait de code vérifié : `Principal` exige user+role, manager exige `agencyId` | **TERMINÉ** |
| T3 | `LocationPolicy` : Haversine + validation de coordonnées appairées et bornées | `aee2fa0` | « PASS coordinates finite paired and ranged » | **TERMINÉ** |
| T4 | `PasswordHasher` + `SessionStore` (sessions bornées, expiration, révocation) + `LoginService` (quotas, verrouillage) | `aee2fa0` | « PASS login concurrency bounds expensive work to two requests » + 6 scénarios de flux sécurisé | **TERMINÉ** |
| T5 | `FixedWindowRateLimiter` borné | `aee2fa0` | Scénarios de sécurité PASS | **TERMINÉ** |
| T6 | DTLS 1.2 avec validation **PKIX + identité DNS + serverAuth**, refus mauvaise CA / mauvais DNS / expiré / pas-encore-valide / sans serverAuth | `dbaae98` | **ALL PASS: 12 DTLS scenarios** (rejoué dans cet audit) | **TERMINÉ** |
| T7 | Rejet d'un enregistrement altéré et d'un rejeu DTLS ; refus du repli en UDP clair ; fermeture annulant une réception | `dbaae98` | « tampered … cannot deliver modified plaintext », « replayed … delivered only once », « plain UDP rejected, no handshake and no fallback » | **TERMINÉ** |
| T8 | Preuve utilisateur Windows documentée (chemin, commande, sortie, commit) | `880b0bc` | `docs/15-validation-windows.md` — consigne honnêtement « loopback, mono-client » | **TERMINÉ** (portée limitée assumée) |
| T9 | Codec JSON strict : UTF-8, 1200 o, champs dupliqués refusés, `v=1` entier, UUID canonique minuscule, profondeur/noms/chaînes/tableaux/objets bornés, `toString` expurgé | `13bc376` | **ALL PASS: 20 JSON protocol scenarios** | **TERMINÉ (v1)** |
| T10 | Refus du rôle injecté et des champs non prévus ; le parsing n'accorde aucune autorité | `13bc376` | « PASS role injection and extra payload rejected », « private actions require token but parsing never grants authority » | **TERMINÉ** |
| T11 | Test d'assemblage DTLS → JSON → login → session → accès autorisé/refusé → logout → session révoquée | `13bc376` | **ALL PASS: 6 secure JSON flow scenarios** | **TERMINÉ** |
| T12 | `security_guard.py` + 6 tests négatifs (`.env` forcé, clé privée forcée, signature de jeton, en-tête privé, règle d'ignore manquante, dépôt propre) | `13bc376` | **Ran 6 tests … OK** | **TERMINÉ** |
| T13 | `verify_all.py` : une commande reproductible | `13bc376` | **exit 0** ; ligne finale « 76 Java scenarios and 6 guard tests » (voir I4) | **TERMINÉ** |
| T14 | 4 workflows CI dont matrice Linux+Windows | `13bc376` | Lecture des 4 fichiers ; `permissions: contents: read` partout ; `timeout-minutes` sur 3/4 | **TERMINÉ (partiel sur le périmètre)** |
| T15 | Documentation : 34 documents (09–17, architecture, intégration, Git, planning, produit) | `96fe735` | `git ls-tree` | **TERMINÉ** |
| T16 | Cadrage initial : README, CONTRIBUTING, template PR, `.env.example`, `.gitignore`, démo PING + smoke test + CI | `8ac5207` | Compilation + smoke test + client **PASS** dans cet audit (JDK 17) | **TERMINÉ** |

**Ce qui n'est PAS terminé malgré les apparences** : A02 (v2), S01 (multi-pair), S02 (réservation réelle), S04 (Gradle/PostgreSQL), I01–I04, D03, D04. Une branche qui contient beaucoup de code n'est pas une branche qui a rempli tous ses critères.

---

## 8. Tâches M3 partiellement terminées

| Tâche | Ce qui est fait | Ce qui manque précisément | % estimé |
|---|---|---|---|
| **A02** | Contrat v1 figé + 20 actions + codec strict + 20 scénarios ; contrat v2 **rédigé** (`contrat-mobile-backend.md`) ; actions agences (`SEARCH_AGENCIES`, `GET_AGENCY`, `ADMIN_*_AGENCY`, `ADMIN_ASSIGN_MANAGER`, `GET_BOOKING_RECEIPT`) | 7 actions trajets/départs ; `CREATE_BOOKING` v2 (`departureId`+`tarifId`) ; validation `time` ; arbitrage `requestId` ; 20+ scénarios ; mise à jour `request-examples.json`/`docs/16`/`docs/03` | **55 %** |
| **S02** | 6 scénarios de flux sécurisé sur services en mémoire | Harnais proxy perte/duplication ; assertions métier réelles | **40 %** de la préparation |
| **S04** | 4 workflows (udp, dtls, network-security, security-preflight) | Job `protocol` (curieusement absent), job Gradle, job PostgreSQL, `mvp-ci.yml` | **50 %** |
| **S03** | Outillage de garde-fou + tests | Application aux PR réelles (aucune PR fusionnable) | **70 %** |
| **S01** | Canal DTLS mono-client validé (12 scénarios) | Serveur multi-pair (32 canaux, cookie, expiration, file par canal) | **25 %** |
| **D04** | Limites déjà documentées dans `docs/14`, `docs/15`, `docs/17` | Document consolidé `limites-et-evolutions.md` | **60 %** de matière disponible |
| **C01** | Dépôt + `CONTRIBUTING.md` + template + workflows + guides Git | Création/vérification des issues et du tableau | **À CONFIRMER** |

---

## 9. Tâches M3 NON COMMENCÉES

| ID | Tâche | Pourquoi non commencée |
|---|---|---|
| **S01 (cœur)** | `DtlsServer` multi-pair | Nécessite une étude de démultiplexage BC DTLS ; annoncée bloquée sur B06 dans le backlog |
| **I01** | Parcours téléphone → serveur UDP clair | Aucun serveur (M2), aucun client Android (M1) |
| **I02** | Parcours DTLS | Dépend de I01 et S01 |
| **I03** | Harnais perte/doublon/concurrence | Dépend de I01 ; harnais non écrit |
| **I04** | `scripts/demo_final.py` | Dépend de I02 et I03 |
| **D03** | Rapport final + démonstration | Dépend de I04 |
| **D04** | Guide d'exploitation et limites | Dépend de I04 (version finale) |

---

## 10. Tâches bloquées par M1 ou M2 — avec le livrable exact attendu

| Tâche M3 | Bloquée par | Livrable précis attendu | Ce que je pourrai faire dès réception |
|---|---|---|---|
| **S02** (critères métier) | **M2 — B04 + B05** | Réservation transactionnelle avec `UNIQUE(user_id, request_id)`, décrément atomique `remaining_seats > 0`, annulation conditionnelle `CONFIRMED → CANCELLED` restituant **une seule** place | Brancher mes 12+ scénarios sur le vrai handler, exécuter perte/doublon/dernière place, publier les preuves |
| **S01** (intégration) | **M2 — B06** | Serveur métier multi-client consommant `DtlsServer` | Raccorder mon serveur multi-pair au dispatch M2 et tester 2 clients réels |
| **A02** (validation anti-dérive) | **M2 — A01** | Les 6 migrations SQL réelles | Aligner les noms de champs du codec sur la base réelle, rejouer les tests, figer le contrat |
| **S04** (job Android) | **M1 — M01 fusionné dans `dev`** | `mobile/gradlew` + `settings.gradle.kts` incluant `common`/`protocol` sur `dev` | Ajouter le job Gradle, exécuter `assembleDebug` en CI |
| **S04** (job PostgreSQL) | **M2 — B01/B02/A01** | Projet serveur + repositories + migrations | Ajouter le job testcontainers |
| **I01** | **M1 (M03 client réseau) + M2 (B01, B03, B04)** | Client Android appelant `UdpTransport`/`JsonProtocol` hors thread UI + serveur répondant | Exécuter le parcours complet, mesurer < 2 s, consigner les preuves |
| **I02** | **I01 + S01** | — | Idem sous DTLS, capture sans identifiants lisibles |
| **I03 / I04 / D03** | **I01 / I02+I03 / I04** | — | Harnais, script de démo, rapport |

### Le point qui doit être dit clairement à M1

**La branche `feature/android-mvp` ne peut pas intégrer le client réseau en l'état** : elle part de `8ac5207`, donc elle ne contient ni `common/` ni `protocol/`, et son manifeste n'a pas la permission `INTERNET`. M1 doit **fusionner `feature/udp-security` dans sa branche** (ou M3 fusionner d'abord dans `dev`) **avant** d'écrire `M03`. Sans cela, M1 réimplémentera le transport — exactement ce que `repartition-equipe.md` interdit (« Ne pas remplacer les implémentations M1/M2 par des squelettes » et « intégrer `common/` comme source partagée, pas de copie »).

### Le point qui doit être dit clairement à M2

**Rien n'existe** : ni branche, ni commit, ni SQL, ni serveur. Le chemin critique du backlog (`A01 → B01 → B04 → I01 → I02 → I04 → D03`) est **entièrement bloqué à sa première étape**. Tant que A01/B01 ne sont pas livrés, aucune tâche d'intégration M3 ne peut aboutir, quel que soit mon avancement.

---

## 11. Vérifications techniques — résultats réels

| # | Vérification | Commande | Résultat | Détail |
|---|---|---|---|---|
| V1 | Compilation de la démo UDP | `javac -d /tmp/udpbuild network-demo/src/UdpServer.java network-demo/src/UdpClient.java` | **PASS** | exit 0, JDK 17.0.21.1 |
| V2 | Test boîte noire du serveur UDP | `java -cp … UdpServer 127.0.0.1 50000 &` + `python3 network-demo/test_smoke.py` | **PASS** | « correlated PONG, invalid and oversized packets ignored, server remains available » |
| V3 | Client UDP corrélé | `java -cp … UdpClient 127.0.0.1 50000` | **PASS** | `PONG b268ef40-…` (même UUID) |
| V4 | Suite complète du socle M3 | `python3 scripts/verify_all.py` (dans `/tmp/feat`, copie de `96fe735`) | **PASS** | exit 0 |
| V5 | Scénarios composants de sécurité | inclus dans V4 | **PASS** | 21 scénarios |
| V6 | Scénarios DTLS | inclus dans V4 | **PASS** | 12 scénarios (CA, DNS, expiré, pas-encore-valide, serverAuth, altération, rejeu, bornes, corrélation, refus du clair, fermeture) |
| V7 | Scénarios JSON | inclus dans V4 | **PASS** | 20 scénarios |
| V8 | Scénarios de flux sécurisé | inclus dans V4 | **PASS** | 6 scénarios |
| V9 | Garde-fou de secrets | inclus dans V4 | **PASS** | 6 tests, `Ran 6 tests … OK` |
| V10 | Cohérence du compteur de tests | comparaison 17+21+12+20+6 vs « 76 » | **PASS après correction** | 17 + 21 + 12 + 20 + 6 = 76 ; mon premier comptage (59) était faux, voir I4 |
| V11 | Build Android | `./gradlew assembleDebug` | **BLOCKED** | Aucun SDK Android, aucun droit root pour l'installer |
| V12 | Migrations PostgreSQL | `psql -f database/migrations/*.sql` | **NOT RUN** | Aucun SQL livré, aucun PostgreSQL disponible |
| V13 | Seed de démonstration | `psql -f database/seed/seed_demo.sql` | **NOT RUN** | Fichier inexistant |
| V14 | Serveur métier | `java -cp … Server` | **NOT RUN** | Aucun code serveur |
| V15 | Parcours téléphone réel | — | **NOT RUN** | Pas de téléphone, pas de serveur |
| V16 | PR / issues GitHub | `gh pr list`, `gh issue list` | **NOT RUN** | Dépôt privé, pas d'authentification disponible ici |
| V17 | `git ls-remote` (toutes branches) | `git ls-remote origin` | **BLOCKED** | `could not read Username for 'https://github.com'` |
| V18 | Arbre de travail intact après audit | `git status --porcelain` | **PASS** | Sortie vide avant création du rapport |

**Aucun de ces résultats n'est extrapolé.** V11 à V17 sont reportés comme non exécutés/bloqués, pas comme des succès.

---

## 12. Plan personnel priorisé — tableau exploitable

| Priorité | Ma tâche | État actuel | Travail restant | Dépendance | Résultat attendu |
|---|---|---|---|---|---|
| **P0-1** | **A02 — contrat JSON v2 trajets/départs** | Partiel 55 % | 6 actions + `CREATE_BOOKING` v2 + validation `time` + arbitrage `requestId` + 20 scénarios + docs | **Aucune** (A01 non livré → coder sur le modèle documenté) | Codec v2 complet, tests verts, contrat figé et relu |
| **P0-2** | **Harnais perte/duplication (partie autonome de S02/I03)** | Non commencé | Proxy local UDP supprimant/dupliquant/réordonnant + test de corrélation et de reprise sur `UdpTransport` + `JsonProtocol` | **Aucune** | Harnais réutilisable, prouvé sur transport/JSON ; prêt pour la réservation |
| **P0-3** | **Compléter S04 — job `protocol` + structure `mvp-ci.yml`** | Partiel 50 % | Ajouter le job `protocol` manquant ; job Android conditionnel ; squelette job PostgreSQL | Aucune pour le job `protocol` | CI exécutant les 20+ scénarios JSON à chaque push |
| **P0-4** | **Revue de sécurité de `feature/android-mvp` (S03)** | Non appliquée | Constats déjà établis (§13) ; formaliser en checklist, exiger la fusion de `common/` | Aucune (constats faits) | Revue consignée, demandes précises envoyées à M1 |
| **P1-5** | **S01 — étude + `DtlsServer` multi-pair** | 25 % (mono-client) | Démultiplexage BC, 32 canaux, cookie avant état, expiration 10 min, file par canal, test 2 clients | Aucune pour la conception/tests loopback | Serveur multi-pair testé en local |
| **P1-6** | **D04 — limites et évolutions** | 60 % de matière | Consolider `docs/14`, `docs/15`, `docs/17` en `limites-et-evolutions.md` | Aucune | Document prêt, à finaliser après I04 |
| **P1-7** | **Corriger incohérences doc (I1, I2, I3, I4, I6, I7)** | Non fait | Nom de compte, `docs/06` périmé, compteur 59/76, README `common/` | Aucune | Documentation cohérente avec le dépôt réel |
| **P2-8** | **S02 — critères métier réservation** | 40 % | 12+ assertions perte/doublon/dernière place/annulation/autrui/session | **B04 + B05 (M2)** | Preuves de non-double-réservation |
| **P2-9** | **S04 — jobs Gradle + PostgreSQL** | 50 % | Job Android, job testcontainers | **M01 fusionné dans `dev`** ; **B01/B02 (M2)** | CI complète verte sur `dev` |
| **P2-10** | **S01 — intégration au serveur M2** | 25 % | Raccorder `DtlsServer` au dispatch métier | **B06 (M2)** | Serveur DTLS multi-client métier |
| **P3-11** | **I01 — parcours UDP clair** | 0 % | Exécuter et consigner le parcours complet | **M03 (M1) + B01/B03/B04 (M2)** | PING < 2 s, recherche, réservation, historique, annulation |
| **P3-12** | **I02 — parcours DTLS** | 0 % | Même parcours chiffré + capture | **I01 + S01** | Identifiants illisibles en capture |
| **P3-13** | **I03 — tests perte/doublon/concurrence réels** | 0 % (harnais en P0-2) | Brancher le harnais sur la vraie réservation | **I01** | 4 critères de non-double-réservation prouvés |
| **P3-14** | **I04 — `demo_final.py`** | 0 % | Script parcours complet | **I02 + I03** | Script PASS de bout en bout |
| **P3-15** | **D03 — rapport final** | 0 % | Rapport date/commit/env/procédure/attendu/observé/preuve | **I04** | Rapport livrable |

---

## 13. Plan d'exécution étape par étape

### Étape 1 — Terminer A02 (contrat JSON v2) — *à faire maintenant*

**Fichiers concernés**
- `protocol/src/main/java/cm/allgo/protocol/JsonProtocol.java` — enum `Action` + `validatePayload` + validation des champs
- `protocol/src/test/java/cm/allgo/protocol/ProtocolTests.java` — nouveaux scénarios
- `protocol/request-examples.json` — exemples v2
- `protocol/README.md`, `docs/16-contrat-json-executable.md`, `docs/03-protocole-udp.md` — table des actions

**Action précise**
1. Ajouter à l'enum : `SEARCH_TRAJETS`, `SEARCH_DEPARTS`, `GET_DEPART`, `LIST_DEPARTS`, `ADMIN_CREATE_DEPART`, `ADMIN_UPDATE_DEPART`.
2. Déclarer les payloads (repris de `docs/integration/contrat-mobile-backend.md`) :
   - `SEARCH_TRAJETS` : `originCity`, `destCity` (1..80), `date` (optionnel), `cursor`, `limit`
   - `SEARCH_DEPARTS` : `agencyId` (1..64), `date` (optionnel), `cursor`, `limit`
   - `GET_DEPART` : `departureId`
   - `LIST_DEPARTS` : `agencyId` ou `trajetId`, `date`, `cursor`, `limit`
   - `ADMIN_CREATE_DEPART` : `agencyId`, `trajetId`, `service`, `date`, `time`, `capacity` (1..500)
   - `ADMIN_UPDATE_DEPART` : `departureId` + au moins un champ modifiable
3. `CREATE_BOOKING` v2 : remplacer `offerId` par `departureId` + `tarifId`.
4. **Trancher I5** : garder `requestId` **uniquement dans l'enveloppe** (le contrat v1 le fait déjà) et **supprimer l'exigence de `requestId` dans le payload** ; documenter l'arbitrage. Sinon deux clés d'idempotence divergeront entre M1 et M2.
5. Ajouter la validation `time` au format `HH:mm:ss` (actuellement `date` et `departureAt` sont validés, `time` ne l'est pas).
6. Étendre `request-examples.json` et `docs/16`.

**Commandes de vérification**
```bash
export PATH=/chemin/jdk-17/bin:$PATH
python3 protocol/scripts/test.py        # doit afficher ALL PASS avec ≥ 40 scénarios
python3 scripts/verify_all.py           # doit rester exit 0
```

**Critères de validation**
- [ ] Les 6 nouvelles actions + `CREATE_BOOKING` v2 sont acceptées avec un payload valide
- [ ] Chaque action rejette un champ manquant, un champ en trop, un type faux
- [ ] `SEARCH_TRAJETS` avec `limit=11` → `BAD_REQUEST`
- [ ] `ADMIN_UPDATE_DEPART` sans aucun champ modifié → `BAD_REQUEST`
- [ ] Une réponse de 1201 octets → `RESPONSE_TOO_LARGE`
- [ ] `verify_all.py` reste **exit 0** (aucune régression sur les 76 scénarios existants avant A02)
- [ ] `request-examples.json` contient un exemple par nouvelle action, tous acceptés

### Étape 2 — Harnais perte/duplication + CI `protocol` — *à faire maintenant*

**Fichiers** : `tools/udp_chaos_proxy.py` (nouveau, hors des modules M1/M2), `protocol/scripts/test_chaos.py` (nouveau), `.github/workflows/mvp-ci.yml` (nouveau)

**Action**
1. Écrire un proxy UDP local qui relaie vers le serveur et peut : supprimer le 1er datagramme de réponse, dupliquer un datagramme, réordonner deux réponses, retarder une réponse.
2. Tester avec `UdpTransport` + `JsonProtocol` : même `requestId`, contenu identique, une seule réponse acceptée, délai absolu respecté.
3. Créer `mvp-ci.yml` avec le job `protocol` (absent des 4 workflows actuels) + job Android conditionnel `if: hashFiles('mobile/gradlew') != ''`.

**Commandes**
```bash
python3 tools/udp_chaos_proxy.py --loss-first --port 50001 &
python3 protocol/scripts/test_chaos.py
python3 scripts/verify_all.py
```

**Critères**
- [ ] Perte de la 1re réponse → reprise avec **le même** UUID → 1 seul effet
- [ ] Réponse avec un `requestId` étranger → ignorée, sans prolonger le délai absolu
- [ ] Doublon de réponse → traité une seule fois
- [ ] `mvp-ci.yml` valide (YAML) et job `protocol` exécutant les tests JSON

### Étape 3 — Ce que je dois tester ensuite (dès que M2 livre B04/B05)

**Fichiers** : `protocol/src/test/java/cm/allgo/protocol/BookingChaosTests.java` (nouveau)

| Test | Attendu |
|---|---|
| Perte de la 1re réponse `CREATE_BOOKING` | Reprise même UUID → **1 réservation** |
| Rejeu après redémarrage serveur | Même résultat, **aucune place consommée en plus** |
| 2 clients sur la dernière place | **1 succès + 1 `NO_CAPACITY`**, stock jamais négatif |
| 2 annulations de la même réservation | **1 seule place** restituée |
| A annule la réservation de B | `FORBIDDEN`, **aucune modification** |
| Session expirée ou inventée | `UNAUTHENTICATED` |
| JSON invalide / paquet > 1200 o | Aucun crash, aucun traitement métier |

**Commande** : `python3 protocol/scripts/test.py` puis `python3 scripts/verify_all.py`

**Critère global** : 12+ scénarios de réservation PASS et consignés dans le tableau de réception `docs/04`.

### Étape 4 — Ce que je dois documenter

1. `docs/integration/limites-et-evolutions.md` (**D04**) : limites UDP (fiabilité, ordre, taille), limites DTLS (mono-CA, pas de révocation en ligne, mono-client → multi-pair), évolutions v2 (paiement, QR, GPS).
2. Mise à jour `docs/16` + `docs/03` avec les actions v2 et l'arbitrage `requestId`.
3. Correction de I1/I2/I3/I4/I6/I7 (§2.4).
4. `docs/integration/demo-finale.md` (**D03**) une fois I04 passé, avec la forme exigée : date, commit, environnement, procédure, attendu, observé, **preuve**.

**Critère** : chaque affirmation du rapport final renvoie à un commit et à une sortie de commande reproductible.

### Étape 5 — Ce que je dois soumettre dans GitHub

> **Rappel de tes consignes** : cet audit n'a **rien** poussé. Ces actions sont à exécuter par toi, après ton accord.

1. Sur `feature/booking-protocol` (à créer depuis `feature/udp-security`) : A02 + harnais + tests → **PR brouillon vers `dev`**.
2. Sur `feature/udp-security` : S01 (multi-pair) + correction du compteur de tests + docs.
3. Sur `feature/integration-mvp` : `mvp-ci.yml`.
4. Créer/renseigner les issues **A02, S01, S02, S03, S04, I01–I04, D03, D04** avec responsable M3 et critères de réception (le backlog les contient déjà : recopie, ne réinvente pas).
5. Exiger de **M2** une issue + branche **A01** immédiatement (chemin critique bloqué).
6. Exiger de **M1** la fusion de `common/`/`protocol/` avant `M03` + la permission `INTERNET`.

**Critère** : chaque PR référence son issue, coche le template (`Contrat UDP mis à jour`, `Aucun secret ajouté`, `Droits contrôlés côté serveur`) et affiche la sortie de `verify_all.py`.

---

## 14. Risques, incohérences et problèmes détectés

| # | Risque | Gravité | Impact sur mes tâches | Mitigation (de mon ressort) |
|---|---|---|---|---|
| **R1** | **`dev` ne contient aucun livrable** ; M1 et M3 divergent du cadrage | **Critique** | L'intégration I01 sera une fusion à trois têtes, avec conflits sur `README`, `mobile/`, `.github/` | Proposer une fusion de `udp-security` → `dev` **avant** toute autre PR, puis faire rebaser M1 |
| **R2** | **M2 n'a rien livré** ; chemin critique `A01 → B01 → B04` bloqué à l'étape 1 | **Critique** | S02, I01–I04, D03 inatteignables | Avancer A02/S01/S04/harnais en parallèle ; escalader A01 comme unique priorité M2 |
| **R3** | **M1 ne peut pas faire M03** : pas de `common/`, pas de `protocol/`, pas de permission `INTERNET` | **Élevée** | Mon intégration I01 restera bloquée même si le mobile « compile » | Revue formalisée + demande explicite de fusion, avec la commande exacte |
| **R4** | **Ambiguïté `requestId`** (payload vs enveloppe) dans le contrat v2 | **Élevée** | Une divergence d'idempotence entre mobile et serveur invaliderait le test « pas de double réservation » | Trancher dans A02 (enveloppe seule) et documenter |
| **R5** | **Compteur écrit en dur dans `verify_all.py`** | Faible | Un total figé se désynchronise dès qu'une suite change (cas A02) | Corrigé : le total est calculé depuis les lignes `ALL PASS: N …`, une suite exécutée deux fois interrompt la commande |
| **R6** | **Aucune protection de branche disponible** sur l'offre GitHub | Moyenne | Rien n'empêche techniquement un push direct sur `dev`/`main` | Discipline déclarée + vérification manuelle avant chaque fusion (déjà noté dans `docs/17`) |
| **R7** | **`security-preflight` télécharge des jars à chaque run** | Moyenne | CI instable hors ligne / lente | Mettre en cache les dépendances verrouillées dans le workflow |
| **R8** | **S01 techniquement incertain** : BC DTLS ne démultiplexe pas nativement un socket partagé | Moyenne | S01 pourrait dépasser l'estimation de 2 jours | Faire un **spike** court (Étape « S01 prépa ») avant de s'engager sur le livrable complet |
| **R9** | **Nom de compte erroné dans la doc** (`sking` vs `soking`) | Faible | Commandes copiées échouent ; perte de temps en réunion | Corriger I1 |
| **R10** | **`mobile/README.md` et `docs/06` périmés** sur `dev` | Faible | Confusion M1/M2 | Corriger I2/I3 |
| **R11** | **Le nombre de scénarios n'est pas une preuve de sécurité** (déjà honnêtement noté dans `docs/17`) | Moyenne | Ne pas surinterpréter dans le rapport final | Conserver la formulation prudente existante |
| **R12** | **Aucune preuve Android/DTLS sur téléphone réel** | Élevée pour la réception | I02 ne peut pas être déclaré terminé | Exiger M1 pour l'essai terminal ; sinon consigner la limitation |

---

## 15. Réponses aux cinq questions obligatoires

### 1. Quelles tâches M3 ai-je réellement terminées ?

**Terminées avec preuve d'exécution (16 livrables, §7)** :
- Transport UDP borné, reprises 1s/2s/4s, corrélation, limite 1200 o (`0b43faf`)
- `AccessPolicy` : rôles, contrôle propriétaire, refus d'accès d'autrui (`0b43faf`)
- `LocationPolicy` : Haversine + validation de coordonnées (`aee2fa0`)
- `PasswordHasher`, `SessionStore` (bornage, expiration, révocation), `LoginService` (quotas, verrouillage) (`aee2fa0`)
- `FixedWindowRateLimiter` (`aee2fa0`)
- DTLS 1.2 avec validation PKIX + DNS + serverAuth, refus mauvaise CA/DNS/expiré/pas-encore-valide/sans serverAuth (`dbaae98`)
- Rejet d'enregistrement altéré et de rejeu DTLS, refus du repli en clair (`dbaae98`)
- Codec JSON strict v1, 20 actions, 13 codes d'erreur, 20 scénarios (`13bc376`)
- Refus du rôle injecté, parsing sans autorité, `toString` expurgé (`13bc376`)
- Test d'assemblage DTLS → JSON → session → autorisation → logout (`13bc376`)
- Garde-fou de secrets + 6 tests négatifs (`13bc376`)
- `verify_all.py` reproductible (`13bc376`)
- 4 workflows CI dont matrice Linux+Windows (`13bc376`)
- Documentation : 34 documents (`96fe735`)
- Cadrage : README, CONTRIBUTING, template PR, `.env.example`, `.gitignore`, démo PING + smoke + CI (`8ac5207`)
- Preuve Windows documentée (`880b0bc`)

**Preuve globale** : `python3 scripts/verify_all.py` → **exit 0**, 21 + 12 + 20 + 6 scénarios Java et 6 tests de garde-fou.

**Ce qui n'est PAS terminé** : A02 (v2), S01 (multi-pair), S02 (réservation), S04 (Gradle/PostgreSQL), I01–I04, D03, D04.

### 2. Quelles tâches M3 me restent à faire ?

| Tâche | Reste |
|---|---|
| **A02** | 6 actions trajets/départs + `CREATE_BOOKING` v2 + validation `time` + arbitrage `requestId` + 20 scénarios + docs |
| **S01** | `DtlsServer` multi-pair (32 canaux, cookie, expiration 10 min, file par canal) + test 2 clients |
| **S02** | Harnais perte/duplication + 12+ assertions métier sur la vraie réservation |
| **S03** | Revue formalisée des PR (M1 déjà analysée), rejeu du garde-fou après chaque fusion |
| **S04** | Job `protocol` (absent), job Gradle conditionnel, job PostgreSQL, `mvp-ci.yml` |
| **I01** | Parcours UDP clair bout en bout |
| **I02** | Parcours DTLS + capture sans identifiants lisibles |
| **I03** | Perte/doublon/concurrence réels (harnais branché) |
| **I04** | `scripts/demo_final.py` |
| **D03** | Rapport final avec preuves |
| **D04** | `docs/integration/limites-et-evolutions.md` |

### 3. Lesquelles puis-je commencer immédiatement, sans M1 ni M2 ?

1. **A02 — contrat JSON v2** (priorité absolue, 100 % autonome)
2. **Harnais perte/duplication** (partie autonome de S02/I03, testable sur `UdpTransport` + `JsonProtocol`)
3. **S04 — job `protocol` + structure `mvp-ci.yml`** (le job `protocol` manque purement et simplement)
4. **S03 — revue de sécurité de `feature/android-mvp`** (constats déjà faits dans cet audit)
5. **S01 — conception + implémentation + test loopback du serveur multi-pair** (préparation, hors intégration B06)
6. **D04 — `limites-et-evolutions.md`** (80 % de la matière est déjà dans `docs/14`, `15`, `17`)
7. **Correction des incohérences documentaires** I1, I2, I3, I4, I6, I7

### 4. Quelles tâches sont bloquées, et par quelles contributions précises ?

| Bloquée | Par qui | Par quel livrable exact |
|---|---|---|
| **S02** (critères métier) | **M2** | **B04** réservation transactionnelle (`UNIQUE(user_id, request_id)`, décrément atomique) et **B05** annulation idempotente |
| **S01** (intégration) | **M2** | **B06** serveur métier multi-client |
| **S04** (job Android) | **M1** | **M01** : branche `feature/android-mvp` **fusionnée dans `dev`** avec `gradlew` |
| **S04** (job PostgreSQL) | **M2** | **B01** projet serveur + **B02** repositories + **A01** migrations |
| **A02** (validation finale) | **M2** | **A01** : les 6 migrations SQL réelles (pour confirmer les noms de champs) |
| **I01** | **M1 + M2** | **M03** client réseau Android intégrant `common/`/`protocol/` hors thread UI ; **B01/B03/B04** serveur répondant aux actions |
| **I02** | **I01 + S01** | Chaîne ci-dessus + serveur multi-pair |
| **I03** | **I01** | Parcours clair fonctionnel |
| **I04** | **I02 + I03** | — |
| **D03** | **I04** | — |

**Point dur à retenir** : M2 n'a **aucune** branche et **aucun** commit. Le chemin critique du backlog est bloqué à **A01**. Aucune de mes tâches d'intégration ne peut aboutir avant cela, quelle que soit la vitesse de mon travail autonome.

### 5. Quelle est la toute première tâche que tu me recommandes d'exécuter, et pourquoi ?

> **Terminer A02 : le contrat JSON v2 trajets/départs, avec ses tests.**

**Pourquoi celle-là, et pas une autre :**

1. **Elle est totalement autonome.** Elle ne demande aucune ligne de M1 ni de M2 — seulement le modèle de données, déjà documenté dans `docs/architecture/modele-donnees.md` et `docs/integration/contrat-mobile-backend.md`.
2. **Elle est le seul verrou dont je suis propriétaire.** Le backlog déclare explicitement **M01, M02, M03 (M1)** et **B03, B04 (M2)** dépendants de **A02**. Tant qu'A02 n'est pas fini, **personne** ne peut coder contre le contrat — ni M1, ni M2, ni moi-même.
3. **Elle est aujourd'hui à 55 % et le trou est précis et petit** : 6 actions et un `CREATE_BOOKING` v2 dans un fichier, plus des tests. C'est le meilleur rapport effort/déblocage de tout mon reste à faire.
4. **Elle supprime le risque R4** (double source de `requestId`), qui pourrait à lui seul faire échouer le critère de réception le plus important du projet : « aucune double réservation ».
5. **Elle est vérifiable immédiatement** avec des commandes déjà existantes (`python3 protocol/scripts/test.py`, `python3 scripts/verify_all.py`), sans serveur, sans base, sans téléphone.

**Ordre d'exécution recommandé** : **A02** → harnais perte/duplication → job `protocol` en CI → revue de sécurité M1 → S01 multi-pair → D04 → corrections documentaires. C'est l'ordre du §13, et il correspond exactement à l'ordre de la catégorie 1.

---

## 16. Annexe — commandes utiles pour la suite

```bash
# Environnement de test (JDK 17 absent de cet environnement, à installer sur ton PC)
java -version && javac -version

# Socle réseau / sécurité / JSON / DTLS — la commande de référence M3
python3 scripts/verify_all.py

# Par module
bash common/scripts/test.sh
python3 dtls/scripts/test.py
python3 protocol/scripts/test.py
python3 scripts/security_guard.py

# Démo PING (celle du cadrage)
javac -d network-demo/build network-demo/src/*.java
java -cp network-demo/build UdpServer 127.0.0.1 50000 &
java -cp network-demo/build UdpClient 127.0.0.1 50000
python3 network-demo/test_smoke.py

# État GitHub réel (à exécuter avec ton authentification)
gh pr list --repo wilfriedsoking1-commits/ALL-GO-CM --state all
gh issue list --repo wilfriedsoking1-commits/ALL-GO-CM --state all --limit 100
gh api repos/wilfriedsoking1-commits/ALL-GO-CM/branches --jq '.[].name'
```

---

**Fin du rapport.** Aucun commit, aucun push, aucun merge, aucune modification de code de production n'a été effectué. Seul ce fichier a été créé.
