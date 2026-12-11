# ALL GO CM — Guide de session Claude Code

## Nouveau contexte (18 novembre 2026)

L'orientation du projet a changé : l'application se concentre désormais sur les
**agences de transport interurbain** et non sur les cinq modes techniques initiaux.
Le MVP est : recherche de trajets, comparaison de prix, réservation de départs,
billet numérique, historique.

Voir `docs/product/mvp-agences.md` pour la spécification complète.

## Membres et responsabilités
- **M1** : Android Java/XML (mobile/) — écrans, recherche, réservation, géolocalisation
- **M2** : Serveur Java + PostgreSQL (server/, database/) — handlers, transactions, migrations
- **M3** (Wilfried) : Architecture réseau, sécurité, intégration (common/, protocol/, dtls/, scripts/)
  — coordonne les branches et les contrats. Ne remplace pas M1/M2 sur leurs modules.

## Architecture du dépôt
```text
common/     → UdpTransport, AccessPolicy, SessionStore, PasswordHasher, LocationPolicy, RateLimiter
protocol/   → JsonProtocol (codec strict) + tests d'assemblage
dtls/       → DtlsChannels (preuve mono-client), DtlsMultiServer (transport multi-pair), ServerCertificateVerifier
server/     → À créer (M2) : listener UDP/DTLS multi-pair, handlers, repositories
mobile/     → À créer (M1) : projet Android Java
database/   → À créer (M2) : migrations SQL + seed démo
network-demo/→ Démo PING brute, isolée du protocole métier
docs/       → docs/architecture/, docs/product/, docs/planning/, docs/git/, docs/integration/
scripts/    → verify_all.py, security_guard.py, udp_fault_proxy.py, tests Python
```

## Contrainte : pas de réécriture massive
Le socle existant (UDP + DTLS + JSON + sessions) est **stable et testé**. Ne le
remplacer que si une incompatibilité de contrat est démontrée. Ajouter les nouveaux
champs/actions dans `JsonProtocol` sans casser les tests existants.

## Branches Git
| Branche | Propriétaire | Usage |
|---|---|---|
| main | équipe | Version stable |
| dev | équipe | Intégration continue |
| feature/udp-security | M3 | Socle réseau/sécurité (5 commits au-delà de dev) |
| feature/database-booking | M2 | Migrations SQL + seed |
| feature/android-mvp | M1 | Projet Android |
| feature/backend-agencies | M2 | Serveur métier |
| feature/booking-protocol | M3 | Contrat JSON v2 + tests |
| feature/integration-mvp | M3 | Intégration finale |

Règles : pas de commit direct sur main/dev, pas de force-push, pas de suppression
de branche sans validation, merge dev dans les branches au moins 2x/semaine.

## Commandes de test
```bash
# Vérification complète du socle (M3)
python scripts/verify_all.py

# Tests DTLS
python dtls/scripts/test.py

# Tests protocole JSON
python protocol/scripts/test.py

# Garde-fou secrets
python scripts/security_guard.py

# Compilation serveur (M2)
javac --release 17 -d server/build $(find server/src/main -name '*.java')

# Build Android (M1)
cd mobile && ./gradlew assembleDebug
```

## Dépendances critiques
- `Bouncy Castle` (dtls/.deps/*.jar) : uniquement pour DTLS, pas dans common/ ni mobile/
- `Jackson` (protocol/.deps/jackson-core-2.23.0.jar) : codec JSON strict, verrouillé
- `PostgreSQL JDBC` : à ajouter dans server/ (version à figer avec M2)
- Aucune dépendance dans common/ : code standard JDK uniquement

## Décisions techniques validées (non révisables sans accord des 3)
- Java 17 pour le code partagé et serveur
- Bouncy Castle Jdk18on pour DTLS 1.2
- PBKDF2-SHA256 600 000 itérations (à confirmer avant vrais comptes)
- Token session 256 bits, hash SHA-256 stocké
- UDP + JSON strict 1200 octets
- Idempotence par `(user_id, request_id)` persistante en PostgreSQL
- PostgreSQL `remaining_seats` décrémenté atomiquement

## Tâches prioritaires immédiates
- **M3 (moi)** : A02 fait (45 scénarios) ; S01 transport fait (DtlsMultiServer, 5 scénarios),
  il reste à le brancher sur le serveur métier (M2/B06). Voir docs/audits/rapport-finalisation-m3.md
- **M1** : M01 (projet Android compilable)
- **M2** : A01 (migrations), B01 (serveur)

Voir `docs/planning/backlog-mvp.md` pour le détail.

## Sécurité
- Jamais de mot de passe, jeton, clé ou `.env` dans Git
- Les identifiants viennent de la session serveur, jamais du JSON
- `security_guard.py` doit passer avant chaque PR
- Les logs ne contiennent jamais de datagrammes complets ni de tokens bruts
- Le serveur refuse par défaut toute action non autorisée

## Documentation de référence
| Document | Quand le lire |
|---|---|
| docs/architecture/architecture-cible.md | Architecture générale |
| docs/architecture/modele-donnees.md | Schéma PostgreSQL |
| docs/product/mvp-agences.md | Périmètre fonctionnel |
| docs/product/parcours-utilisateur.md | Écrans et interactions |
| docs/integration/contrat-mobile-backend.md | Contrat JSON v2 (à implémenter) |
| docs/integration/plan-tests.md | Matrice de tests |
| docs/planning/backlog-mvp.md | Tâches et priorités |
| docs/planning/PLAN-ACTION-IMMEDIAT.md | Ce qu'on fait aujourd'hui |
| GUIDE-M1-FRONTEND.md | Guide M1 |
| GUIDE-M2-BACKEND.md | Guide M2 |
| GUIDE-M3-SECURITE-INTEGRATION.md | Guide M3 |
